package com.example.inspectionlab4.location

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 坐标系说明与 WGS-84 ↔ GCJ-02 转换工具（武建志模块）。
 */
object CoordinateTransform {
    const val COORDINATE_POLICY_NOTE: String =
        "1. 定位来源：Android 原生 LocationManager.GPS_PROVIDER（或模拟路线 GPX）采集标准 WGS-84 经纬度。\n" +
            "2. 数据存储：Room 数据库（inspection_trip_points 与 inspection_records）严格保存原始 WGS-84 坐标，不污染底层采样。\n" +
            "3. 底图渲染：主视图采用开源 osmdroid（OpenStreetMap 底图同为 WGS-84 坐标系），可直接无偏移绘制折线与打卡标记；" +
            "如切换国内高德/腾讯等加密底图，则在渲染层调用 wgs84ToGcj02() 实时纠偏，不改写数据库原始值；离线或瓦片受限时可一键切换 Compose Canvas 轨迹示意视图。"

    private const val EARTH_RADIUS_A = 6378245.0
    private const val ECCENTRICITY_SQ = 0.00669342162296594323

    fun outOfChina(lat: Double, lon: Double): Boolean =
        lon < 72.004 || lon > 137.8347 || lat < 0.8293 || lat > 55.8271

    fun wgs84ToGcj02(lat: Double, lon: Double): Pair<Double, Double> {
        if (outOfChina(lat, lon)) return lat to lon
        val dLat = transformLat(lon - 105.0, lat - 35.0)
        val dLon = transformLon(lon - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - ECCENTRICITY_SQ * magic * magic
        val sqrtMagic = sqrt(magic)
        val adjustedLat = (dLat * 180.0) / ((EARTH_RADIUS_A * (1 - ECCENTRICITY_SQ)) / (magic * sqrtMagic) * PI)
        val adjustedLon = (dLon * 180.0) / (EARTH_RADIUS_A / sqrtMagic * cos(radLat) * PI)
        return (lat + adjustedLat) to (lon + adjustedLon)
    }

    fun gcj02ToWgs84(lat: Double, lon: Double): Pair<Double, Double> {
        if (outOfChina(lat, lon)) return lat to lon
        val (gLat, gLon) = wgs84ToGcj02(lat, lon)
        return (lat * 2 - gLat) to (lon * 2 - gLon)
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLon(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
