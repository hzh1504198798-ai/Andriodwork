package com.example.inspectionlab4.ui.inspection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.model.DemoScenario
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.data.model.InspectionTask
import com.example.inspectionlab4.data.model.IssueTracker
import com.example.inspectionlab4.data.model.LoadPhase
import com.example.inspectionlab4.data.model.TaskFilter
import com.example.inspectionlab4.data.prefs.InspectorNameStore
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
import com.example.inspectionlab4.ui.theme.DeviceTypeBadge
import com.example.inspectionlab4.ui.theme.GradientPageBox
import com.example.inspectionlab4.ui.theme.StatusPill
import com.example.inspectionlab4.ui.theme.WhiteCard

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

    GradientPageBox(headerTopColor = CampusColors.BlueHeaderTop) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = CampusColors.BluePrimary,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CampusIcon(
                                    kind = CampusIconKind.CHECK_CIRCLE,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = "设备巡检",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = CampusColors.TextPrimary,
                        )
                    }
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(50),
                        color = Color.White,
                        border = BorderStroke(1.dp, CampusColors.CardBorder),
                        modifier = Modifier.testTag("inspector_header"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.PERSON,
                                tint = CampusColors.BluePrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = inspectorName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = CampusColors.TextPrimary,
                            )
                            CampusIcon(
                                kind = CampusIconKind.ARROW_RIGHT,
                                tint = CampusColors.TextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QUICK_ROOMS.forEach { room ->
                        val selected = controller.room.equals(room, ignoreCase = true)
                        Surface(
                            onClick = { if (!loading) controller.selectRoom(room) },
                            enabled = !loading,
                            shape = RoundedCornerShape(50),
                            color = if (selected) CampusColors.BluePrimary else Color.White,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) CampusColors.BluePrimary else CampusColors.CardBorder,
                            ),
                            modifier = Modifier.testTag("room_$room"),
                        ) {
                            Text(
                                text = if (room == "A205") "$room(空)" else room,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) Color.White else CampusColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            item {
                WhiteCard(contentPadding = PaddingValues(14.dp)) {
                    OutlinedTextField(
                        value = controller.room,
                        onValueChange = controller::selectRoom,
                        placeholder = { Text("输入教室编号（如 A203、A204、B305）") },
                        leadingIcon = {
                            CampusIcon(
                                kind = CampusIconKind.SEARCH,
                                tint = CampusColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        enabled = !loading,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CampusColors.BluePrimary,
                            unfocusedBorderColor = CampusColors.CardBorder,
                            focusedContainerColor = CampusColors.PageBg,
                            unfocusedContainerColor = CampusColors.PageBg,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("room"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { scenarioExpanded = !scenarioExpanded },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            val arrow = if (scenarioExpanded) "▾" else "▸"
                            Text(
                                text = "教学测试场景（当前：${controller.scenario.label}） $arrow",
                                style = MaterialTheme.typography.bodySmall,
                                color = CampusColors.TextSecondary,
                            )
                        }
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
                                        shape = RoundedCornerShape(50),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CampusColors.BlueSoft,
                                            selectedLabelColor = CampusColors.BluePrimary,
                                        ),
                                        modifier = Modifier.testTag("scenario_${scenario.value}"),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            enabled = !loading && controller.room.isNotBlank(),
                            onClick = { controller.load() },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CampusColors.BluePrimary,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("load"),
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.SEARCH,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("查询设备", fontWeight = FontWeight.SemiBold)
                        }
                        if (loading) {
                            OutlinedButton(
                                onClick = controller::cancel,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, CampusColors.CardBorder),
                                modifier = Modifier.height(48.dp).testTag("cancel"),
                            ) {
                                Text("取消", color = CampusColors.TextPrimary)
                            }
                        }
                    }
                }
            }

            if (state.phase != LoadPhase.SUCCESS && !loading) {
                item {
                    WhiteCard(
                        onClick = {
                            onOpen(InspectionTask("demo-projector", "投影仪（本地示例）", "A203", "待巡检"))
                        },
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape,
                                color = CampusColors.WarmOrangeSoft,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CampusIcon(
                                        kind = CampusIconKind.INFO,
                                        tint = CampusColors.WarmOrange,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "打开本地示例设备",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CampusColors.TextPrimary,
                                )
                                Text(
                                    text = "无需联网，直接体验设备巡检表单与拍照提交流程",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CampusColors.TextSecondary,
                                )
                            }
                            CampusIcon(
                                kind = CampusIconKind.ARROW_RIGHT,
                                tint = CampusColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            when (state.phase) {
                LoadPhase.INITIAL -> item {
                    WhiteCard(
                        contentPadding = PaddingValues(vertical = 28.dp, horizontal = 20.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(56.dp),
                                shape = CircleShape,
                                color = CampusColors.BlueSoft,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CampusIcon(
                                        kind = CampusIconKind.CHECK_CIRCLE,
                                        tint = CampusColors.BluePrimary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Text(
                                text = "暂无设备信息",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = CampusColors.TextPrimary,
                            )
                            Text(
                                text = state.message.ifEmpty { "请先选择上方教室快捷标签并点击「查询设备」" },
                                style = MaterialTheme.typography.bodySmall,
                                color = CampusColors.TextSecondary,
                            )
                        }
                    }
                }

                LoadPhase.LOADING -> item {
                    WhiteCard {
                        LinearProgressIndicator(
                            color = CampusColors.BluePrimary,
                            trackColor = CampusColors.BlueSoft,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).testTag("loading"),
                        )
                        Text(
                            text = "正在查询 ${controller.room} 的设备列表…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CampusColors.TextSecondary,
                        )
                    }
                }

                LoadPhase.EMPTY -> item {
                    WhiteCard(
                        contentPadding = PaddingValues(vertical = 24.dp, horizontal = 20.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "该教室暂无巡检任务",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CampusColors.TextPrimary,
                                modifier = Modifier.testTag("empty"),
                            )
                            Text(
                                text = "可切换其他教室（如 A203、B305）重新查询",
                                style = MaterialTheme.typography.bodySmall,
                                color = CampusColors.TextSecondary,
                            )
                        }
                    }
                }

                LoadPhase.ERROR -> item {
                    WhiteCard(
                        containerColor = CampusColors.CoralSoft,
                        borderColor = CampusColors.CoralError.copy(alpha = 0.25f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.WARNING,
                                tint = CampusColors.CoralError,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "查询失败：${state.message}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CampusColors.CoralError,
                                modifier = Modifier.testTag("error"),
                            )
                        }
                        OutlinedButton(
                            onClick = { controller.load(retry = true) },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, CampusColors.CoralError),
                            modifier = Modifier.testTag("retry"),
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.REFRESH,
                                tint = CampusColors.CoralError,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("重试", color = CampusColors.CoralError)
                        }
                    }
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
                    val progress = if (total == 0) 0f else checkedCount.toFloat() / total.toFloat()
                    val visibleTasks = when (filter) {
                        TaskFilter.ALL -> effectiveTasks
                        TaskFilter.PENDING -> effectiveTasks.filter { it.isPending }
                        TaskFilter.ABNORMAL -> effectiveTasks.filter { it.isAbnormal }
                    }

                    item {
                        WhiteCard(modifier = Modifier.testTag("summary")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${controller.room} 巡检进度",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CampusColors.TextPrimary,
                                )
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = CampusColors.BluePrimary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = CampusColors.BluePrimary,
                                trackColor = CampusColors.BlueSoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                            Text(
                                text = "${controller.room} · 共 $total 台 · 已检 $checkedCount 台 · 待巡检 $pendingCount 台 · 异常待复查 $abnormalCount 台",
                                style = MaterialTheme.typography.bodySmall,
                                color = CampusColors.TextSecondary,
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TaskFilter.entries.forEach { option ->
                                    val selected = filter == option
                                    Surface(
                                        onClick = { filter = option },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) CampusColors.BluePrimary else Color.White,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) CampusColors.BluePrimary else CampusColors.CardBorder,
                                        ),
                                        modifier = Modifier.testTag("filter_${option.name.lowercase()}"),
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Color.White else CampusColors.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "当前显示 ${visibleTasks.size} 项",
                                style = MaterialTheme.typography.labelMedium,
                                color = CampusColors.TextSecondary,
                                modifier = Modifier.testTag("visibleCount"),
                            )
                        }
                    }

                    if (visibleTasks.isEmpty()) {
                        item {
                            WhiteCard {
                                Text(
                                    text = "当前筛选条件下暂无设备",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CampusColors.TextSecondary,
                                )
                            }
                        }
                    } else {
                        items(visibleTasks, key = { it.task.id }) { item ->
                            val (pillBg, pillFg, dotColor) = when {
                                item.isAbnormal -> Triple(
                                    CampusColors.CoralSoft,
                                    CampusColors.CoralError,
                                    CampusColors.CoralError,
                                )
                                !item.isPending -> Triple(
                                    CampusColors.MintSoft,
                                    CampusColors.MintDark,
                                    CampusColors.MintPrimary,
                                )
                                else -> Triple(
                                    CampusColors.BlueSoft,
                                    CampusColors.BluePrimary,
                                    CampusColors.BluePrimary,
                                )
                            }
                            WhiteCard(
                                onClick = { onOpen(item.task) },
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.testTag("task_${item.task.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    DeviceTypeBadge(deviceType = item.task.deviceName, size = 44.dp)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = item.task.deviceName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CampusColors.TextPrimary,
                                        )
                                        Text(
                                            text = "${item.task.id} · ${item.task.location}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CampusColors.TextSecondary,
                                        )
                                    }
                                    StatusPill(
                                        text = item.statusLabel,
                                        containerColor = pillBg,
                                        contentColor = pillFg,
                                        dotColor = dotColor,
                                    )
                                    CampusIcon(
                                        kind = CampusIconKind.ARROW_RIGHT,
                                        tint = CampusColors.TextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
