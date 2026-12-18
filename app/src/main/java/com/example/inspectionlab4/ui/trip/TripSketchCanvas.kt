package com.example.inspectionlab4.ui.trip

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.location.RawGpsSample
import com.example.inspectionlab4.location.TrackFilter
import com.example.inspectionlab4.location.deviceLocation
import kotlin.math.cos

private val routeBlue = Color(0xFF1555C5)
private val checkInOrange = Color(0xFFAF450B)

private fun DrawScope.pin(center: Offset, color: Color, radius: Float) {
    drawCircle(Color.White, radius + 2.dp.toPx(), center)
    drawCircle(color, radius, center)
}

@Composable
fun TripSketchCanvas(
    points: List<InspectionTripPoint>,
    checkInRecords: List<InspectionRecord>,
    showCheckIns: Boolean,
    modifier: Modifier = Modifier,
    live: RawGpsSample? = null,
    recording: Boolean = false,
    history: Boolean = false,
    startedAt: Long? = null,
    endedAt: Long? = null,
) {
    val records = if (showCheckIns) {
        checkInRecords.filter { it.latitude != null && it.longitude != null }
    } else emptyList()
    // 预设设备的打卡顺序仅用于示意，独立于 GPS 采样和里程。
    val visits = records.filter {
        (!history || startedAt != null) &&
            (startedAt == null || it.recordedAt >= startedAt) &&
            (endedAt == null || it.recordedAt <= endedAt) &&
        deviceLocation(it.taskId) == (it.latitude to it.longitude)
    }.sortedWith(compareBy<InspectionRecord> { it.recordedAt }.thenBy { it.id })
    val showVisits = points.size < 2 && visits.any { it.taskId != visits.first().taskId }
    val route = points.map { it.latitude to it.longitude }
    val last = points.lastOrNull()
    val current = live?.takeIf {
        recording && last != null && it.accuracy <= TrackFilter.MAX_ACCURACY_METERS &&
            it.recordedAt >= last.recordedAt &&
            TrackFilter.haversineMeters(last.latitude, last.longitude, it.latitude, it.longitude) < TrackFilter.MIN_DISTANCE_METERS
    }
    val bounds = when {
        showVisits -> visits.map { it.latitude!! to it.longitude!! }
        route.isNotEmpty() -> route
        !recording && !history -> records.map { it.latitude!! to it.longitude!! }
        else -> emptyList()
    }
    val caption = when {
        route.size >= 2 -> if (recording) "绿点起点 · 蓝线 GPS 路线 · 蓝点当前位置" else "绿点起点 · 蓝线 GPS 路线 · 蓝点终点"
        showVisits -> "橙色虚线 · 按时间连接设备打卡点"
        recording && route.isEmpty() -> "正在等待 GPS 定位"
        recording -> "已定位起点，移动至少 3 米后显示路线"
        history && route.size == 1 -> "这次记录只有一个有效定位点"
        history -> "正在读取轨迹"
        else -> "点击开始记录，移动后查看 GPS 路线"
    }

    Box(modifier.background(Color(0xFFF5F8FC)).testTag("offline_route")) {
        Canvas(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 65.dp, bottom = 48.dp)) {
            val grid = Color(0xFFDDE6F1)
            val step = 24.dp.toPx()
            for (i in 0..(size.width / step).toInt()) {
                drawLine(grid, Offset(i * step, 0f), Offset(i * step, size.height))
            }
            for (i in 0..(size.height / step).toInt()) {
                drawLine(grid, Offset(0f, i * step), Offset(size.width, i * step))
            }
            if (bounds.isEmpty()) return@Canvas

            // 统一两轴的米制比例，短距离留出移动空间，远处的打卡点不参与路线缩放。
            val north = bounds.maxOf { it.first }
            val south = bounds.minOf { it.first }
            val east = bounds.maxOf { it.second }
            val west = bounds.minOf { it.second }
            val midLat = (north + south) / 2
            val midLon = (east + west) / 2
            val metersLat = 111195.0
            val metersLon = metersLat * cos(Math.toRadians(midLat))
            val scale = minOf(
                size.width / ((east - west) * metersLon).coerceAtLeast(24.0),
                size.height / ((north - south) * metersLat).coerceAtLeast(24.0),
            )
            fun project(lat: Double, lon: Double) = Offset(
                center.x + ((lon - midLon) * metersLon * scale).toFloat(),
                center.y - ((lat - midLat) * metersLat * scale).toFloat(),
            )
            if (showVisits) {
                val path = Path()
                visits.forEachIndexed { index, record ->
                    val p = project(record.latitude!!, record.longitude!!)
                    if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, checkInOrange, style = Stroke(
                    width = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())),
                ))
            }
            val visibleRecords = if (showVisits) visits else records
            visibleRecords.forEach { record ->
                val p = project(record.latitude!!, record.longitude!!)
                if (p.x !in 0f..size.width || p.y !in 0f..size.height) return@forEach
                val abnormal = record.resultType == InspectionResultType.ABNORMAL.name ||
                    record.resultType == InspectionResultType.RECHECK_STILL_ABNORMAL.name
                pin(p, if (abnormal) Color(0xFFB3261E) else Color(0xFF00756F), 5.dp.toPx())
            }
            if (route.isEmpty() || showVisits) return@Canvas
            val offsets = route.map { project(it.first, it.second) }
            if (offsets.size >= 2) {
                val path = Path()
                offsets.forEachIndexed { index, p ->
                    if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, routeBlue, style = Stroke(
                    width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                ))
            }
            pin(offsets.first(), Color(0xFF008150), 8.dp.toPx())
            val position = current?.let { project(it.latitude, it.longitude) } ?: offsets.last()
            if (recording) drawCircle(routeBlue.copy(alpha = 0.15f), 12.dp.toPx(), position)
            if (recording || offsets.size > 1) pin(position, routeBlue, 5.dp.toPx())
        }
        Text(
            text = caption,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF263D5C),
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}
