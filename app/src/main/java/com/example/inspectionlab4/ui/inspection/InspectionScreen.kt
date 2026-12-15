package com.example.inspectionlab4.ui.inspection

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.model.DemoScenario
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.data.model.InspectionTask
import com.example.inspectionlab4.data.model.IssueTracker
import com.example.inspectionlab4.data.model.LoadPhase
import com.example.inspectionlab4.data.model.TaskFilter
import com.example.inspectionlab4.data.prefs.InspectorNameStore

private val QUICK_ROOMS = listOf("A203", "A204", "B305", "C102", "A205")

private data class EffectiveTask(
    val task: InspectionTask,
    val statusLabel: String,
    val isPending: Boolean,
    val isAbnormal: Boolean,
)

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
    val allRecords by remember(recordDao) { recordDao.observeAll() }
        .collectAsState(initial = emptyList())
    val latestByTask = remember(allRecords) { IssueTracker.latestResultByTaskId(allRecords) }
    var filter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
    var scenarioExpanded by rememberSaveable { mutableStateOf(false) }

    val state = controller.state
    val loading = state.phase == LoadPhase.LOADING

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("设备巡检", style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = onOpenSettings, modifier = Modifier.testTag("inspector_header")) {
                    Text("巡检员：$inspectorName ›")
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QUICK_ROOMS.forEach { room ->
                    FilterChip(
                        selected = controller.room.equals(room, ignoreCase = true),
                        enabled = !loading,
                        onClick = { controller.selectRoom(room) },
                        label = { Text(if (room == "A205") "$room(空)" else room) },
                        modifier = Modifier.testTag("room_$room"),
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = controller.room,
                onValueChange = controller::selectRoom,
                label = { Text("教室（例如 A203、A204、B305）") },
                enabled = !loading,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("room"),
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { scenarioExpanded = !scenarioExpanded },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    val arrow = if (scenarioExpanded) "▾" else "▸"
                    Text("教学测试场景（当前：${controller.scenario.label}） $arrow")
                }
                if (scenarioExpanded) {
                    DemoScenario.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { scenario ->
                                FilterChip(
                                    selected = controller.scenario == scenario,
                                    enabled = !loading,
                                    onClick = { controller.selectScenario(scenario) },
                                    label = { Text(scenario.label) },
                                    modifier = Modifier.testTag("scenario_${scenario.value}"),
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = !loading && controller.room.isNotBlank(),
                    onClick = { controller.load() },
                    modifier = Modifier.weight(1f).testTag("load"),
                ) { Text("查询设备") }
                if (loading) {
                    OutlinedButton(onClick = controller::cancel, modifier = Modifier.testTag("cancel")) {
                        Text("取消")
                    }
                }
            }
        }
        if (state.phase != LoadPhase.SUCCESS && !loading) {
            item {
                TextButton(onClick = {
                    onOpen(InspectionTask("demo-projector", "投影仪（本地示例）", "A203", "待巡检"))
                }) { Text("打开本地示例设备") }
            }
        }
        when (state.phase) {
            LoadPhase.INITIAL -> item { Text(state.message.ifEmpty { "输入或选择教室后查询巡检任务。" }) }
            LoadPhase.LOADING -> item {
                LinearProgressIndicator(Modifier.fillMaxWidth().testTag("loading"))
                Text("正在查询 ${controller.room} 的设备列表…")
            }
            LoadPhase.EMPTY -> item { Text("该教室暂无巡检任务", modifier = Modifier.testTag("empty")) }
            LoadPhase.ERROR -> item {
                Text("查询失败：${state.message}", color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("error"))
                TextButton(onClick = { controller.load(retry = true) }, modifier = Modifier.testTag("retry")) { Text("重试") }
            }
            LoadPhase.SUCCESS -> {
                val effectiveTasks = state.tasks.map { task ->
                    when (latestByTask[task.id]) {
                        InspectionResultType.ABNORMAL,
                        InspectionResultType.RECHECK_STILL_ABNORMAL -> EffectiveTask(
                            task = task,
                            statusLabel = "异常待复查",
                            isPending = false,
                            isAbnormal = true,
                        )
                        InspectionResultType.NORMAL -> EffectiveTask(
                            task = task,
                            statusLabel = "已完成（正常）",
                            isPending = false,
                            isAbnormal = false,
                        )
                        InspectionResultType.RECHECK_RESOLVED -> EffectiveTask(
                            task = task,
                            statusLabel = "已完成（已恢复）",
                            isPending = false,
                            isAbnormal = false,
                        )
                        null -> {
                            val pending = task.status != "已完成"
                            EffectiveTask(
                                task = task,
                                statusLabel = task.status,
                                isPending = pending,
                                isAbnormal = false,
                            )
                        }
                    }
                }
                val total = effectiveTasks.size
                val abnormalCount = effectiveTasks.count { it.isAbnormal }
                val pendingCount = effectiveTasks.count { it.isPending }
                val checkedCount = total - pendingCount
                val visibleTasks = when (filter) {
                    TaskFilter.ALL -> effectiveTasks
                    TaskFilter.PENDING -> effectiveTasks.filter { it.isPending }
                    TaskFilter.ABNORMAL -> effectiveTasks.filter { it.isAbnormal }
                }

                item {
                    Card(Modifier.fillMaxWidth().testTag("summary")) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${controller.room} · 共 $total 台 · 已检 $checkedCount 台 · 待巡检 $pendingCount 台 · 异常待复查 $abnormalCount 台",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            val progress = if (total == 0) 0f else checkedCount.toFloat() / total.toFloat()
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TaskFilter.entries.forEach { option ->
                                FilterChip(
                                    selected = filter == option,
                                    onClick = { filter = option },
                                    label = { Text(option.label) },
                                    modifier = Modifier.testTag("filter_${option.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            "当前显示 ${visibleTasks.size} 项",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("visibleCount"),
                        )
                    }
                }
                if (visibleTasks.isEmpty()) {
                    item { Text("当前筛选条件下暂无设备") }
                } else {
                    items(visibleTasks, key = { it.task.id }) { item ->
                        val badgeColor = when {
                            item.isAbnormal -> MaterialTheme.colorScheme.error
                            !item.isPending -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Card(
                            onClick = { onOpen(item.task) },
                            modifier = Modifier.fillMaxWidth().testTag("task_${item.task.id}"),
                        ) {
                            ListItem(
                                headlineContent = { Text(item.task.deviceName) },
                                supportingContent = { Text("${item.task.id} · ${item.task.location}") },
                                trailingContent = {
                                    Text(
                                        "${item.statusLabel} ›",
                                        color = badgeColor,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
