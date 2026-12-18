package com.example.inspectionlab4.ui.trip

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.inspectionlab4.data.db.InspectionTrip
import com.example.inspectionlab4.data.db.InspectionTripDao
import com.example.inspectionlab4.data.db.InspectionTripPoint
import com.example.inspectionlab4.data.prefs.InspectorNameStore
import com.example.inspectionlab4.location.FilterReason
import com.example.inspectionlab4.location.RawGpsSample
import com.example.inspectionlab4.location.TrackFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 轨迹录制状态管理器（武建志模块）。
 */
class InspectionTripRecorder {
    var offlineSelected by mutableStateOf(false)
    var recording by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var startedAt by mutableLongStateOf(0L)
        private set
    var totalDistanceMeters by mutableDoubleStateOf(0.0)
        private set
    var rawPointCount by mutableIntStateOf(0)
        private set
    var filteredCount by mutableIntStateOf(0)
        private set
    var lastFilterNotice by mutableStateOf("尚未开始记录")
        private set
    var latest by mutableStateOf<RawGpsSample?>(null)
        private set
    var canResetStart by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    private val samples = mutableStateListOf<InspectionTripPoint>()
    val points: List<InspectionTripPoint> get() = samples.toList()

    fun start() {
        if (recording || saving) return
        samples.clear()
        startedAt = System.currentTimeMillis()
        totalDistanceMeters = 0.0
        rawPointCount = 0
        filteredCount = 0
        message = null
        lastFilterNotice = "正在等待 GPS 位置更新…"
        recording = true
        latest = null
        canResetStart = false
    }

    fun resetStart() {
        val current = latest ?: return
        if (!recording || !canResetStart || samples.size != 1) return
        samples.clear()
        startedAt = current.recordedAt
        rawPointCount = 0
        filteredCount = 0
        accept(current)
    }

    fun accept(sample: RawGpsSample) {
        if (!recording || sample.recordedAt < startedAt) return
        if (sample.recordedAt >= (latest?.recordedAt ?: 0L)) latest = sample
        message = null
        rawPointCount += 1
        val previous = samples.lastOrNull()
        val decision = TrackFilter.evaluate(sample, previous)
        canResetStart = samples.size == 1 && decision.reason == FilterReason.SPEED_JUMP && sample == latest
        if (decision.reason != FilterReason.ACCEPTED) {
            filteredCount += 1
            lastFilterNotice = when (decision.reason) {
                FilterReason.TOO_CLOSE -> "移动不足 3 米，等待下一点"
                FilterReason.SPEED_JUMP -> "位置跳变，已过滤"
                else -> decision.reason.label
            }
            return
        }
        totalDistanceMeters += decision.distanceFromPrevMeters
        samples.add(
            InspectionTripPoint(
                sequence = samples.size,
                latitude = sample.latitude,
                longitude = sample.longitude,
                accuracy = sample.accuracy,
                recordedAt = sample.recordedAt,
            ),
        )
        lastFilterNotice = "已收录第 ${samples.size} 个有效轨迹点"
    }

    fun stopWithoutSaving() {
        recording = false
        lastFilterNotice = "已暂停记录"
    }

    suspend fun stopAndSave(
        context: Context,
        dao: InspectionTripDao,
        onSaved: (Long) -> Unit,
    ) {
        if (saving) return
        val snapshot = samples.toList()
        recording = false
        if (snapshot.isEmpty()) {
            message = "尚无有效轨迹点，请先在模拟器发送位置后再保存"
            return
        }
        saving = true
        message = null
        try {
            val inspector = InspectorNameStore.observe(context.applicationContext).first()
            val endedAt = System.currentTimeMillis()
            val trip = InspectionTrip(
                inspectorName = inspector,
                startedAt = if (startedAt > 0L) startedAt else snapshot.first().recordedAt,
                endedAt = endedAt.coerceAtLeast(snapshot.last().recordedAt),
                totalDistanceMeters = totalDistanceMeters,
                rawPointCount = rawPointCount,
                validPointCount = snapshot.size,
                filteredCount = filteredCount,
            )
            val id = dao.saveTrip(trip, snapshot)
            samples.clear()
            rawPointCount = 0
            filteredCount = 0
            totalDistanceMeters = 0.0
            lastFilterNotice = "轨迹已保存（编号 #$id）"
            onSaved(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            message = "保存轨迹失败：${e.message ?: e.javaClass.simpleName}"
        } finally {
            saving = false
        }
    }
}
