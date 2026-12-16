package com.example.inspectionlab4.ui.inspection

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.inspectionlab4.data.model.DemoScenario
import com.example.inspectionlab4.data.model.InspectionUiState
import com.example.inspectionlab4.data.model.LoadPhase
import com.example.inspectionlab4.data.network.loadInspectionTasks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

class InspectionController(private val scope: CoroutineScope) {
    var state by mutableStateOf(InspectionUiState())
        private set
    var room by mutableStateOf("A203")
        private set
    var scenario by mutableStateOf(DemoScenario.NORMAL)
        private set
    private var job: Job? = null
    private var requestKey = ""

    fun selectRoom(value: String) {
        if (state.phase == LoadPhase.LOADING) return
        room = value
        state = InspectionUiState()
    }

    fun selectScenario(value: DemoScenario) {
        if (state.phase == LoadPhase.LOADING) return
        scenario = value
        state = InspectionUiState()
    }

    fun load(retry: Boolean = false) {
        if (state.phase == LoadPhase.LOADING) return
        if (!retry) requestKey = UUID.randomUUID().toString()
        state = InspectionUiState(LoadPhase.LOADING)
        job = scope.launch {
            try {
                val tasks = loadInspectionTasks(room, scenario, requestKey)
                state = InspectionUiState(
                    if (tasks.isEmpty()) LoadPhase.EMPTY else LoadPhase.SUCCESS,
                    tasks,
                )
                Log.i("InspectionLab", "APPLY_RESULT $room ${tasks.size}")
            } catch (e: CancellationException) {
                Log.i("InspectionLab", "REQUEST_CANCELLED $room")
                throw e
            } catch (e: Exception) {
                state = InspectionUiState(
                    LoadPhase.ERROR,
                    message = formatError(e),
                )
            }
        }
    }

    fun cancel() {
        job?.cancel()
        state = InspectionUiState(message = "请求已取消，可以重新加载")
    }

    private fun formatError(error: Exception): String = when {
        error is ConnectException ->
            "无法连接本地后端 (10.0.2.2:8765)，请先在电脑终端运行 python backend/server.py 后点击重试"
        error is SocketTimeoutException ->
            "连接后端超时，请检查本地服务是否正常运行后重试"
        error is UnknownHostException ->
            "无法解析服务器地址，请检查模拟器网络配置"
        error.message?.contains("HTTP 400") == true ->
            "当前后端未配置教室「$room」（原版后端支持 A203/A204，合并李啸新版 server.py 后支持 B305/C102/A205）"
        else -> error.message ?: error.javaClass.simpleName
    }
}
