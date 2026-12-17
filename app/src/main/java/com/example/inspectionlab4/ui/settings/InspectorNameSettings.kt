package com.example.inspectionlab4.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.prefs.InspectorNameStore
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = CampusColors.WarmOrangeSoft,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CampusIcon(
                        kind = CampusIconKind.PERSON,
                        tint = CampusColors.WarmOrange,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = savedName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = CampusColors.TextPrimary,
                )
                Text(
                    text = "当前巡检员 · 本机 DataStore 持久化",
                    style = MaterialTheme.typography.bodySmall,
                    color = CampusColors.TextSecondary,
                )
            }
        }

        OutlinedTextField(
            value = inputName,
            onValueChange = {
                inputName = it
                feedback = null
            },
            label = { Text("修改巡检员姓名") },
            placeholder = { Text("输入姓名后保存即可换人复查") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CampusColors.WarmOrange,
                unfocusedBorderColor = CampusColors.CardBorder,
                focusedContainerColor = CampusColors.PageBg,
                unfocusedContainerColor = CampusColors.PageBg,
                focusedLabelColor = CampusColors.WarmOrange,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "巡检员姓名输入框" },
        )

        Button(
            enabled = inputName.isNotBlank(),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = CampusColors.WarmOrange,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .semantics { contentDescription = "保存巡检员姓名到本机" },
            onClick = {
                val trimmed = inputName.trim()
                scope.launch {
                    InspectorNameStore.save(context, trimmed)
                    inputName = ""
                    feedback = "已保存为：$trimmed（强行停止重开 App 仍有效）"
                }
            },
        ) {
            CampusIcon(CampusIconKind.CHECK, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("保存姓名", fontWeight = FontWeight.Bold)
        }

        feedback?.let {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CampusColors.MintSoft,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = it,
                    color = CampusColors.MintDark,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}
