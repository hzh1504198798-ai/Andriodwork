package com.example.inspectionlab4.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 契约接口：全应用统一 Material3 主题封装。
 *
 * TODO(李啸): 在 feat/settings-checklist-backend 分支中完善校园主题色板、状态语义色（正常绿/异常红/已恢复青）与排版规范。
 */
@Composable
fun InspectionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Color(0xFF164BB8)),
        content = content,
    )
}
