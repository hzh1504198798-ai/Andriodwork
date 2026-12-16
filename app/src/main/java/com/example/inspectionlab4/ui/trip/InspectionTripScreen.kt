package com.example.inspectionlab4.ui.trip

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripDao
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.location.CoordinateTransform
import com.example.inspectionlab4.location.LocationTracker
import com.example.inspectionlab4.location.ObserveGpsUpdates
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Long.formatTripTime(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.SIMPLIFIED_CHINESE).format(Date(this))

/**
 * 巡检轨迹录制、地图绘制与历史回看主页面（武建志模块）。
 */
@Composable
fun InspectionTripScreen(
    tripDao: InspectionTripDao,
    checkInRecords: List<InspectionRecord>,
    onOpenRecordDetail: (Long) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember { InspectionTripRecorder() }

    val savedTrips by remember(tripDao) { tripDao.observeAllTrips() }
        .collectAsState(initial = emptyList())
    var selectedTripId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedTrip = remember(savedTrips, selectedTripId) {
        savedTrips.firstOrNull { it.id == selectedTripId }
    }
    val storedPoints by remember(tripDao, selectedTripId) {
        val id = selectedTripId
        if (id != null) tripDao.observePoints(id) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var useOsmMap by rememberSaveable { mutableStateOf(true) }
    var showCheckIns by rememberSaveable { mutableStateOf(true) }
    var showCoordPolicy by rememberSaveable { mutableStateOf(false) }

    val startRecording = {
        selectedTripId = null
        recorder.start(LocationTracker.getLastKnownWgs84(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            startRecording()
        } else {
            recorder.message = "轨迹记录需要精确位置权限（ACCESS_FINE_LOCATION），请在弹窗或系统设置中授予"
        }
    }

    ObserveGpsUpdates(
        enabled = recorder.recording,
        onSample = recorder::accept,
        onError = { recorder.message = it },
    )

    val displayPoints = if (selectedTripId == null) recorder.points else storedPoints

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("巡检轨迹与地图", style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = { showCoordPolicy = !showCoordPolicy }) {
                    Text(if (showCoordPolicy) "收起说明" else "坐标系说明")
                }
            }
        }

        if (showCoordPolicy) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("坐标来源与底图坐标系处理", style = MaterialTheme.typography.titleSmall)
                        Text(CoordinateTransform.COORDINATE_POLICY_NOTE, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val activeDistance = selectedTrip?.totalDistanceMeters ?: recorder.totalDistanceMeters
                    val validCount = selectedTrip?.validPointCount ?: recorder.points.size
                    val filteredCount = selectedTrip?.filteredCount ?: recorder.filteredCount
                    val statusText = when {
                        selectedTrip != null -> "正在回看轨迹 #${selectedTrip.id}（${selectedTrip.inspectorName}）"
                        recorder.recording -> "正在连续 GPS 采点：${recorder.lastFilterNotice}"
                        else -> recorder.lastFilterNotice
                    }
                    Text(statusText, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "里程 ${"%.1f".format(activeDistance)} m · 有效点 $validCount · 已过滤噪点 $filteredCount",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("trip_metrics"),
                    )
                    recorder.message?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!recorder.recording) {
                            Button(
                                enabled = !recorder.saving,
                                modifier = Modifier.weight(1f).testTag("start_trip"),
                                onClick = {
                                    if (LocationTracker.hasFineLocationPermission(context)) {
                                        startRecording()
                                    } else {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                            ),
                                        )
                                    }
                                },
                            ) { Text("开始记录") }
                        } else {
                            Button(
                                enabled = !recorder.saving,
                                modifier = Modifier.weight(1f).testTag("stop_save_trip"),
                                onClick = {
                                    scope.launch {
                                        recorder.stopAndSave(context, tripDao) { savedId ->
                                            selectedTripId = savedId
                                        }
                                    }
                                },
                            ) { Text("结束并保存") }
                        }
                        if (selectedTripId != null) {
                            OutlinedButton(
                                onClick = { selectedTripId = null },
                                modifier = Modifier.testTag("back_live_trip"),
                            ) { Text("返回实时") }
                        }
                    }
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = useOsmMap,
                    onClick = { useOsmMap = true },
                    label = { Text("真实底图 (OSM · WGS-84)") },
                    modifier = Modifier.testTag("view_osm"),
                )
                FilterChip(
                    selected = !useOsmMap,
                    onClick = { useOsmMap = false },
                    label = { Text("轨迹示意 (Canvas 离线)") },
                    modifier = Modifier.testTag("view_canvas"),
                )
                FilterChip(
                    selected = showCheckIns,
                    onClick = { showCheckIns = !showCheckIns },
                    label = { Text("设备打卡点 (${checkInRecords.size})") },
                    modifier = Modifier.testTag("toggle_checkins"),
                )
            }
        }

        item {
            Card(Modifier.fillMaxWidth().height(280.dp)) {
                if (useOsmMap) {
                    TripOsmMap(
                        points = displayPoints,
                        checkInRecords = checkInRecords,
                        showCheckIns = showCheckIns,
                        fitTriggerKey = selectedTripId ?: recorder.startedAt,
                        onOpenRecordDetail = onOpenRecordDetail,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    TripSketchCanvas(
                        points = displayPoints,
                        checkInRecords = checkInRecords,
                        showCheckIns = showCheckIns,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (showCheckIns && checkInRecords.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("巡检与异常定位事件（点击跳转详情）", style = MaterialTheme.typography.titleSmall)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        checkInRecords.forEach { rec ->
                            val isAbnormal = rec.resultType == InspectionResultType.ABNORMAL.name ||
                                rec.resultType == InspectionResultType.RECHECK_STILL_ABNORMAL.name
                            AssistChip(
                                onClick = { onOpenRecordDetail(rec.id) },
                                label = {
                                    Text(if (isAbnormal) "异常 · ${rec.deviceName}" else rec.deviceName)
                                },
                            )
                        }
                    }
                }
            }
        }

        item { Text("历史轨迹回看（共 ${savedTrips.size} 条）", style = MaterialTheme.typography.titleMedium) }
        if (savedTrips.isEmpty()) {
            item { Text("暂无已保存的巡检轨迹，点击「开始记录」体验 GPS 连续采点。") }
        } else {
            items(savedTrips, key = { it.id }) { trip ->
                val selected = trip.id == selectedTripId
                Card(
                    onClick = { selectedTripId = trip.id },
                    colors = if (selected) {
                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    } else {
                        CardDefaults.cardColors()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("trip_${trip.id}"),
                ) {
                    ListItem(
                        headlineContent = { Text("轨迹 #${trip.id} · ${trip.inspectorName}") },
                        supportingContent = {
                            Text("${trip.startedAt.formatTripTime()} · ${"%.1f".format(trip.totalDistanceMeters)} m · ${trip.validPointCount} 点")
                        },
                        trailingContent = { Text(if (selected) "回看中" else "查看 ›") },
                    )
                }
            }
        }
    }
}
