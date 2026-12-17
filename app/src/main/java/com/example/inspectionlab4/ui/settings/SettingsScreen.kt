package com.example.inspectionlab4.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
import com.example.inspectionlab4.ui.theme.GradientPageBox
import com.example.inspectionlab4.ui.theme.StatusPill
import com.example.inspectionlab4.ui.theme.WhiteCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 独立设置与系统信息页面（方案 C 暖阳橙个人设置风格，李啸模块）。
 */
@Composable
fun SettingsScreen(onTestHealth: suspend () -> String) {
    val scope = rememberCoroutineScope()
    var healthStatus by remember { mutableStateOf("点击下方按钮检测本地教学后端连通性") }
    var testing by remember { mutableStateOf(false) }

    GradientPageBox(headerTopColor = CampusColors.WarmHeaderTop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = CampusColors.TextPrimary,
                )
                StatusPill(
                    text = "智巡校园 v1.0",
                    containerColor = Color.White,
                    contentColor = CampusColors.WarmOrange,
                )
            }

            WhiteCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "修改巡检员姓名后，可用于演示「发现异常 → 换人复查」闭环流程。",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
                InspectorNameSettings()
            }

            WhiteCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionHeader(
                    iconKind = CampusIconKind.DEVICE,
                    title = "后端服务连通检测",
                )
                Text(
                    text = "模拟器目标地址：http://10.0.2.2:8765",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
                Text(
                    text = "可用测试教室：A203(8台)、A204(2台)、B305(5台)、C102(4台)、A205(空)",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CampusColors.PageBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = healthStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = CampusColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                OutlinedButton(
                    enabled = !testing,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, CampusColors.WarmOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .semantics { contentDescription = "测试本地 Python 后端服务连通性" },
                    onClick = {
                        testing = true
                        healthStatus = "正在检测 /health..."
                        scope.launch {
                            healthStatus = try {
                                onTestHealth()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                "连接失败：${e.message ?: e.javaClass.simpleName}"
                            } finally {
                                testing = false
                            }
                        }
                    },
                ) {
                    CampusIcon(
                        kind = CampusIconKind.REFRESH,
                        tint = CampusColors.WarmOrange,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (testing) "检测中..." else "测试后端连接",
                        color = CampusColors.WarmOrange,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            WhiteCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionHeader(
                    iconKind = CampusIconKind.LOCATION,
                    title = "定位来源与底图坐标系说明",
                )
                Text(
                    text = "• 定位来源：Android 原生 LocationManager.GPS_PROVIDER（输出国际标准 WGS-84 坐标）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
                Text(
                    text = "• 数据库保存：Room 严格保留原始 WGS-84 坐标，不污染底层采集样本。",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
                Text(
                    text = "• 底图坐标系：开源 osmdroid（OSM 底图）采用 WGS-84，可直接无偏绘制；" +
                        "高德国内底图在渲染层通过 WGS-84 → GCJ-02 实时纠偏，并保留 Compose Canvas 离线兜底视图。",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
            }

            WhiteCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionHeader(
                    iconKind = CampusIconKind.STAR,
                    title = "智巡校园（CampusInspect）团队信息",
                )
                TeamMemberRow("成员 A · 主力/异常复查闭环", "何志恒")
                HorizontalDivider(color = CampusColors.CardBorder)
                TeamMemberRow("成员 B · 定位与双视图轨迹", "武建志")
                HorizontalDivider(color = CampusColors.CardBorder)
                TeamMemberRow("成员 C · 设置/清单/后端/验收", "李啸")
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    iconKind: CampusIconKind,
    title: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = CircleShape,
            color = CampusColors.WarmOrangeSoft,
        ) {
            Box(contentAlignment = Alignment.Center) {
                CampusIcon(
                    kind = iconKind,
                    tint = CampusColors.WarmOrange,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = CampusColors.TextPrimary,
        )
    }
}

@Composable
private fun TeamMemberRow(role: String, name: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(role, style = MaterialTheme.typography.bodySmall, color = CampusColors.TextSecondary)
        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = CampusColors.TextPrimary)
    }
}
