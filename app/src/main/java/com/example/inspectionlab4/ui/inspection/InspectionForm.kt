package com.example.inspectionlab4.ui.inspection

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.db.photos
import com.example.inspectionlab4.data.model.DeviceChecklistTemplates
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.data.model.InspectionTask
import com.example.inspectionlab4.data.model.RecheckTarget
import com.example.inspectionlab4.data.prefs.InspectorNameStore
import com.example.inspectionlab4.location.LocationTracker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val MAX_PHOTOS = 3

private fun Long.formatFormTime(): String =
    SimpleDateFormat("M月d日 HH:mm", Locale.SIMPLIFIED_CHINESE).format(Date(this))

@Composable
internal fun PageHeading(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("‹ 返回") }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
fun InspectionForm(
    task: InspectionTask,
    dao: InspectionRecordDao,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    recheckTarget: RecheckTarget? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stateKey = "${task.id}_${recheckTarget?.parentRecordId ?: "new"}"

    var note by rememberSaveable(stateKey) { mutableStateOf("") }
    var address by rememberSaveable(stateKey) { mutableStateOf(task.location) }
    val storedInspector by remember(context) { InspectorNameStore.observe(context) }
        .collectAsState(initial = "")
    var enteredInspector by rememberSaveable(stateKey) { mutableStateOf<String?>(null) }
    val inspector = enteredInspector ?: storedInspector

    val resultOptions = remember(recheckTarget) {
        if (recheckTarget == null) {
            listOf(InspectionResultType.NORMAL, InspectionResultType.ABNORMAL)
        } else {
            listOf(InspectionResultType.RECHECK_RESOLVED, InspectionResultType.RECHECK_STILL_ABNORMAL)
        }
    }
    var selectedResultName by rememberSaveable(stateKey) {
        mutableStateOf(resultOptions.first().name)
    }
    val selectedResult = InspectionResultType.entries.firstOrNull { it.name == selectedResultName }
        ?: resultOptions.first()

    val checklistItems = remember(task.deviceName) { DeviceChecklistTemplates.templatesFor(task.deviceName) }
    var checkedItems by rememberSaveable(stateKey) {
        mutableStateOf(ArrayList(checklistItems))
    }

    var photos by rememberSaveable(stateKey) { mutableStateOf(arrayListOf<String>()) }
    var cameraOpen by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val remaining = (MAX_PHOTOS - photos.size).coerceAtLeast(0)

    val rootIssueRecord by remember(dao, recheckTarget?.rootIssueId) {
        if (recheckTarget != null) dao.observeById(recheckTarget.rootIssueId)
        else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val previousRecheckRecord by remember(dao, recheckTarget?.parentRecordId, recheckTarget?.rootIssueId) {
        if (recheckTarget != null && recheckTarget.parentRecordId != recheckTarget.rootIssueId) {
            dao.observeById(recheckTarget.parentRecordId)
        } else {
            kotlinx.coroutines.flow.flowOf(null)
        }
    }.collectAsState(initial = null)

    fun addPhotos(sources: List<() -> InputStream?>) {
        if (busy || remaining == 0 || sources.isEmpty()) return
        busy = true
        scope.launch {
            try {
                val imported = withContext(Dispatchers.IO) {
                    val accepted = sources.take(remaining)
                    accepted.mapNotNull { source ->
                        try {
                            savePhoto(context, source)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                photos = ArrayList(photos + imported)
                message = when {
                    imported.size < minOf(remaining, sources.size) -> "部分照片无法读取，请重试"
                    sources.size > remaining -> "本次最多保存 3 张照片"
                    else -> null
                }
            } finally {
                busy = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) cameraOpen = true else message = "请授予相机权限，或从相册选择照片"
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris: List<Uri> ->
        val sources = uris.map { uri -> { context.contentResolver.openInputStream(uri) } }
        addPhotos(sources)
    }
    val discard: () -> Unit = {
        if (!busy) {
            photos.forEach { photoFile(context, it).delete() }
            onBack()
        }
    }
    BackHandler { if (cameraOpen) cameraOpen = false else discard() }
    if (cameraOpen) {
        InspectionCamera(
            onBack = { cameraOpen = false },
            onPhoto = { bytes ->
                cameraOpen = false
                addPhotos(listOf({ bytes.inputStream() }))
            },
        )
        return
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageHeading(if (recheckTarget != null) "异常复查" else "填写巡检", discard)
        Text(task.deviceName, style = MaterialTheme.typography.titleLarge)

        if (recheckTarget != null) {
            RecheckReferenceCard(
                rootRecord = rootIssueRecord,
                previousRecord = previousRecheckRecord,
                recheckCount = recheckTarget.recheckCount,
            )
        }

        Text("巡检结论", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            resultOptions.forEach { option ->
                val isAbnormalOption = option == InspectionResultType.ABNORMAL ||
                    option == InspectionResultType.RECHECK_STILL_ABNORMAL
                FilterChip(
                    selected = selectedResult == option,
                    enabled = !busy,
                    onClick = { selectedResultName = option.name },
                    label = { Text(option.label) },
                    colors = if (isAbnormalOption) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    },
                    modifier = Modifier.testTag("result_${option.name}"),
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("设备检查清单（按设备类型匹配）", style = MaterialTheme.typography.titleSmall)
                checklistItems.forEach { item ->
                    val checked = item in checkedItems
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy) {
                                checkedItems = if (checked) {
                                    ArrayList(checkedItems - item)
                                } else {
                                    ArrayList(checkedItems + item)
                                }
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = !busy,
                            onCheckedChange = { isNowChecked ->
                                checkedItems = if (isNowChecked) {
                                    if (item in checkedItems) checkedItems else ArrayList(checkedItems + item)
                                } else {
                                    ArrayList(checkedItems - item)
                                }
                            },
                        )
                        Text(item, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("现场照片", style = MaterialTheme.typography.titleMedium)
            Text("${photos.size} / $MAX_PHOTOS", Modifier.testTag("photo_count"))
        }
        PhotoStrip(
            photos,
            onRemove = { name ->
                if (!busy) {
                    photos = ArrayList(photos - name)
                    photoFile(context, name).delete()
                }
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        cameraOpen = true
                    } else {
                        permission.launch(Manifest.permission.CAMERA)
                    }
                },
                enabled = !busy && remaining > 0,
                modifier = Modifier.weight(1f),
            ) { Text("App 内拍照") }
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !busy && remaining > 0,
                modifier = Modifier.weight(1f),
            ) { Text("从相册选择") }
        }
        OutlinedTextField(
            note,
            { note = it },
            Modifier.fillMaxWidth().testTag("note"),
            enabled = !busy,
            label = { Text(if (recheckTarget != null) "复查说明与处理措施" else "备注") },
            minLines = 2,
            maxLines = 4,
        )
        OutlinedTextField(
            address,
            { address = it },
            Modifier.fillMaxWidth().testTag("address"),
            enabled = !busy,
            label = { Text("巡检地址") },
            singleLine = true,
        )
        OutlinedTextField(
            inspector,
            { enteredInspector = it },
            Modifier.fillMaxWidth(),
            enabled = !busy,
            label = { Text("巡检员") },
            singleLine = true,
        )
        val cachedLocation = remember(context) { LocationTracker.getLastKnownWgs84(context) }
        Text(
            if (cachedLocation == null) "GPS 定位 · 可选坐标（待轨迹模块接入）"
            else "GPS 坐标：${"%.5f".format(cachedLocation.first)}, ${"%.5f".format(cachedLocation.second)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !busy && address.isNotBlank(),
            modifier = Modifier.fillMaxWidth().testTag("save"),
            onClick = {
                busy = true
                scope.launch {
                    try {
                        val inspectorName = enteredInspector?.trim()
                            ?: InspectorNameStore.observe(context).first()
                        val point = LocationTracker.getLastKnownWgs84(context)
                        val summary = checklistItems.joinToString("\n") { item ->
                            if (item in checkedItems) "[✓] $item" else "[×] $item"
                        }
                        val recordId = dao.insert(
                            InspectionRecord(
                                taskId = task.id,
                                deviceName = task.deviceName,
                                location = address.trim(),
                                inspectorName = inspectorName,
                                note = note.trim(),
                                photoNames = photos.joinToString("\n"),
                                resultType = selectedResult.name,
                                rootIssueId = recheckTarget?.rootIssueId,
                                parentRecordId = recheckTarget?.parentRecordId,
                                checklistSummary = summary,
                                latitude = point?.first,
                                longitude = point?.second,
                            ),
                        )
                        onSaved(recordId)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        message = "保存失败，请重试"
                    } finally {
                        busy = false
                    }
                }
            },
        ) { Text(if (recheckTarget != null) "提交复查记录" else "保存巡检记录") }
    }
}

@Composable
private fun RecheckReferenceCard(
    rootRecord: InspectionRecord?,
    previousRecord: InspectionRecord?,
    recheckCount: Int,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (recheckCount == 0) "原始异常证据参考" else "原始异常证据参考（已复查 $recheckCount 次）",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
            )
            if (rootRecord == null) {
                Text("正在加载原始异常记录…", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("上报人：${rootRecord.inspectorName} · ${rootRecord.recordedAt.formatFormTime()}", style = MaterialTheme.typography.bodySmall)
                if (rootRecord.checklistSummary.isNotBlank()) {
                    Text(rootRecord.checklistSummary, style = MaterialTheme.typography.bodySmall)
                }
                Text("原备注：${rootRecord.note.ifBlank { "无备注" }}", style = MaterialTheme.typography.bodyMedium)
                if (rootRecord.photos().isNotEmpty()) {
                    PhotoStrip(rootRecord.photos())
                }
            }
            if (previousRecord != null) {
                HorizontalDivider()
                Text(
                    "上次复查：${previousRecord.inspectorName}（${previousRecord.recordedAt.formatFormTime()}）· ${previousRecord.note.ifBlank { "无备注" }}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun photoFile(context: Context, name: String): File =
    File(File(context.filesDir, "inspection-photos"), name)

private fun savePhoto(context: Context, source: () -> InputStream?): String {
    val name = UUID.randomUUID().toString()
    val file = photoFile(context, name)
    file.parentFile?.mkdirs()
    try {
        checkNotNull(source()).use { input -> file.outputStream().use { input.copyTo(it) } }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        check(options.outWidth > 0 && options.outHeight > 0)
        return name
    } catch (error: Exception) {
        file.delete()
        throw error
    }
}

@Composable
internal fun PhotoStrip(photos: List<String>, onRemove: ((String) -> Unit)? = null) {
    var selected by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { index, name ->
            Box(Modifier.weight(1f).aspectRatio(1f)) {
                StoredPhoto(name, "现场照片 ${index + 1}", Modifier.fillMaxSize().clickable { selected = name }, 320)
                if (onRemove != null) {
                    FilledTonalIconButton(onClick = { onRemove(name) }, modifier = Modifier.align(Alignment.TopEnd)) {
                        Text("×")
                    }
                }
            }
        }
    }
    selected?.let { name ->
        AlertDialog(
            onDismissRequest = { selected = null },
            text = { StoredPhoto(name, "现场照片预览", Modifier.fillMaxWidth().height(320.dp), 1280, ContentScale.Fit) },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("关闭") } },
        )
    }
}

@Composable
private fun StoredPhoto(
    name: String,
    description: String,
    modifier: Modifier,
    maxSide: Int,
    scale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, name, maxSide) {
        value = withContext(Dispatchers.IO) {
            val path = photoFile(context, name).path
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, size)
            var sample = 1
            while (maxOf(size.outWidth, size.outHeight) / sample > maxSide * 2) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }
    }
    val image = bitmap
    if (image != null) Image(image, description, modifier, contentScale = scale)
    else Box(modifier, contentAlignment = Alignment.Center) { Text("照片预览") }
}
