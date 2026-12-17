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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
import com.example.inspectionlab4.ui.theme.DeviceTypeBadge
import com.example.inspectionlab4.ui.theme.GradientPageBox
import com.example.inspectionlab4.ui.theme.StatusPill
import com.example.inspectionlab4.ui.theme.WhiteCard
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
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            onClick = onBack,
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(1.dp, CampusColors.CardBorder),
        ) {
            Box(contentAlignment = Alignment.Center) {
                CampusIcon(
                    kind = CampusIconKind.ARROW_BACK,
                    tint = CampusColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                    contentDescription = "返回",
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = CampusColors.TextPrimary,
        )
    }
}

@Composable
fun InspectionForm(
    task: InspectionTask,
    dao: InspectionRecordDao,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    recheckTarget: RecheckTarget? = null,
    liveTripLocation: Pair<Double, Double>? = null,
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

    val headerTop = if (recheckTarget != null) CampusColors.CoralHeaderTop else CampusColors.MintHeaderTop
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CampusColors.MintDark,
        unfocusedBorderColor = CampusColors.CardBorder,
        focusedContainerColor = CampusColors.PageBg,
        unfocusedContainerColor = CampusColors.PageBg,
        focusedLabelColor = CampusColors.MintDark,
    )

    GradientPageBox(headerTopColor = headerTop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageHeading(if (recheckTarget != null) "异常复查" else "巡检设备", discard)

            WhiteCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeviceTypeBadge(deviceType = task.deviceName, size = 48.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = task.deviceName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = CampusColors.TextPrimary,
                        )
                        Text(
                            text = "${task.location} · 编号 ${task.id}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CampusColors.TextSecondary,
                        )
                    }
                    StatusPill(
                        text = if (recheckTarget != null) "待复查" else "巡检中",
                        containerColor = if (recheckTarget != null) CampusColors.CoralSoft else CampusColors.MintSoft,
                        contentColor = if (recheckTarget != null) CampusColors.CoralError else CampusColors.MintDark,
                    )
                }
            }

            if (recheckTarget != null) {
                RecheckReferenceCard(
                    rootRecord = rootIssueRecord,
                    previousRecord = previousRecheckRecord,
                    recheckCount = recheckTarget.recheckCount,
                )
            }

            WhiteCard(contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "巡检结论",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CampusColors.TextPrimary,
                    )
                    Text(
                        text = " *",
                        style = MaterialTheme.typography.titleMedium,
                        color = CampusColors.CoralError,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    resultOptions.forEach { option ->
                        val selected = selectedResult == option
                        val isAbnormalOption = option == InspectionResultType.ABNORMAL ||
                            option == InspectionResultType.RECHECK_STILL_ABNORMAL
                        val bgColor = when {
                            selected && isAbnormalOption -> CampusColors.CoralSoft
                            selected -> CampusColors.MintSoft
                            else -> CampusColors.PageBg
                        }
                        val borderColor = when {
                            selected && isAbnormalOption -> CampusColors.CoralError
                            selected -> CampusColors.MintPrimary
                            else -> CampusColors.CardBorder
                        }
                        val textColor = when {
                            selected && isAbnormalOption -> CampusColors.CoralError
                            selected -> CampusColors.MintDark
                            else -> CampusColors.TextSecondary
                        }
                        Surface(
                            onClick = { if (!busy) selectedResultName = option.name },
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            color = bgColor,
                            border = BorderStroke(1.2.dp, borderColor),
                            modifier = Modifier.weight(1f).testTag("result_${option.name}"),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = textColor,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = CampusColors.CardBorder, modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "设备检查清单（按设备类型匹配）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = CampusColors.TextPrimary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    checklistItems.forEach { item ->
                        val checked = item in checkedItems
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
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
                                colors = CheckboxDefaults.colors(
                                    checkedColor = CampusColors.MintPrimary,
                                    checkmarkColor = Color.White,
                                ),
                                onCheckedChange = { isNowChecked ->
                                    checkedItems = if (isNowChecked) {
                                        if (item in checkedItems) checkedItems else ArrayList(checkedItems + item)
                                    } else {
                                        ArrayList(checkedItems - item)
                                    }
                                },
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CampusColors.TextPrimary,
                            )
                        }
                    }
                }
            }

            WhiteCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "现场照片（最多 3 张）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CampusColors.TextPrimary,
                    )
                    StatusPill(
                        text = "${photos.size} / $MAX_PHOTOS",
                        containerColor = CampusColors.MintSoft,
                        contentColor = CampusColors.MintDark,
                        modifier = Modifier.testTag("photo_count"),
                    )
                }

                if (photos.isNotEmpty()) {
                    PhotoStrip(
                        photos = photos,
                        onRemove = { name ->
                            if (!busy) {
                                photos = ArrayList(photos - name)
                                photoFile(context, name).delete()
                            }
                        },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = {
                            if (!busy && remaining > 0) {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                    cameraOpen = true
                                } else {
                                    permission.launch(Manifest.permission.CAMERA)
                                }
                            }
                        },
                        enabled = !busy && remaining > 0,
                        shape = RoundedCornerShape(14.dp),
                        color = CampusColors.PageBg,
                        border = BorderStroke(1.dp, CampusColors.CardBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.ADD,
                                tint = CampusColors.MintDark,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "App 内拍照",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = CampusColors.TextPrimary,
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            if (!busy && remaining > 0) {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        },
                        enabled = !busy && remaining > 0,
                        shape = RoundedCornerShape(14.dp),
                        color = CampusColors.PageBg,
                        border = BorderStroke(1.dp, CampusColors.CardBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.ADD,
                                tint = CampusColors.BluePrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "从相册选择",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = CampusColors.TextPrimary,
                            )
                        }
                    }
                }
            }

            WhiteCard(contentPadding = PaddingValues(14.dp)) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth().testTag("note"),
                    enabled = !busy,
                    label = { Text(if (recheckTarget != null) "复查说明与处理措施" else "巡检备注") },
                    placeholder = { Text("请输入现场情况说明…") },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    minLines = 2,
                    maxLines = 4,
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.fillMaxWidth().testTag("address"),
                    enabled = !busy,
                    label = { Text("巡检地址") },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = inspector,
                    onValueChange = { enteredInspector = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text("巡检员") },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    singleLine = true,
                )

                val cachedLocation = remember(context) { LocationTracker.getLastKnownWgs84(context) }
                val activeLocation = liveTripLocation ?: cachedLocation
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (activeLocation != null) CampusColors.MintSoft else CampusColors.WarmOrangeSoft,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CampusIcon(
                            kind = CampusIconKind.LOCATION,
                            tint = if (activeLocation != null) CampusColors.MintDark else CampusColors.WarmOrange,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (activeLocation == null) {
                                "GPS 定位 · 暂未获取坐标（可开启轨迹定位后自动带入）"
                            } else {
                                "GPS 坐标：${"%.5f".format(activeLocation.first)}, ${"%.5f".format(activeLocation.second)}"
                            },
                            color = if (activeLocation != null) CampusColors.MintDark else CampusColors.WarmOrange,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            message?.let {
                Text(
                    text = it,
                    color = CampusColors.CoralError,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                enabled = !busy && address.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.MintPrimary,
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save"),
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            val inspectorName = enteredInspector?.trim()
                                ?: InspectorNameStore.observe(context).first()
                            val point = liveTripLocation ?: LocationTracker.getLastKnownWgs84(context)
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
            ) {
                CampusIcon(
                    kind = CampusIconKind.CHECK,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (recheckTarget != null) "提交复查记录" else "保存巡检记录",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RecheckReferenceCard(
    rootRecord: InspectionRecord?,
    previousRecord: InspectionRecord?,
    recheckCount: Int,
) {
    WhiteCard(
        containerColor = CampusColors.CoralSoft,
        borderColor = CampusColors.CoralError.copy(alpha = 0.25f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            text = if (recheckCount == 0) "原始异常证据参考" else "原始异常证据参考（已复查 $recheckCount 次）",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = CampusColors.CoralError,
        )
        if (rootRecord == null) {
            Text("正在加载原始异常记录…", style = MaterialTheme.typography.bodySmall, color = CampusColors.TextSecondary)
        } else {
            Text(
                text = "上报人：${rootRecord.inspectorName} · ${rootRecord.recordedAt.formatFormTime()}",
                style = MaterialTheme.typography.bodySmall,
                color = CampusColors.TextSecondary,
            )
            if (rootRecord.checklistSummary.isNotBlank()) {
                Text(
                    text = rootRecord.checklistSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextPrimary,
                )
            }
            Text(
                text = "原备注：${rootRecord.note.ifBlank { "无备注" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = CampusColors.TextPrimary,
            )
            if (rootRecord.photos().isNotEmpty()) {
                PhotoStrip(rootRecord.photos())
            }
        }
        if (previousRecord != null) {
            HorizontalDivider(color = CampusColors.CoralError.copy(alpha = 0.15f))
            Text(
                text = "上次复查：${previousRecord.inspectorName}（${previousRecord.recordedAt.formatFormTime()}）· ${previousRecord.note.ifBlank { "无备注" }}",
                style = MaterialTheme.typography.bodySmall,
                color = CampusColors.TextSecondary,
            )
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
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                StoredPhoto(name, "现场照片 ${index + 1}", Modifier.fillMaxSize().clickable { selected = name }, 320)
                if (onRemove != null) {
                    Surface(
                        onClick = { onRemove(name) },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CampusIcon(
                                kind = CampusIconKind.CLOSE,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                                contentDescription = "删除照片",
                            )
                        }
                    }
                }
            }
        }
    }
    selected?.let { name ->
        AlertDialog(
            onDismissRequest = { selected = null },
            text = {
                StoredPhoto(
                    name = name,
                    description = "现场照片预览",
                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(12.dp)),
                    maxSide = 1280,
                    scale = ContentScale.Fit,
                )
            },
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
    else Box(modifier, contentAlignment = Alignment.Center) { Text("照片预览", style = MaterialTheme.typography.labelSmall) }
}
