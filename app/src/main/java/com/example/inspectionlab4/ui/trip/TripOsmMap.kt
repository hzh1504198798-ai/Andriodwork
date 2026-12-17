package com.example.inspectionlab4.ui.trip

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.location.CoordinateTransform
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DEFAULT_LAT_WGS84 = 28.1928
private const val DEFAULT_LON_WGS84 = 112.9438

enum class MapTileMode {
    AMAP_GCJ02,
    OSM_WGS84,
}

private val AMAP_ZH_TILE_SOURCE = object : OnlineTileSourceBase(
    "AmapVectorZhV1",
    3,
    18,
    256,
    ".png",
    arrayOf(
        "https://webrd01.is.autonavi.com/appmaptile",
        "https://webrd02.is.autonavi.com/appmaptile",
        "https://webrd03.is.autonavi.com/appmaptile",
        "https://webrd04.is.autonavi.com/appmaptile",
    ),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl?lang=zh_cn&size=1&scale=1&style=8&x=$x&y=$y&z=$z"
    }
}

private val OSM_COMPLIANT_TILE_SOURCE = object : OnlineTileSourceBase(
    "OsmCampusInspectV2",
    1,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl$z/$x/$y$mImageFilenameEnding"
    }
}

private fun toMapGeoPoint(wgsLat: Double, wgsLon: Double, tileMode: MapTileMode): GeoPoint =
    when (tileMode) {
        MapTileMode.AMAP_GCJ02 -> {
            val (gcjLat, gcjLon) = CoordinateTransform.wgs84ToGcj02(wgsLat, wgsLon)
            GeoPoint(gcjLat, gcjLon)
        }
        MapTileMode.OSM_WGS84 -> GeoPoint(wgsLat, wgsLon)
    }

/**
 * 真实底图渲染组件：
 *  - 高德中文底图模式：渲染层调用 CoordinateTransform.wgs84ToGcj02() 对原始 WGS-84 采样实时纠偏；
 *  - OSM 底图模式：直接无偏绘制 WGS-84 坐标（使用非 com.example.* 合规 User-Agent 避免 403）。
 */
@Composable
fun TripOsmMap(
    points: List<InspectionTripPoint>,
    checkInRecords: List<InspectionRecord>,
    showCheckIns: Boolean,
    tileMode: MapTileMode,
    fitTriggerKey: Any?,
    onOpenRecordDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mapView = remember(context) {
        val cfg = Configuration.getInstance()
        cfg.load(context, context.getSharedPreferences("osmdroid_cfg_v2", Context.MODE_PRIVATE))
        cfg.userAgentValue = "CampusInspect/1.0 (+https://github.com/hzh1504198798-ai/Andriodwork)"
        val baseDir = File(context.cacheDir, "osmdroid_v2")
        cfg.osmdroidBasePath = baseDir
        cfg.osmdroidTileCache = File(baseDir, "tiles")

        MapView(context).apply {
            setTileSource(if (tileMode == MapTileMode.AMAP_GCJ02) AMAP_ZH_TILE_SOURCE else OSM_COMPLIANT_TILE_SOURCE)
            tag = tileMode
            setMultiTouchControls(true)
            controller.setZoom(16.5)
            controller.setCenter(toMapGeoPoint(DEFAULT_LAT_WGS84, DEFAULT_LON_WGS84, tileMode))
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
            if (map.tag != tileMode) {
                map.setTileSource(
                    if (tileMode == MapTileMode.AMAP_GCJ02) AMAP_ZH_TILE_SOURCE else OSM_COMPLIANT_TILE_SOURCE,
                )
                map.tag = tileMode
            }
            map.overlays.clear()

            val geoPoints = points.map { toMapGeoPoint(it.latitude, it.longitude, tileMode) }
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
                        snippet = "WGS-84: ${"%.5f".format(points.first().latitude)}, ${"%.5f".format(points.first().longitude)}"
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
                            position = toMapGeoPoint(lat, lon, tileMode)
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
                        if (lat != null && lon != null) add(toMapGeoPoint(lat, lon, tileMode))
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
                map.controller.setCenter(toMapGeoPoint(DEFAULT_LAT_WGS84, DEFAULT_LON_WGS84, tileMode))
            }

            map.invalidate()
        },
    )
}
