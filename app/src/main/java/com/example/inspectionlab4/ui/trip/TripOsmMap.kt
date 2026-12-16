package com.example.inspectionlab4.ui.trip

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.data.model.InspectionResultType
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DEFAULT_CAMPUS_CENTER = GeoPoint(28.1928, 112.9438)

/**
 * 开源 osmdroid 真实底图渲染组件（免商业 Key，原生 WGS-84 无偏绘制）。
 */
@Composable
fun TripOsmMap(
    points: List<InspectionTripPoint>,
    checkInRecords: List<InspectionRecord>,
    showCheckIns: Boolean,
    fitTriggerKey: Any?,
    onOpenRecordDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mapView = remember(context) {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.5)
            controller.setCenter(DEFAULT_CAMPUS_CENTER)
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { map ->
            map.overlays.clear()

            val geoPoints = points.map { GeoPoint(it.latitude, it.longitude) }
            if (geoPoints.size >= 2) {
                val routeLine = Polyline(map).apply {
                    setPoints(geoPoints)
                    outlinePaint.color = 0xFF164BB8.toInt()
                    outlinePaint.strokeWidth = 10f
                }
                map.overlays.add(routeLine)
            }

            if (geoPoints.isNotEmpty()) {
                map.overlays.add(
                    Marker(map).apply {
                        position = geoPoints.first()
                        title = "巡检起点"
                        snippet = "WGS-84: ${"%.5f".format(geoPoints.first().latitude)}, ${"%.5f".format(geoPoints.first().longitude)}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    },
                )
                if (geoPoints.size > 1) {
                    map.overlays.add(
                        Marker(map).apply {
                            position = geoPoints.last()
                            title = "最新/终点位置"
                            snippet = "共 ${geoPoints.size} 个有效点"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        },
                    )
                }
            }

            if (showCheckIns) {
                val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.SIMPLIFIED_CHINESE)
                checkInRecords.forEach { record ->
                    val lat = record.latitude ?: return@forEach
                    val lon = record.longitude ?: return@forEach
                    val isAbnormal = record.resultType == InspectionResultType.ABNORMAL.name ||
                        record.resultType == InspectionResultType.RECHECK_STILL_ABNORMAL.name
                    val statusTag = if (isAbnormal) "【异常】" else "【巡检】"
                    map.overlays.add(
                        Marker(map).apply {
                            position = GeoPoint(lat, lon)
                            title = "$statusTag${record.deviceName}"
                            snippet = "${record.location} · ${record.inspectorName} · ${formatter.format(Date(record.recordedAt))}（点击查看详情）"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            setOnMarkerClickListener { marker, _ ->
                                marker.showInfoWindow()
                                onOpenRecordDetail(record.id)
                                true
                            }
                        },
                    )
                }
            }

            val focusPoints = buildList {
                addAll(geoPoints)
                if (isEmpty() && showCheckIns) {
                    checkInRecords.forEach { rec ->
                        val lat = rec.latitude
                        val lon = rec.longitude
                        if (lat != null && lon != null) add(GeoPoint(lat, lon))
                    }
                }
            }

            if (focusPoints.size >= 2) {
                runCatching {
                    val box = BoundingBox.fromGeoPointsSafe(focusPoints)
                    map.post { map.zoomToBoundingBox(box, false, 64) }
                }
            } else if (focusPoints.size == 1) {
                map.controller.setCenter(focusPoints.first())
            } else if (fitTriggerKey != null) {
                map.controller.setCenter(DEFAULT_CAMPUS_CENTER)
            }

            map.invalidate()
        },
    )
}
