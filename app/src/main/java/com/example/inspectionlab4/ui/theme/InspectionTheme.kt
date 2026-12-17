package com.example.inspectionlab4.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 方案 C（分模块语义多彩风）全套设计 Token：
 * 巡检/历史/轨迹使用晴空蓝主色，表单采集使用薄荷绿主色，异常状态使用珊瑚红，设置页使用暖阳橙。
 */
object CampusColors {
    val BluePrimary = Color(0xFF2563EB)
    val BlueSoft = Color(0xFFEFF6FF)
    val BlueHeaderTop = Color(0xFFDCEBFF)

    val MintPrimary = Color(0xFF10B981)
    val MintDark = Color(0xFF059669)
    val MintSoft = Color(0xFFE7F9F1)
    val MintHeaderTop = Color(0xFFD6F5E8)

    val CoralError = Color(0xFFDC2626)
    val CoralSoft = Color(0xFFFFF1F2)
    val CoralHeaderTop = Color(0xFFFEE2E2)

    val WarmOrange = Color(0xFFF97316)
    val WarmOrangeSoft = Color(0xFFFFF7ED)
    val WarmHeaderTop = Color(0xFFFFEDD5)

    val PageBg = Color(0xFFF5F7FA)
    val CardBorder = Color(0xFFE6ECF5)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF64748B)
    val TextMuted = Color(0xFF94A3B8)
}

private val CampusLightColors = lightColorScheme(
    primary = CampusColors.BluePrimary,
    onPrimary = Color.White,
    primaryContainer = CampusColors.BlueSoft,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = CampusColors.MintPrimary,
    onSecondary = Color.White,
    secondaryContainer = CampusColors.MintSoft,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = CampusColors.WarmOrange,
    onTertiary = Color.White,
    tertiaryContainer = CampusColors.WarmOrangeSoft,
    onTertiaryContainer = Color(0xFF9A3412),
    error = CampusColors.CoralError,
    onError = Color.White,
    errorContainer = CampusColors.CoralSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    background = CampusColors.PageBg,
    onBackground = CampusColors.TextPrimary,
    surface = Color.White,
    onSurface = CampusColors.TextPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = CampusColors.TextSecondary,
    outline = CampusColors.CardBorder,
)

/**
 * 智巡校园统一 Material3 主题配置（方案 C 语义多彩设计系统）。
 */
@Composable
fun InspectionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CampusLightColors,
        content = content,
    )
}
