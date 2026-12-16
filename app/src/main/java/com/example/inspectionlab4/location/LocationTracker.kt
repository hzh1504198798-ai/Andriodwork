package com.example.inspectionlab4.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

/**
 * 定位采集封装（武建志模块）：
 *  - 保持 getLastKnownWgs84 契约签名，供巡检表单安全获取可选定位点；
 *  - ObserveGpsUpdates 绑定页面生命周期与 ON_RESUME / ON_PAUSE，及时注销监听避免耗电与泄漏。
 */
object LocationTracker {
    fun hasFineLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    fun hasAnyLocationPermission(context: Context): Boolean =
        hasFineLocationPermission(context) ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

    fun isGpsEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownWgs84(context: Context): Pair<Double, Double>? {
        if (!hasAnyLocationPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        val freshest = providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
        return freshest?.let { it.latitude to it.longitude }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun ObserveGpsUpdates(
    enabled: Boolean,
    onSample: (RawGpsSample) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val currentOnSample by rememberUpdatedState(onSample)
    val currentOnError by rememberUpdatedState(onError)

    DisposableEffect(enabled, context) {
        if (!enabled || !LocationTracker.hasFineLocationPermission(context)) {
            onDispose {}
        } else {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (manager == null) {
                currentOnError("设备未提供定位服务")
                onDispose {}
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        val time = if (location.time > 0L) location.time else System.currentTimeMillis()
                        val acc = if (location.hasAccuracy()) location.accuracy else 10f
                        currentOnSample(
                            RawGpsSample(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                accuracy = acc,
                                recordedAt = time,
                            ),
                        )
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                    override fun onProviderDisabled(provider: String) {
                        if (provider == LocationManager.GPS_PROVIDER) {
                            currentOnError("GPS 定位开关已关闭，请开启后继续采样")
                        }
                    }
                }

                fun registerListener() {
                    try {
                        val provider = if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                            LocationManager.GPS_PROVIDER
                        } else {
                            LocationManager.NETWORK_PROVIDER
                        }
                        manager.requestLocationUpdates(
                            provider,
                            1000L,
                            0f,
                            listener,
                            Looper.getMainLooper(),
                        )
                    } catch (e: Exception) {
                        currentOnError("无法启动定位监听：${e.message ?: e.javaClass.simpleName}")
                    }
                }

                fun unregisterListener() {
                    runCatching { manager.removeUpdates(listener) }
                }

                registerListener()
                val lifecycleOwner = context as? LifecycleOwner
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> registerListener()
                        Lifecycle.Event.ON_PAUSE -> unregisterListener()
                        else -> Unit
                    }
                }
                lifecycleOwner?.lifecycle?.addObserver(observer)

                onDispose {
                    lifecycleOwner?.lifecycle?.removeObserver(observer)
                    unregisterListener()
                }
            }
        }
    }
}
