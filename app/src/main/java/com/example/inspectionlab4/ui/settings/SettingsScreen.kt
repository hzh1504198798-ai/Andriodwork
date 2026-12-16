package com.example.inspectionlab4.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 独立设置与系统信息页面（李啸模块）。
 */
@Composable
fun SettingsScreen(onTestHealth: suspend () -> String) {
    val scope = rememberCoroutineScope()
    var healthStatus by remember { mutableStateOf("点击下方按钮检测本地教学后端连通性") }
    var testing by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("设置与系统信息", style = MaterialTheme.typography.headlineMedium)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("巡检员配置（DataStore 本机保存）", style = MaterialTheme.typography.titleMedium)
                Text(
                    "修改巡检员姓名后可用于演示「发现异常 → 换人复查」闭环流程。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InspectorNameSettings()
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("后端服务连通检测", style = MaterialTheme.typography.titleMedium)
                Text("模拟器目标地址：http://10.0.2.2:8765", style = MaterialTheme.typography.bodySmall)
                Text("可用测试教室：A203(8台)、A204(2台)、B305(5台)、C102(4台)、A205(空)", style = MaterialTheme.typography.bodySmall)
                Text(healthStatus, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    enabled = !testing,
                    modifier = Modifier.semantics { contentDescription = "测试本地 Python 后端服务连通性" },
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
                ) { Text(if (testing) "检测中..." else "测试后端连接") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("定位来源与底图坐标系说明", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• 定位来源：Android 原生 LocationManager.GPS_PROVIDER（输出国际标准 WGS-84 坐标）。",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "• 数据库保存：Room 严格保留原始 WGS-84 坐标，不污染底层采集样本。",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "• 底图坐标系：开源 osmdroid（OSM 底图）同样采用 WGS-84，可直接无偏绘制；" +
                        "若切换高德等国内加密底图，则在渲染层通过 WGS-84 → GCJ-02 算法实时纠偏，并保留 Compose Canvas 离线兜底视图。",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("智巡校园（CampusInspect）团队信息", style = MaterialTheme.typography.titleMedium)
                Text("• 成员 A（主力/异常复查闭环）：何志恒", style = MaterialTheme.typography.bodySmall)
                Text("• 成员 B（定位与双视图轨迹）：武建志", style = MaterialTheme.typography.bodySmall)
                Text("• 成员 C（设置页/清单/后端/验收）：李啸", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
