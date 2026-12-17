package com.example.inspectionlab4.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
import com.example.inspectionlab4.ui.theme.DeviceTypeBadge
import com.example.inspectionlab4.ui.theme.GradientPageBox
import com.example.inspectionlab4.ui.theme.StatusPill
import com.example.inspectionlab4.ui.theme.WhiteCard
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun Long.formatTime(pattern: String): String =
    SimpleDateFormat(pattern, Locale.SIMPLIFIED_CHINESE).format(Date(this))

private fun InspectionResultType.isAbnormalType(): Boolean =
    this == InspectionResultType.ABNORMAL || this == InspectionResultType.RECHECK_STILL_ABNORMAL

private fun resultStyle(type: InspectionResultType): Triple<Color, Color, Color> =
    if (type.isAbnormalType()) {
        Triple(CampusColors.CoralSoft, CampusColors.CoralError, CampusColors.CoralError)
    } else {
        Triple(CampusColors.MintSoft, CampusColors.MintDark, CampusColors.MintPrimary)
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
                    Text(
                        text = "历史记录",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = CampusColors.TextPrimary,
                    )
                    records?.let { list ->
                        StatusPill(
                            text = "异常复查闭环",
                            containerColor = Color.White,
                            contentColor = CampusColors.BluePrimary,
                        )
                    }
                }
            }

            val current = records
            if (current == null) {
                item {
                    WhiteCard {
                        Text(
                            text = "正在读取历史记录…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CampusColors.TextSecondary,
                        )
                    }
                }
                return@LazyColumn
            }

            val pendingIssues = IssueTracker.computePendingIssues(current)
            val normalOrResolvedCount = current.count { !it.resultType.toResultType().isAbnormalType() }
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
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    border = BorderStroke(1.dp, CampusColors.CardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val allSelected = selectedTab == HistoryTab.ALL
                        Surface(
                            onClick = { selectedTab = HistoryTab.ALL },
                            shape = RoundedCornerShape(50),
                            color = if (allSelected) CampusColors.BlueSoft else Color.Transparent,
                            modifier = Modifier.weight(1f).testTag("history_tab_all"),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "全部记录 (${current.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (allSelected) CampusColors.BluePrimary else CampusColors.TextSecondary,
                                )
                            }
                        }

                        val recheckSelected = selectedTab == HistoryTab.PENDING_RECHECK
                        Surface(
                            onClick = { selectedTab = HistoryTab.PENDING_RECHECK },
                            shape = RoundedCornerShape(50),
                            color = when {
                                recheckSelected && pendingIssues.isNotEmpty() -> CampusColors.CoralSoft
                                recheckSelected -> CampusColors.BlueSoft
                                else -> Color.Transparent
                            },
                            modifier = Modifier.weight(1f).testTag("history_tab_recheck"),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (pendingIssues.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(CampusColors.CoralError),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = "待复查 (${pendingIssues.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (recheckSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        recheckSelected && pendingIssues.isNotEmpty() -> CampusColors.CoralError
                                        recheckSelected -> CampusColors.BluePrimary
                                        pendingIssues.isNotEmpty() -> CampusColors.CoralError
                                        else -> CampusColors.TextSecondary
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiStatCard(
                        title = "正常 / 已恢复",
                        value = normalOrResolvedCount.toString(),
                        iconKind = CampusIconKind.CHECK_CIRCLE,
                        containerColor = CampusColors.MintSoft,
                        accentColor = CampusColors.MintDark,
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        title = "待复查异常",
                        value = pendingIssues.size.toString(),
                        iconKind = CampusIconKind.WARNING,
                        containerColor = CampusColors.CoralSoft,
                        accentColor = CampusColors.CoralError,
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        title = "累计巡检",
                        value = current.size.toString(),
                        iconKind = CampusIconKind.LIST,
                        containerColor = CampusColors.BlueSoft,
                        accentColor = CampusColors.BluePrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("按设备、教室或巡检员搜索…") },
                    leadingIcon = {
                        CampusIcon(
                            kind = CampusIconKind.SEARCH,
                            tint = CampusColors.TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CampusColors.BluePrimary,
                        unfocusedBorderColor = CampusColors.CardBorder,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("history_search"),
                )
            }

            when (selectedTab) {
                HistoryTab.PENDING_RECHECK -> {
                    if (filteredIssues.isEmpty()) {
                        item {
                            WhiteCard(contentPadding = PaddingValues(vertical = 24.dp, horizontal = 20.dp)) {
                                Text(
                                    text = if (pendingIssues.isEmpty()) "当前无待复查异常，全部设备状态良好"
                                    else "未找到匹配的待复查记录",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CampusColors.TextSecondary,
                                    modifier = Modifier.testTag("empty_recheck"),
                                )
                            }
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
                        item {
                            WhiteCard(contentPadding = PaddingValues(vertical = 24.dp, horizontal = 20.dp)) {
                                Text(
                                    text = if (current.isEmpty()) "暂无巡检记录" else "未找到匹配的巡检记录",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CampusColors.TextSecondary,
                                )
                            }
                        }
                    } else {
                        filteredRecords.groupBy { it.recordedAt.formatTime("yyyy年M月d日") }.forEach { (day, entries) ->
                            item(key = day) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = day,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CampusColors.TextPrimary,
                                    )
                                    Surface(
                                        onClick = onOpenTripTab,
                                        shape = RoundedCornerShape(50),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, CampusColors.CardBorder),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "当天行程",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = CampusColors.BluePrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            CampusIcon(
                                                kind = CampusIconKind.ARROW_RIGHT,
                                                tint = CampusColors.BluePrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            items(entries, key = { it.id }) { record ->
                                val type = record.resultType.toResultType()
                                val (pillBg, pillFg, dotColor) = resultStyle(type)
                                WhiteCard(
                                    onClick = { onOpen(record.id) },
                                    cornerRadius = 16.dp,
                                    contentPadding = PaddingValues(14.dp),
                                    modifier = Modifier.testTag("history_${record.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        DeviceTypeBadge(deviceType = record.deviceName, size = 44.dp)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            StatusPill(
                                                text = type.label,
                                                containerColor = pillBg,
                                                contentColor = pillFg,
                                                dotColor = dotColor,
                                            )
                                            Text(
                                                text = record.deviceName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CampusColors.TextPrimary,
                                            )
                                            Text(
                                                text = "${record.location} · ${record.inspectorName.ifBlank { "未填写" }} · ${record.photos().size} 张照片",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CampusColors.TextSecondary,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = record.recordedAt.formatTime("HH:mm"),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = CampusColors.TextSecondary,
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
    }
}

@Composable
private fun KpiStatCard(
    title: String,
    value: String,
    iconKind: CampusIconKind,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.14f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CampusIcon(
                kind = iconKind,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CampusColors.TextPrimary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = CampusColors.TextSecondary,
            )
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
    WhiteCard(
        onClick = onOpenDetail,
        cornerRadius = 18.dp,
        borderColor = CampusColors.CoralError.copy(alpha = 0.25f),
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("pending_issue_${root.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DeviceTypeBadge(deviceType = root.deviceName, size = 42.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = root.deviceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CampusColors.TextPrimary,
                )
                Text(
                    text = "${root.location} · 首报：${root.inspectorName}（${root.recordedAt.formatTime("M月d日 HH:mm")}）",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
            }
            StatusPill(
                text = badge,
                containerColor = CampusColors.CoralSoft,
                contentColor = CampusColors.CoralError,
                dotColor = CampusColors.CoralError,
            )
        }
        Text(
            text = "异常说明：${latest.note.ifBlank { root.note.ifBlank { "无文字备注" } }}",
            style = MaterialTheme.typography.bodyMedium,
            color = CampusColors.TextPrimary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "原图 ${root.photos().size} 张",
                style = MaterialTheme.typography.labelMedium,
                color = CampusColors.TextSecondary,
            )
            Button(
                onClick = onStartRecheck,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CampusColors.CoralError,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                modifier = Modifier.testTag("recheck_${root.id}"),
            ) {
                Text("去复查", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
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

    GradientPageBox(headerTopColor = CampusColors.BlueHeaderTop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageHeading("巡检详情", onBack)
            if (item == null) {
                WhiteCard {
                    Text("暂无此巡检记录", style = MaterialTheme.typography.bodyMedium, color = CampusColors.TextSecondary)
                }
                return@Column
            }

            val type = item.resultType.toResultType()
            val (pillBg, pillFg, dotColor) = resultStyle(type)

            WhiteCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeviceTypeBadge(deviceType = item.deviceName, size = 48.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = item.deviceName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = CampusColors.TextPrimary,
                        )
                        Text(
                            text = "${item.location} · 编号 ${item.taskId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CampusColors.TextSecondary,
                        )
                    }
                    StatusPill(
                        text = type.label,
                        containerColor = pillBg,
                        contentColor = pillFg,
                        dotColor = dotColor,
                    )
                }

                HorizontalDivider(color = CampusColors.CardBorder)

                DetailMetaRow("巡检时间", item.recordedAt.formatTime("yyyy年M月d日 HH:mm"))
                DetailMetaRow("设备位置", item.location)
                if (item.inspectorName.isNotBlank()) {
                    DetailMetaRow("巡检人员", item.inspectorName)
                }
                if (item.latitude != null && item.longitude != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CampusColors.MintSoft,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CampusIcon(
                                kind = CampusIconKind.LOCATION,
                                tint = CampusColors.MintDark,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "采集坐标：${"%.5f".format(item.latitude)}, ${"%.5f".format(item.longitude)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CampusColors.MintDark,
                            )
                        }
                    }
                }
            }

            if (item.checklistSummary.isNotBlank()) {
                WhiteCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "设备检查清单",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CampusColors.TextPrimary,
                    )
                    Text(
                        text = item.checklistSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CampusColors.TextPrimary,
                    )
                }
            }

            WhiteCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "现场照片与备注",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CampusColors.TextPrimary,
                )
                if (item.photos().isEmpty()) {
                    Text("暂无照片", style = MaterialTheme.typography.bodySmall, color = CampusColors.TextSecondary)
                } else {
                    PhotoStrip(item.photos())
                }
                HorizontalDivider(color = CampusColors.CardBorder)
                Text(
                    text = item.note.ifBlank { "无备注" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CampusColors.TextPrimary,
                )
            }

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
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CampusColors.CoralError,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("detail_recheck"),
                    ) {
                        Text("立即复查此异常", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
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
                    taskHistory.firstOrNull {
                        it.id != item.id && (it.recordedAt < item.recordedAt || (it.recordedAt == item.recordedAt && it.id < item.id))
                    }
                }
                if (previousNormal != null) {
                    ComparisonCard(
                        title = "同设备上一条记录对比",
                        previous = previousNormal,
                        current = item,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = CampusColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = CampusColors.TextPrimary)
    }
}

@Composable
private fun ComparisonCard(
    title: String,
    previous: InspectionRecord,
    current: InspectionRecord,
) {
    WhiteCard(
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("comparison_card"),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = CampusColors.TextPrimary,
        )
        ComparisonRecordSection("前期记录", previous)
        ComparisonRecordSection("当前记录", current)
    }
}

@Composable
private fun ComparisonRecordSection(label: String, record: InspectionRecord) {
    val type = record.resultType.toResultType()
    val abnormal = type.isAbnormalType()
    val bgColor = if (abnormal) CampusColors.CoralSoft else CampusColors.MintSoft
    val borderColor = if (abnormal) CampusColors.CoralError.copy(alpha = 0.25f) else CampusColors.MintPrimary.copy(alpha = 0.25f)
    val accentColor = if (abnormal) CampusColors.CoralError else CampusColors.MintDark

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$label · ${type.label} · ${record.inspectorName} · ${record.recordedAt.formatTime("M月d日 HH:mm")}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
            if (record.checklistSummary.isNotBlank()) {
                Text(
                    text = record.checklistSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextPrimary,
                )
            }
            Text(
                text = "备注：${record.note.ifBlank { "无备注" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = CampusColors.TextPrimary,
            )
            if (record.photos().isEmpty()) {
                Text("照片：无", style = MaterialTheme.typography.bodySmall, color = CampusColors.TextSecondary)
            } else {
                PhotoStrip(record.photos())
            }
        }
    }
}

@Composable
private fun IssueTimelineCard(chain: List<InspectionRecord>, currentId: Long) {
    WhiteCard(contentPadding = PaddingValues(14.dp)) {
        Text(
            text = "异常复查时间轴（共 ${chain.size} 次记录）",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = CampusColors.TextPrimary,
        )
        chain.forEachIndexed { index, step ->
            val tag = if (index == 0) "首报异常" else "第 $index 次复查"
            val here = if (step.id == currentId) " [当前]" else ""
            val type = step.resultType.toResultType()
            val dotColor = if (type.isAbnormalType()) CampusColors.CoralError else CampusColors.MintPrimary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = "$tag$here · ${type.label} · ${step.inspectorName} · ${step.recordedAt.formatTime("M月d日 HH:mm")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (step.id == currentId) CampusColors.TextPrimary else CampusColors.TextSecondary,
                    fontWeight = if (step.id == currentId) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
