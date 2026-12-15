package com.example.inspectionlab4.ui.inspection

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.model.InspectionTask
import com.example.inspectionlab4.data.model.LoadPhase
import com.example.inspectionlab4.data.prefs.InspectorNameStore

@Composable
fun InspectionScreen(
    controller: InspectionController,
    recordDao: InspectionRecordDao,
    onOpen: (InspectionTask) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val inspectorName by remember(context) { InspectorNameStore.observe(context) }
        .collectAsState(initial = "读取中…")
    val recordedTaskIds by remember(recordDao) { recordDao.observeRecordedTaskIds() }
        .collectAsState(initial = emptyList())
    val recordedTasks = remember(recordedTaskIds) { recordedTaskIds.toSet() }
    val state = controller.state
    val loading = state.phase == LoadPhase.LOADING

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("设备巡检", style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = onOpenSettings) {
                    Text("巡检员：$inspectorName")
                }
            }
        }
        item {
            OutlinedTextField(
                value = controller.room,
                onValueChange = controller::selectRoom,
                label = { Text("教室（例如 A203、A204）") },
                enabled = !loading,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("room"),
            )
        }
        item {
            Button(
                enabled = !loading && controller.room.isNotBlank(),
                onClick = { controller.load() },
                modifier = Modifier.fillMaxWidth().testTag("load"),
            ) { Text("查询设备") }
        }
        if (state.phase != LoadPhase.SUCCESS && !loading) {
            item {
                TextButton(onClick = {
                    onOpen(InspectionTask("demo-projector", "投影仪（本地示例）", "A203", "待巡检"))
                }) { Text("打开本地示例设备") }
            }
        }
        when (state.phase) {
            LoadPhase.INITIAL -> item { Text(state.message.ifEmpty { "输入教室后查询巡检任务。" }) }
            LoadPhase.LOADING -> item {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton(onClick = controller::cancel) { Text("取消查询") }
            }
            LoadPhase.EMPTY -> item { Text("该教室暂无巡检任务") }
            LoadPhase.ERROR -> item {
                Text("查询失败：${state.message}", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { controller.load(retry = true) }) { Text("重试") }
            }
            LoadPhase.SUCCESS -> {
                item { Text("设备列表", style = MaterialTheme.typography.titleLarge) }
                items(state.tasks, key = { it.id }) { task ->
                    val status = if (task.id in recordedTasks) "已完成" else task.status
                    Card(onClick = { onOpen(task) }, modifier = Modifier.fillMaxWidth().testTag("task_${task.id}")) {
                        ListItem(
                            headlineContent = { Text(task.deviceName) },
                            supportingContent = { Text("${task.location} · $status") },
                            trailingContent = { Text("›") },
                        )
                    }
                }
            }
        }
    }
}
