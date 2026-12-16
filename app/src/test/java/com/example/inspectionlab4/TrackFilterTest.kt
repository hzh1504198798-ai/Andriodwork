package com.example.inspectionlab4

import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.location.CoordinateTransform
import com.example.inspectionlab4.location.FilterReason
import com.example.inspectionlab4.location.RawGpsSample
import com.example.inspectionlab4.location.TrackFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFilterTest {
    private fun point(
        lat: Double,
        lon: Double,
        timeMs: Long,
        sequence: Int = 0,
    ) = InspectionTripPoint(
        sequence = sequence,
        latitude = lat,
        longitude = lon,
        accuracy = 8f,
        recordedAt = timeMs,
    )

    @Test
    fun firstValidSampleIsAcceptedWithZeroDistance() {
        val sample = RawGpsSample(28.1912, 112.9428, accuracy = 10f, recordedAt = 10_000L)
        val decision = TrackFilter.evaluate(sample, previous = null)
        assertEquals(FilterReason.ACCEPTED, decision.reason)
        assertEquals(0.0, decision.distanceFromPrevMeters, 0.001)
    }

    @Test
    fun staleAndPoorAccuracySamplesAreRejected() {
        val prev = point(28.1912, 112.9428, timeMs = 20_000L)
        val stale = RawGpsSample(28.1915, 112.9430, accuracy = 10f, recordedAt = 19_000L)
        assertEquals(FilterReason.STALE_TIMESTAMP, TrackFilter.evaluate(stale, prev).reason)

        val noisy = RawGpsSample(28.1915, 112.9430, accuracy = 85f, recordedAt = 25_000L)
        assertEquals(FilterReason.POOR_ACCURACY, TrackFilter.evaluate(noisy, prev).reason)
    }

    @Test
    fun stationaryJitterUnderThreeMetersIsFiltered() {
        val prev = point(28.1912, 112.9428, timeMs = 20_000L)
        val jitter = RawGpsSample(28.19121, 112.94281, accuracy = 8f, recordedAt = 25_000L)
        val decision = TrackFilter.evaluate(jitter, prev)
        assertEquals(FilterReason.TOO_CLOSE, decision.reason)
        assertTrue(decision.distanceFromPrevMeters < TrackFilter.MIN_DISTANCE_METERS)
    }

    @Test
    fun suddenSpeedJumpOverWalkingLimitIsFiltered() {
        val prev = point(28.1912, 112.9428, timeMs = 20_000L)
        // 2 秒位移超过 200 米，瞬时速度远超 12 m/s 阈值
        val outlier = RawGpsSample(28.1932, 112.9428, accuracy = 10f, recordedAt = 22_000L)
        assertEquals(FilterReason.SPEED_JUMP, TrackFilter.evaluate(outlier, prev).reason)
    }

    @Test
    fun normalWalkingStepCalculatesAccurateDistance() {
        val prev = point(28.1912, 112.9428, timeMs = 20_000L)
        // 约 5 秒步行约 11 米
        val step = RawGpsSample(28.1913, 112.9428, accuracy = 8f, recordedAt = 25_000L)
        val decision = TrackFilter.evaluate(step, prev)
        assertEquals(FilterReason.ACCEPTED, decision.reason)
        assertTrue(decision.distanceFromPrevMeters in 9.0..13.0)
    }

    @Test
    fun coordinateTransformAppliesExpectedChinaOffset() {
        val lat = 28.1928
        val lon = 112.9438
        assertFalse(CoordinateTransform.outOfChina(lat, lon))
        val (gcjLat, gcjLon) = CoordinateTransform.wgs84ToGcj02(lat, lon)
        assertTrue(gcjLat != lat && gcjLon != lon)
        val (restoredLat, restoredLon) = CoordinateTransform.gcj02ToWgs84(gcjLat, gcjLon)
        assertEquals(lat, restoredLat, 1e-4)
        assertEquals(lon, restoredLon, 1e-4)
    }
}
