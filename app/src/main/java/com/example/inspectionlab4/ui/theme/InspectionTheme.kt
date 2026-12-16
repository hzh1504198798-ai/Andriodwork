package com.example.inspectionlab4.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CampusBlue = Color(0xFF164BB8)
private val CampusBlueContainer = Color(0xFFDCE4FF)
private val CampusTeal = Color(0xFF006A6A)
private val CampusError = Color(0xFFB3261E)
private val CampusErrorContainer = Color(0xFFF9DEDC)
private val CampusBackground = Color(0xFFF7F9FC)

private val CampusLightColors = lightColorScheme(
    primary = CampusBlue,
    onPrimary = Color.White,
    primaryContainer = CampusBlueContainer,
    onPrimaryContainer = Color(0xFF001945),
    secondary = CampusTeal,
    onSecondary = Color.White,
    error = CampusError,
    onError = Color.White,
    errorContainer = CampusErrorContainer,
    onErrorContainer = Color(0xFF410E0B),
    background = CampusBackground,
    surface = Color.White,
    surfaceVariant = Color(0xFFE9EEF7),
)

/**
 * 智巡校园统一 Material3 主题配置（李啸模块）。
 */
@Composable
fun InspectionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CampusLightColors,
        content = content,
    )
}
