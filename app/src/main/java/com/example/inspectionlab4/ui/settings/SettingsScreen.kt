package com.example.inspectionlab4.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 契约页面：设置与巡检员信息页。
 *
 * TODO(李啸): 在 feat/settings-checklist-backend 分支中美化卡片布局，并补充：
 *  1. 定位来源（GPS_PROVIDER / WGS-84）与底图坐标系（OSM / GCJ-02）说明卡片；
 *  2. 团队成员署名与操作指南卡片；
 *  3. 无障碍 contentDescription 优化。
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
                InspectorNameSettings()
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("后端服务连通检测", style = MaterialTheme.typography.titleMedium)
                Text("目标地址：http://10.0.2.2:8765", style = MaterialTheme.typography.bodySmall)
                Text(healthStatus, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    enabled = !testing,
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
    }
}
