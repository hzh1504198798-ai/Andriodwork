package com.example.inspectionlab4.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.db.photos
import com.example.inspectionlab4.data.model.HistoryTab
import com.example.inspectionlab4.data.model.InspectionResultType
import com.example.inspectionlab4.data.model.IssueTracker
import com.example.inspectionlab4.data.model.PendingIssueSummary
import com.example.inspectionlab4.data.model.RecheckTarget
import com.example.inspectionlab4.data.model.toResultType
import com.example.inspectionlab4.ui.inspection.PageHeading
import com.example.inspectionlab4.ui.inspection.PhotoStrip
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Long.formatTime(pattern: String): String =
    SimpleDateFormat(pattern, Locale.SIMPLIFIED_CHINESE).format(Date(this))

@Composable
private fun resultColor(type: InspectionResultType): Color = when (type) {
    InspectionResultType.ABNORMAL,
    InspectionResultType.RECHECK_STILL_ABNORMAL -> MaterialTheme.colorScheme.error
    InspectionResultType.NORMAL,
    InspectionResultType.RECHECK_RESOLVED -> MaterialTheme.colorScheme.primary
}

@Composable
fun InspectionHistoryScreen(
    dao: InspectionRecordDao,
    onOpen: (Long) -> Unit,
    onOpenTripTab: () -> Unit = {},
    onStartRecheck: (RecheckTarget) -> Unit = {},
) {
    val records by remember(dao) { dao.observeAll() }.collectAsState(initial = null)
    var selectedTab by rememberSaveable { mutableStateOf(HistoryTab.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("历史记录与异常复查", style = MaterialTheme.typography.headlineMedium) }
        val current = records
        if (current == null) {
            item { Text("正在读取历史记录") }
            return@LazyColumn
        }

        val pendingIssues = IssueTracker.computePendingIssues(current)
        val trimmedQuery = searchQuery.trim()
        val filteredRecords = if (trimmedQuery.isEmpty()) current else current.filter { record ->
            record.deviceName.contains(trimmedQuery, ignoreCase = true) ||
                record.location.contains(trimmedQuery, ignoreCase = true) ||
                record.inspectorName.contains(trimmedQuery, ignoreCase = true)
        }
        val filteredIssues = if (trimmedQuery.isEmpty()) pendingIssues else pendingIssues.filter { issue ->
            issue.rootRecord.deviceName.contains(trimmedQuery, ignoreCase = true) ||
                issue.rootRecord.location.contains(trimmedQuery, ignoreCase = true) ||
                issue.latestRecord.inspectorName.contains(trimmedQuery, ignoreCase = true)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == HistoryTab.ALL,
                    onClick = { selectedTab = HistoryTab.ALL },
                    label = { Text("全部记录 (${current.size})") },
                    modifier = Modifier.testTag("history_tab_all"),
                )
                FilterChip(
                    selected = selectedTab == HistoryTab.PENDING_RECHECK,
                    onClick = { selectedTab = HistoryTab.PENDING_RECHECK },
                    label = { Text("待复查 (${pendingIssues.size})") },
                    colors = if (pendingIssues.isNotEmpty()) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    },
                    modifier = Modifier.testTag("history_tab_recheck"),
                )
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("按设备、教室或巡检员搜索") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("history_search"),
            )
        }

        when (selectedTab) {
            HistoryTab.PENDING_RECHECK -> {
                if (filteredIssues.isEmpty()) {
                    item {
                        Text(
                            if (pendingIssues.isEmpty()) "当前无待复查异常，全部设备状态良好"
                            else "未找到匹配的待复查记录",
                            modifier = Modifier.testTag("empty_recheck"),
                        )
                    }
                } else {
                    items(filteredIssues, key = { it.rootRecord.id }) { issue ->
                        PendingIssueCard(
                            issue = issue,
                            onOpenDetail = { onOpen(issue.latestRecord.id) },
                            onStartRecheck = {
                                onStartRecheck(
                                    RecheckTarget(
                                        rootIssueId = issue.rootRecord.id,
                                        parentRecordId = issue.latestRecord.id,
                                        taskId = issue.rootRecord.taskId,
                                        deviceName = issue.rootRecord.deviceName,
                                        location = issue.rootRecord.location,
                                        recheckCount = issue.recheckCount,
                                    ),
                                )
                            },
                        )
                    }
                }
            }
            HistoryTab.ALL -> {
                if (filteredRecords.isEmpty()) {
                    item { Text(if (current.isEmpty()) "暂无巡检记录" else "未找到匹配的巡检记录") }
                } else {
                    filteredRecords.groupBy { it.recordedAt.formatTime("yyyy年M月d日") }.forEach { (day, entries) ->
                        item(key = day) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(day, style = MaterialTheme.typography.titleMedium)
                                AssistChip(onClick = onOpenTripTab, label = { Text("当天行程") })
                            }
                        }
                        items(entries, key = { it.id }) { record ->
                            val type = record.resultType.toResultType()
                            Card(
                                onClick = { onOpen(record.id) },
                                modifier = Modifier.fillMaxWidth().testTag("history_${record.id}"),
                            ) {
                                ListItem(
                                    headlineContent = { Text(record.deviceName) },
                                    supportingContent = {
                                        Text("${record.location} · ${record.inspectorName.ifBlank { "未填写" }} · ${record.photos().size} 张照片")
                                    },
                                    overlineContent = {
                                        Text(
                                            type.label,
                                            color = resultColor(type),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    trailingContent = { Text("${record.recordedAt.formatTime("HH:mm")}  ›") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingIssueCard(
    issue: PendingIssueSummary,
    onOpenDetail: () -> Unit,
    onStartRecheck: () -> Unit,
) {
    val root = issue.rootRecord
    val latest = issue.latestRecord
    val badge = if (issue.recheckCount == 0) "首次异常" else "已复查 ${issue.recheckCount} 次 · 仍异常"
    Card(
        onClick = onOpenDetail,
        modifier = Modifier.fillMaxWidth().testTag("pending_issue_${root.id}"),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(root.deviceName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(badge, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
            }
            Text(
                "${root.location} · 首报：${root.inspectorName}（${root.recordedAt.formatTime("M月d日 HH:mm")}）",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "异常说明：${latest.note.ifBlank { root.note.ifBlank { "无文字备注" } }}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("原图 ${root.photos().size} 张", style = MaterialTheme.typography.bodySmall)
                FilledTonalButton(
                    onClick = onStartRecheck,
                    modifier = Modifier.testTag("recheck_${root.id}"),
                ) { Text("去复查") }
            }
        }
    }
}

@Composable
fun InspectionDetailScreen(
    dao: InspectionRecordDao,
    id: Long,
    onBack: () -> Unit,
    onStartRecheck: (RecheckTarget) -> Unit = {},
) {
    val record by remember(dao, id) { dao.observeById(id) }.collectAsState(initial = null)
    val item = record
    val rootId = remember(item) {
        item?.rootIssueId ?: if (item?.resultType == InspectionResultType.ABNORMAL.name) item.id else null
    }
    val issueChain by remember(dao, rootId) {
        if (rootId != null) dao.observeByRootIssue(rootId) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val taskHistory by remember(dao, item?.taskId) {
        if (item != null && rootId == null) dao.observeByTaskId(item.taskId) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PageHeading("巡检详情", onBack)
        if (item == null) {
            Text("暂无此巡检记录")
            return@Column
        }
        val type = item.resultType.toResultType()
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(item.deviceName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            AssistChip(
                onClick = {},
                enabled = false,
                label = { Text(type.label, color = resultColor(type)) },
            )
        }
        Text("时间  ${item.recordedAt.formatTime("yyyy年M月d日 HH:mm")}")
        Text("地址  ${item.location}")
        if (item.inspectorName.isNotBlank()) Text("巡检员  ${item.inspectorName}")
        if (item.latitude != null && item.longitude != null) {
            Text(
                "定位  ${"%.5f".format(item.latitude)}, ${"%.5f".format(item.longitude)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (item.checklistSummary.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("设备检查清单", style = MaterialTheme.typography.titleSmall)
                    Text(item.checklistSummary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        HorizontalDivider()
        Text("现场照片", style = MaterialTheme.typography.titleMedium)
        if (item.photos().isEmpty()) Text("暂无照片")
        PhotoStrip(item.photos())
        Text("备注", style = MaterialTheme.typography.titleMedium)
        Text(item.note.ifBlank { "无备注" })

        if (rootId != null && issueChain.isNotEmpty()) {
            val isPending = IssueTracker.isIssuePending(issueChain)
            if (isPending) {
                val latest = issueChain.last()
                val recheckCount = (issueChain.size - 1).coerceAtLeast(0)
                Button(
                    onClick = {
                        onStartRecheck(
                            RecheckTarget(
                                rootIssueId = rootId,
                                parentRecordId = latest.id,
                                taskId = item.taskId,
                                deviceName = item.deviceName,
                                location = item.location,
                                recheckCount = recheckCount,
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("detail_recheck"),
                ) { Text("立即复查此异常") }
            }

            if (item.rootIssueId != null) {
                ComparisonCard(
                    title = "前后对照：原始异常 vs 本次复查",
                    previous = issueChain.first(),
                    current = item,
                )
            }

            if (issueChain.size > 1) {
                IssueTimelineCard(chain = issueChain, currentId = item.id)
            }
        } else {
            val previousNormal = remember(taskHistory, item.id) {
                taskHistory.firstOrNull { it.id != item.id && (it.recordedAt < item.recordedAt || (it.recordedAt == item.recordedAt && it.id < item.id)) }
            }
            if (previousNormal != null) {
                ComparisonCard(
                    title = "同设备上一条记录对比",
                    previous = previousNormal,
                    current = item,
                )
            }
        }
    }
}

@Composable
private fun ComparisonCard(
    title: String,
    previous: InspectionRecord,
    current: InspectionRecord,
) {
    Card(Modifier.fillMaxWidth().testTag("comparison_card")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            HorizontalDivider()
            ComparisonRecordSection("前期记录", previous)
            HorizontalDivider()
            ComparisonRecordSection("当前记录", current)
        }
    }
}

@Composable
private fun ComparisonRecordSection(label: String, record: InspectionRecord) {
    val type = record.resultType.toResultType()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$label · ${type.label} · ${record.inspectorName} · ${record.recordedAt.formatTime("M月d日 HH:mm")}",
            style = MaterialTheme.typography.titleSmall,
            color = resultColor(type),
        )
        if (record.checklistSummary.isNotBlank()) {
            Text(record.checklistSummary, style = MaterialTheme.typography.bodySmall)
        }
        Text("备注：${record.note.ifBlank { "无备注" }}", style = MaterialTheme.typography.bodyMedium)
        if (record.photos().isEmpty()) {
            Text("照片：无", style = MaterialTheme.typography.bodySmall)
        } else {
            PhotoStrip(record.photos())
        }
    }
}

@Composable
private fun IssueTimelineCard(chain: List<InspectionRecord>, currentId: Long) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("异常复查时间轴（共 ${chain.size} 次记录）", style = MaterialTheme.typography.titleSmall)
            chain.forEachIndexed { index, step ->
                val tag = if (index == 0) "首报异常" else "第 $index 次复查"
                val here = if (step.id == currentId) " [当前]" else ""
                val status = step.resultType.toResultType().label
                Text(
                    "$tag$here · $status · ${step.inspectorName} · ${step.recordedAt.formatTime("M月d日 HH:mm")}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
