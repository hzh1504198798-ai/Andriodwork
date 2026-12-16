package com.example.inspectionlab4.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.prefs.InspectorNameStore
import kotlinx.coroutines.launch

@Composable
fun InspectorNameSettings() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val savedName by remember(context) {
        InspectorNameStore.observe(context)
    }.collectAsState(initial = "读取中…")
    var inputName by rememberSaveable { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("当前巡检员：$savedName", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = inputName,
            onValueChange = {
                inputName = it
                feedback = null
            },
            label = { Text("输入巡检员姓名") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "巡检员姓名输入框" },
        )
        Button(
            enabled = inputName.isNotBlank(),
            modifier = Modifier.semantics { contentDescription = "保存巡检员姓名到本机" },
            onClick = {
                val trimmed = inputName.trim()
                scope.launch {
                    InspectorNameStore.save(context, trimmed)
                    inputName = ""
                    feedback = "已保存为：$trimmed（强行停止重开 App 仍有效）"
                }
            },
        ) { Text("保存姓名") }
        feedback?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
