package com.example.inspectionlab4.location

import com.example.inspectionlab4.data.db.InspectionTripPoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class RawGpsSample(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val recordedAt: Long,
)

enum class FilterReason(val label: String) {
    ACCEPTED("有效入库"),
    STALE_TIMESTAMP("过期时间戳"),
    POOR_ACCURACY("精度差于50m"),
    TOO_CLOSE("静置抖动(<3m)"),
    SPEED_JUMP("瞬时速度异常(>12m/s)"),
}

data class FilterDecision(
    val reason: FilterReason,
    val distanceFromPrevMeters: Double = 0.0,
)

/**
 * GPS 四级去噪与 Haversine 球面测距引擎（武建志模块）。
 */
object TrackFilter {
    const val MAX_ACCURACY_METERS = 50f
    const val MIN_DISTANCE_METERS = 3.0
    const val MAX_WALKING_SPEED_MPS = 12.0
    private const val EARTH_RADIUS_METERS = 6371000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val radLat1 = Math.toRadians(lat1)
        val radLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2).pow(2) +
            cos(radLat1) * cos(radLat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun evaluate(sample: RawGpsSample, previous: InspectionTripPoint?): FilterDecision {
        if (previous != null && sample.recordedAt < previous.recordedAt) {
            return FilterDecision(FilterReason.STALE_TIMESTAMP)
        }
        if (sample.accuracy > MAX_ACCURACY_METERS) {
            return FilterDecision(FilterReason.POOR_ACCURACY)
        }
        if (previous == null) {
            return FilterDecision(FilterReason.ACCEPTED, distanceFromPrevMeters = 0.0)
        }
        val distance = haversineMeters(
            previous.latitude,
            previous.longitude,
            sample.latitude,
            sample.longitude,
        )
        if (distance < MIN_DISTANCE_METERS) {
            return FilterDecision(FilterReason.TOO_CLOSE, distance)
        }
        val elapsedSeconds = ((sample.recordedAt - previous.recordedAt).coerceAtLeast(1000L)) / 1000.0
        val speed = distance / elapsedSeconds
        if (speed > MAX_WALKING_SPEED_MPS) {
            return FilterDecision(FilterReason.SPEED_JUMP, distance)
        }
        return FilterDecision(FilterReason.ACCEPTED, distance)
    }
}
