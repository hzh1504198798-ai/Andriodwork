package com.example.inspectionlab4.ui.trip

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripDao
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.location.CoordinateTransform
import com.example.inspectionlab4.location.LocationTracker
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
import com.example.inspectionlab4.ui.theme.GradientPageBox
import com.example.inspectionlab4.ui.theme.StatusPill
import com.example.inspectionlab4.ui.theme.WhiteCard
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TripViewMode(val label: String) {
    AMAP_GCJ02("高德"),
    WORLD("全球街道"),
    OSM_WGS84("OSM"),
    CANVAS_OFFLINE("离线轨迹"),
}

private fun Long.formatTripTime(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.SIMPLIFIED_CHINESE).format(Date(this))

/**
 * 巡检轨迹录制、地图绘制与历史回看主页面（方案 C 沉浸式悬浮大地图布局，武建志模块）。
 */
@Composable
fun InspectionTripScreen(
    tripDao: InspectionTripDao,
    checkInRecords: List<InspectionRecord>,
    onOpenRecordDetail: (Long) -> Unit,
    recorder: InspectionTripRecorder = remember { InspectionTripRecorder() },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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

    var showCheckIns by rememberSaveable { mutableStateOf(true) }
    var showCoordPolicy by rememberSaveable { mutableStateOf(false) }

    val startRecording = {
        selectedTripId = null
        recorder.start()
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

    val displayPoints = if (selectedTripId == null) recorder.points else storedPoints

    val live = recorder.latest.takeIf { recorder.recording && selectedTripId == null }
    val checkIn = checkInRecords.firstOrNull { showCheckIns && it.latitude != null && it.longitude != null }
    val initialCenter = remember(context, recorder.recording, selectedTripId) {
        if (selectedTripId == null) LocationTracker.getLastKnownWgs84(context) else null
    }
    val lat = live?.latitude ?: displayPoints.lastOrNull()?.latitude ?: initialCenter?.first ?: checkIn?.latitude
    val lon = live?.longitude ?: displayPoints.lastOrNull()?.longitude ?: initialCenter?.second ?: checkIn?.longitude
    val abroad = lat != null && lon != null && CoordinateTransform.outOfChina(lat, lon)
    val preferred = if (abroad) TripViewMode.WORLD else TripViewMode.AMAP_GCJ02
    var onlineMode by remember(preferred, selectedTripId, recorder.startedAt) { mutableStateOf(preferred) }
    val viewMode = if (recorder.offlineSelected) TripViewMode.CANVAS_OFFLINE else onlineMode
    var fallback by remember(preferred, selectedTripId, recorder.startedAt) { mutableStateOf(false) }

    GradientPageBox(headerTopColor = CampusColors.BlueHeaderTop) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "巡检轨迹",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = CampusColors.TextPrimary,
                    )
                    Surface(
                        onClick = { showCoordPolicy = !showCoordPolicy },
                        shape = RoundedCornerShape(50),
                        color = Color.White,
                        border = BorderStroke(1.dp, CampusColors.CardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.INFO,
                                tint = CampusColors.BluePrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (showCoordPolicy) "收起说明" else "坐标系说明",
                                style = MaterialTheme.typography.labelLarge,
                                color = CampusColors.BluePrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            if (showCoordPolicy) {
                item {
                    WhiteCard(
                        containerColor = CampusColors.BlueSoft,
                        borderColor = CampusColors.BluePrimary.copy(alpha = 0.2f),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text(
                            text = "坐标来源与底图坐标系处理",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CampusColors.BluePrimary,
                        )
                        Text(
                            text = CoordinateTransform.COORDINATE_POLICY_NOTE,
                            style = MaterialTheme.typography.bodySmall,
                            color = CampusColors.TextPrimary,
                        )
                    }
                }
            }

            item {
                val activeDistance = selectedTrip?.totalDistanceMeters ?: recorder.totalDistanceMeters
                val validCount = selectedTrip?.validPointCount ?: recorder.points.size
                val filteredCount = selectedTrip?.filteredCount ?: recorder.filteredCount
                val statusText = when {
                    selectedTrip != null -> "正在回看轨迹 #${selectedTrip.id}（${selectedTrip.inspectorName}）"
                    recorder.recording -> "正在连续采点：${recorder.lastFilterNotice}"
                    else -> recorder.lastFilterNotice
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(290.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CampusColors.CardBorder),
                        shadowElevation = 2.dp,
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            if (viewMode == TripViewMode.CANVAS_OFFLINE) {
                                TripSketchCanvas(
                                    points = displayPoints,
                                    checkInRecords = checkInRecords,
                                    showCheckIns = showCheckIns,
                                    modifier = Modifier.fillMaxSize(),
                                    live = live,
                                    recording = recorder.recording && selectedTripId == null,
                                    history = selectedTripId != null,
                                    startedAt = selectedTrip?.startedAt ?: recorder.startedAt.takeIf {
                                        selectedTripId == null && recorder.recording
                                    },
                                    endedAt = selectedTrip?.endedAt,
                                )
                            } else {
                                val source = when (viewMode) {
                                    TripViewMode.AMAP_GCJ02 -> MapTileMode.AMAP_GCJ02
                                    TripViewMode.OSM_WGS84 -> MapTileMode.OSM_WGS84
                                    else -> MapTileMode.WORLD
                                }
                                key(source, selectedTripId, recorder.startedAt) {
                                    TripOsmMap(
                                        points = displayPoints,
                                        checkInRecords = checkInRecords,
                                        showCheckIns = showCheckIns,
                                        tileMode = source,
                                        live = live,
                                        initialCenter = initialCenter,
                                        onUnavailable = {
                                            fallback = true
                                            onlineMode = if (source == MapTileMode.WORLD) TripViewMode.CANVAS_OFFLINE
                                                else TripViewMode.WORLD
                                        },
                                        onOpenRecordDetail = onOpenRecordDetail,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Text(
                                    when (source) {
                                        MapTileMode.WORLD -> "Esri · HERE · Garmin · © OpenStreetMap contributors"
                                        MapTileMode.OSM_WGS84 -> "© OpenStreetMap contributors"
                                        MapTileMode.AMAP_GCJ02 -> "© 高德地图"
                                    },
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                        .background(Color.White.copy(alpha = 0.85f)).padding(4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                TripViewMode.entries.filterNot { abroad && it == TripViewMode.AMAP_GCJ02 }.forEach { mode ->
                                    val selected = viewMode == mode
                                    Surface(
                                        onClick = {
                                            fallback = false
                                            recorder.offlineSelected = mode == TripViewMode.CANVAS_OFFLINE
                                            if (!recorder.offlineSelected) onlineMode = mode
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) CampusColors.BluePrimary else Color.White.copy(alpha = 0.95f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) CampusColors.BluePrimary else CampusColors.CardBorder,
                                        ),
                                        shadowElevation = 3.dp,
                                        modifier = Modifier.testTag("view_${mode.name.lowercase()}"),
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else CampusColors.TextPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showCheckIns = !showCheckIns },
                                    shape = RoundedCornerShape(50),
                                    color = if (showCheckIns) CampusColors.MintPrimary else Color.White.copy(alpha = 0.95f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (showCheckIns) CampusColors.MintPrimary else CampusColors.CardBorder,
                                    ),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.testTag("toggle_checkins"),
                                ) {
                                    Text(
                                        text = "打卡 (${checkInRecords.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (showCheckIns) Color.White else CampusColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }

                        }
                    }
                    WhiteCard(
                        cornerRadius = 18.dp,
                        elevation = 6.dp,
                        containerColor = Color.White.copy(alpha = 0.96f),
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(36.dp),
                                shape = CircleShape,
                                color = if (recorder.recording) CampusColors.CoralSoft else CampusColors.BlueSoft,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CampusIcon(
                                        kind = if (recorder.recording) CampusIconKind.LOCATION else CampusIconKind.PLAY,
                                        tint = if (recorder.recording) CampusColors.CoralError else CampusColors.BluePrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = CampusColors.TextPrimary,
                                )
                                Text(
                                    text = "里程 ${"%.1f".format(activeDistance)} m · 有效点 $validCount · 已过滤噪点 $filteredCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CampusColors.TextSecondary,
                                    modifier = Modifier.testTag("trip_metrics"),
                                )
                            }
                            if (selectedTripId != null) {
                                Surface(
                                    onClick = { selectedTripId = null },
                                    shape = RoundedCornerShape(50),
                                    color = CampusColors.BlueSoft,
                                    modifier = Modifier.testTag("back_live_trip"),
                                ) {
                                    Text(
                                        text = "返回实时",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CampusColors.BluePrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                        if (live != null) {
                            Text(
                                "纬度 %.6f　经度 %.6f".format(Locale.US, live.latitude, live.longitude),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("live_coords"),
                            )
                            Text(
                                "WGS-84 · 精度 ±%.1f m · 第 %d 次采样".format(Locale.US, live.accuracy, recorder.rawPointCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = CampusColors.TextSecondary,
                            )
                            if (recorder.canResetStart) {
                                TextButton(onClick = recorder::resetStart) { Text("用当前位置重设起点") }
                            }
                        }
                        if (fallback) {
                            Text("底图加载超时，已切换到${viewMode.label}", style = MaterialTheme.typography.bodySmall)
                        }
                        recorder.message?.let {
                            Text(
                                text = it,
                                color = CampusColors.CoralError,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (!recorder.recording) {
                            Button(
                                enabled = !recorder.saving,
                                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("start_trip"),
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
                            ) {
                                CampusIcon(CampusIconKind.PLAY, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("开始记录", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                enabled = !recorder.saving,
                                colors = ButtonDefaults.buttonColors(containerColor = CampusColors.CoralError),
                                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("stop_save_trip"),
                                onClick = {
                                    scope.launch {
                                        recorder.stopAndSave(context, tripDao) { savedId ->
                                            selectedTripId = savedId
                                        }
                                    }
                                },
                            ) {
                                CampusIcon(CampusIconKind.CHECK, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("结束并保存", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (showCheckIns && checkInRecords.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "巡检与异常定位事件（点击跳转详情）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CampusColors.TextPrimary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            checkInRecords.forEach { rec ->
                                val isAbnormal = rec.resultType == InspectionResultType.ABNORMAL.name ||
                                    rec.resultType == InspectionResultType.RECHECK_STILL_ABNORMAL.name
                                Surface(
                                    onClick = { onOpenRecordDetail(rec.id) },
                                    shape = RoundedCornerShape(50),
                                    color = if (isAbnormal) CampusColors.CoralSoft else Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isAbnormal) CampusColors.CoralError.copy(alpha = 0.3f) else CampusColors.CardBorder,
                                    ),
                                ) {
                                    Text(
                                        text = if (isAbnormal) "异常 · ${rec.deviceName}" else rec.deviceName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isAbnormal) CampusColors.CoralError else CampusColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "历史轨迹回看（共 ${savedTrips.size} 条）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CampusColors.TextPrimary,
                )
            }

            if (savedTrips.isEmpty()) {
                item {
                    WhiteCard {
                        Text(
                            text = "结束并保存后，可在这里回看巡检路线。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CampusColors.TextSecondary,
                        )
                    }
                }
            } else {
                items(savedTrips, key = { it.id }) { trip ->
                    val selected = trip.id == selectedTripId
                    WhiteCard(
                        onClick = { selectedTripId = trip.id },
                        cornerRadius = 16.dp,
                        containerColor = if (selected) CampusColors.BlueSoft else Color.White,
                        borderColor = if (selected) CampusColors.BluePrimary else CampusColors.CardBorder,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("trip_${trip.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape,
                                color = if (selected) CampusColors.BluePrimary else CampusColors.BlueSoft,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CampusIcon(
                                        kind = CampusIconKind.LOCATION,
                                        tint = if (selected) Color.White else CampusColors.BluePrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "轨迹 #${trip.id} · ${trip.inspectorName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CampusColors.TextPrimary,
                                )
                                Text(
                                    text = "${trip.startedAt.formatTripTime()} · ${"%.1f".format(trip.totalDistanceMeters)} m · ${trip.validPointCount} 点",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CampusColors.TextSecondary,
                                )
                            }
                            StatusPill(
                                text = if (selected) "回看中" else "查看",
                                containerColor = if (selected) CampusColors.BluePrimary else CampusColors.PageBg,
                                contentColor = if (selected) Color.White else CampusColors.TextSecondary,
                            )
                            CampusIcon(
                                kind = CampusIconKind.ARROW_RIGHT,
                                tint = CampusColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
