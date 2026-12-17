package com.example.inspectionlab4.ui.trip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.data.model.InspectionResultType
import kotlin.math.cos

/**
 * 纯 Compose Canvas 离线轨迹示意画布（无网或瓦片受限时的 100% 兜底视图）。
 */
@Composable
fun TripSketchCanvas(
    points: List<InspectionTripPoint>,
    checkInRecords: List<InspectionRecord>,
    showCheckIns: Boolean,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val trackBlue = Color(0xFF164BB8)
    val startGreen = Color(0xFF1E8E3E)
    val abnormalRed = Color(0xFFB3261E)
    val normalTeal = Color(0xFF006A6A)
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)

    val visibleCheckIns = if (showCheckIns) {
        checkInRecords.filter { it.latitude != null && it.longitude != null }
    } else {
        emptyList()
    }

    Box(modifier.background(bgColor)) {
        Canvas(Modifier.fillMaxSize()) {
            val cols = 6
            val rows = 6
            for (i in 1 until cols) {
                val x = size.width * i / cols
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            }
            for (j in 1 until rows) {
                val y = size.height * j / rows
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }

            val allCoords = buildList {
                points.forEach { add(it.latitude to it.longitude) }
                visibleCheckIns.forEach { add(it.latitude!! to it.longitude!!) }
            }
            if (allCoords.isEmpty()) return@Canvas

            val refLat = allCoords.first().first
            val lonScale = cos(Math.toRadians(refLat)).coerceAtLeast(0.2)
            val xs = allCoords.map { it.second * lonScale }
            val ys = allCoords.map { it.first }
            val minX = xs.min()
            val maxX = xs.max()
            val minY = ys.min()
            val maxY = ys.max()
            val spanX = maxX - minX
            val spanY = maxY - minY

            val padX = 28.dp.toPx()
            val padTop = 82.dp.toPx()
            val padBottom = 160.dp.toPx()
            val drawW = (size.width - padX * 2).coerceAtLeast(1f)
            val drawH = (size.height - padTop - padBottom).coerceAtLeast(1f)

            fun project(lat: Double, lon: Double): Offset {
                val xRatio = if (spanX < 1e-6) 0.5f else ((lon * lonScale - minX) / spanX).toFloat()
                val yRatio = if (spanY < 1e-6) 0.5f else ((lat - minY) / spanY).toFloat()
                return Offset(
                    x = padX + xRatio * drawW,
                    y = padTop + (1f - yRatio) * drawH,
                )
            }

            if (points.isNotEmpty()) {
                val offsets = points.map { project(it.latitude, it.longitude) }
                if (offsets.size >= 2) {
                    val route = Path().apply {
                        moveTo(offsets.first().x, offsets.first().y)
                        offsets.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = route,
                        color = trackBlue,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                drawCircle(startGreen, radius = 7.dp.toPx(), center = offsets.first())
                if (offsets.size > 1) {
                    drawCircle(trackBlue, radius = 6.dp.toPx(), center = offsets.last())
                }
            }

            visibleCheckIns.forEach { record ->
                val center = project(record.latitude!!, record.longitude!!)
                val isAbnormal = record.resultType == InspectionResultType.ABNORMAL.name ||
                    record.resultType == InspectionResultType.RECHECK_STILL_ABNORMAL.name
                drawCircle(
                    color = if (isAbnormal) abnormalRed else normalTeal,
                    radius = 6.dp.toPx(),
                    center = center,
                )
            }
        }

        if (points.isEmpty() && visibleCheckIns.isEmpty()) {
            Text(
                "暂无轨迹点，点击「开始记录」并通过模拟器发送 GPS 路线",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).padding(16.dp),
            )
        } else {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 50.dp),
            ) {
                Text(
                    "绿点:起点  蓝线:轨迹  红/青点:设备打卡",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
