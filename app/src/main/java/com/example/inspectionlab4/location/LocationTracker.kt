package com.example.inspectionlab4.location

import android.content.Context

/**
 * 契约接口：向巡检表单提供可选单点 WGS-84 坐标。
 *
 * TODO(武建志): 在 feat/location-trip 分支中实现：
 *  1. 检查 FINE/COARSE 权限后读取 LocationManager.GPS_PROVIDER / NETWORK_PROVIDER 最新有效缓存点；
 *  2. 实现连续定位监听生命周期注册与注销；
 *  3. 无权限或无缓存时安全返回 null，不得阻塞巡检表单保存。
 */
object LocationTracker {
    fun getLastKnownWgs84(context: Context): Pair<Double, Double>? = null
}
