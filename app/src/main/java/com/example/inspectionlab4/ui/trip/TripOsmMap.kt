package com.example.inspectionlab4.ui.trip

import android.content.Context
import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.location.CoordinateTransform
import com.example.inspectionlab4.location.RawGpsSample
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
    WORLD,
}

private val WORLD_STREETS = object : OnlineTileSourceBase(
    "EsriWorldStreets", 1, 18, 256, ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"),
) {
    override fun getTileURLString(index: Long): String {
        val zoom = MapTileIndex.getZoom(index)
        return "$baseUrl$zoom/${MapTileIndex.getY(index)}/${MapTileIndex.getX(index)}"
    }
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
        MapTileMode.OSM_WGS84, MapTileMode.WORLD -> GeoPoint(wgsLat, wgsLon)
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
    live: RawGpsSample?,
    initialCenter: Pair<Double, Double>?,
    onUnavailable: () -> Unit,
    onOpenRecordDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mapView = remember(context, tileMode) {
        val cfg = Configuration.getInstance()
        cfg.load(context, context.getSharedPreferences("osmdroid_cfg_v2", Context.MODE_PRIVATE))
        cfg.userAgentValue = "CampusInspect/1.0 (+https://github.com/hzh1504198798-ai/Andriodwork)"
        val baseDir = File(context.cacheDir, "osmdroid_v2")
        cfg.osmdroidBasePath = baseDir
        cfg.osmdroidTileCache = File(baseDir, "tiles")

        MapView(context).apply {
            setTileSource(when (tileMode) {
                MapTileMode.AMAP_GCJ02 -> AMAP_ZH_TILE_SOURCE
                MapTileMode.OSM_WGS84 -> OSM_COMPLIANT_TILE_SOURCE
                MapTileMode.WORLD -> WORLD_STREETS
            })
            setMaxZoomLevel(18.0)
            setMultiTouchControls(true)
            controller.setZoom(17.0)
            controller.setCenter(toMapGeoPoint(DEFAULT_LAT_WGS84, DEFAULT_LON_WGS84, tileMode))
        }
    }

    val fallback = rememberUpdatedState(onUnavailable)
    LaunchedEffect(mapView) {
        var missingSeconds = 0
        while (true) {
            delay(1000)
            val tiles = mapView.mapOverlay.tileStates
            if (!mapView.isShown || tiles.upToDate + tiles.expired > 0) {
                missingSeconds = 0
            } else if (++missingSeconds >= 7) {
                fallback.value()
                break
            }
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

            val geoPoints = points.map { toMapGeoPoint(it.latitude, it.longitude, tileMode) }
            if (geoPoints.size >= 2) {
                val routeLine = Polyline(map).apply {
                    setPoints(geoPoints)
                    outlinePaint.color = 0xFF164BB8.toInt()
                    outlinePaint.strokeWidth = 10f
                }
                map.overlays.add(routeLine)
            }

            val fix = live?.let { toMapGeoPoint(it.latitude, it.longitude, tileMode) }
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

            fun drawPoint(point: GeoPoint, label: String, color: Int) {
                val density = context.resources.displayMetrics.density
                val diameter = (14 * density).toInt()
                map.overlays.add(Marker(map).apply {
                    position = point
                    title = label
                    icon = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setSize(diameter, diameter)
                        setColor(color)
                        setStroke((2 * density).toInt(), android.graphics.Color.WHITE)
                    }
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })
            }
            geoPoints.firstOrNull()?.let { drawPoint(it, "巡检起点", 0xFF008463.toInt()) }
            if (fix != null) {
                drawPoint(fix, "实时位置", 0xFF164BB8.toInt())
            } else if (geoPoints.size > 1) {
                drawPoint(geoPoints.last(), "巡检终点", 0xFF164BB8.toInt())
            }
            val focus = fix ?: geoPoints.lastOrNull() ?: initialCenter?.let {
                toMapGeoPoint(it.first, it.second, tileMode)
            } ?: checkInRecords
                .firstOrNull { showCheckIns && it.latitude != null && it.longitude != null }
                ?.let { toMapGeoPoint(it.latitude!!, it.longitude!!, tileMode) }
                ?: toMapGeoPoint(DEFAULT_LAT_WGS84, DEFAULT_LON_WGS84, tileMode)
            if (map.tag != focus) {
                map.tag = focus
                if (fix == null && geoPoints.size > 1) {
                    val box = BoundingBox.fromGeoPointsSafe(geoPoints)
                    map.post { if (map.tag == focus) map.zoomToBoundingBox(box, false, 80) }
                } else {
                    map.controller.setCenter(focus)
                }
            }

            map.invalidate()
        },
    )
}
