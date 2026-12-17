package com.example.inspectionlab4.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class CampusIconKind {
    HOME,
    LIST,
    LOCATION,
    SETTINGS,
    CHECK,
    CHECK_CIRCLE,
    CLOSE,
    ADD,
    SEARCH,
    PERSON,
    ARROW_BACK,
    ARROW_RIGHT,
    WARNING,
    INFO,
    STAR,
    DEVICE,
    REFRESH,
    PLAY,
}

/**
 * 零外部依赖的 Compose Canvas 矢量图标组件，线条清晰且自适应尺寸与配色。
 */
@Composable
fun CampusIcon(
    kind: CampusIconKind,
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp),
    contentDescription: String? = null,
) {
    val descModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = descModifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = (minOf(w, h) * 0.09f).coerceAtLeast(2.2f)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            CampusIconKind.HOME -> {
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.48f)
                    moveTo(w * 0.25f, h * 0.42f)
                    lineTo(w * 0.25f, h * 0.82f)
                    lineTo(w * 0.75f, h * 0.82f)
                    lineTo(w * 0.75f, h * 0.42f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.LIST -> {
                listOf(0.28f, 0.50f, 0.72f).forEach { y ->
                    drawCircle(color = tint, radius = strokeWidth * 0.65f, center = Offset(w * 0.22f, h * y))
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.36f, h * y),
                        end = Offset(w * 0.82f, h * y),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
            }

            CampusIconKind.LOCATION -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.86f)
                    cubicTo(w * 0.22f, h * 0.60f, w * 0.20f, h * 0.44f, w * 0.20f, h * 0.38f)
                    cubicTo(w * 0.20f, h * 0.22f, w * 0.34f, h * 0.14f, w * 0.50f, h * 0.14f)
                    cubicTo(w * 0.66f, h * 0.14f, w * 0.80f, h * 0.22f, w * 0.80f, h * 0.38f)
                    cubicTo(w * 0.80f, h * 0.44f, w * 0.78f, h * 0.60f, w * 0.50f, h * 0.86f)
                    close()
                }
                drawPath(path, color = tint, style = stroke)
                drawCircle(color = tint, radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.38f), style = stroke)
            }

            CampusIconKind.SETTINGS -> {
                val cx = w * 0.50f
                val cy = h * 0.50f
                drawCircle(color = tint, radius = w * 0.16f, center = Offset(cx, cy), style = stroke)
                drawCircle(color = tint, radius = w * 0.30f, center = Offset(cx, cy), style = stroke)
                for (i in 0 until 6) {
                    val angle = i * PI / 3.0
                    val sx = cx + (w * 0.30f * cos(angle)).toFloat()
                    val sy = cy + (h * 0.30f * sin(angle)).toFloat()
                    val ex = cx + (w * 0.40f * cos(angle)).toFloat()
                    val ey = cy + (h * 0.40f * sin(angle)).toFloat()
                    drawLine(tint, Offset(sx, sy), Offset(ex, ey), strokeWidth = strokeWidth, cap = StrokeCap.Round)
                }
            }

            CampusIconKind.CHECK -> {
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.72f)
                    lineTo(w * 0.80f, h * 0.30f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.CHECK_CIRCLE -> {
                drawCircle(color = tint, radius = minOf(w, h) * 0.36f, style = stroke)
                val path = Path().apply {
                    moveTo(w * 0.34f, h * 0.51f)
                    lineTo(w * 0.45f, h * 0.63f)
                    lineTo(w * 0.68f, h * 0.38f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.CLOSE -> {
                drawLine(tint, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), strokeWidth, StrokeCap.Round)
            }

            CampusIconKind.ADD -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.78f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), strokeWidth, StrokeCap.Round)
            }

            CampusIconKind.SEARCH -> {
                drawCircle(
                    color = tint,
                    radius = minOf(w, h) * 0.25f,
                    center = Offset(w * 0.44f, h * 0.44f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.62f, h * 0.62f),
                    end = Offset(w * 0.80f, h * 0.80f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }

            CampusIconKind.PERSON -> {
                drawCircle(
                    color = tint,
                    radius = minOf(w, h) * 0.16f,
                    center = Offset(w * 0.50f, h * 0.34f),
                    style = stroke,
                )
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.80f)
                    cubicTo(w * 0.24f, h * 0.58f, w * 0.76f, h * 0.58f, w * 0.78f, h * 0.80f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.ARROW_BACK -> {
                val path = Path().apply {
                    moveTo(w * 0.76f, h * 0.50f)
                    lineTo(w * 0.24f, h * 0.50f)
                    moveTo(w * 0.48f, h * 0.26f)
                    lineTo(w * 0.24f, h * 0.50f)
                    lineTo(w * 0.48f, h * 0.74f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.ARROW_RIGHT -> {
                val path = Path().apply {
                    moveTo(w * 0.38f, h * 0.24f)
                    lineTo(w * 0.64f, h * 0.50f)
                    lineTo(w * 0.38f, h * 0.76f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.WARNING -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.80f)
                    lineTo(w * 0.16f, h * 0.80f)
                    close()
                }
                drawPath(path, color = tint, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.40f), Offset(w * 0.50f, h * 0.58f), strokeWidth, StrokeCap.Round)
                drawCircle(tint, radius = strokeWidth * 0.55f, center = Offset(w * 0.50f, h * 0.70f))
            }

            CampusIconKind.INFO -> {
                drawCircle(color = tint, radius = minOf(w, h) * 0.36f, style = stroke)
                drawCircle(color = tint, radius = strokeWidth * 0.55f, center = Offset(w * 0.50f, h * 0.34f))
                drawLine(tint, Offset(w * 0.50f, h * 0.47f), Offset(w * 0.50f, h * 0.68f), strokeWidth, StrokeCap.Round)
            }

            CampusIconKind.STAR -> {
                val cx = w * 0.50f
                val cy = h * 0.52f
                val outerR = minOf(w, h) * 0.36f
                val innerR = outerR * 0.45f
                val path = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val angle = -PI / 2.0 + i * PI / 5.0
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.DEVICE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.22f),
                    size = Size(w * 0.68f, h * 0.44f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = stroke,
                )
                drawLine(tint, Offset(w * 0.50f, h * 0.66f), Offset(w * 0.50f, h * 0.78f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.78f), Offset(w * 0.68f, h * 0.78f), strokeWidth, StrokeCap.Round)
            }

            CampusIconKind.REFRESH -> {
                drawArc(
                    color = tint,
                    startAngle = -45f,
                    sweepAngle = 285f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    style = stroke,
                )
                val path = Path().apply {
                    moveTo(w * 0.74f, h * 0.20f)
                    lineTo(w * 0.78f, h * 0.38f)
                    lineTo(w * 0.60f, h * 0.36f)
                }
                drawPath(path, color = tint, style = stroke)
            }

            CampusIconKind.PLAY -> {
                val path = Path().apply {
                    moveTo(w * 0.34f, h * 0.24f)
                    lineTo(w * 0.76f, h * 0.50f)
                    lineTo(w * 0.34f, h * 0.76f)
                    close()
                }
                drawPath(path, color = tint)
            }
        }
    }
}

/**
 * 顶部柔和渐变背景容器，底部自然融入浅灰页面底色 `#F5F7FA`。
 */
@Composable
fun GradientPageBox(
    headerTopColor: Color,
    modifier: Modifier = Modifier,
    headerHeight: Dp = 220.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CampusColors.PageBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            headerTopColor,
                            headerTopColor.copy(alpha = 0.45f),
                            CampusColors.PageBg,
                        ),
                    ),
                ),
        )
        content()
    }
}

/**
 * 方案 C 统一圆角白色卡片容器，带淡边框与轻量阴影。
 */
@Composable
fun WhiteCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderColor: Color = CampusColors.CardBorder,
    containerColor: Color = Color.White,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    elevation: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = elevation,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = elevation,
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

/**
 * 胶囊状态徽章，支持可选状态圆点。
 */
@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
        }
    }
}

private data class DeviceBadgeStyle(
    val containerColor: Color,
    val iconColor: Color,
    val kind: CampusIconKind,
)

/**
 * 根据设备名称或类型关键字展示柔和圆角图标徽章。
 */
@Composable
fun DeviceTypeBadge(
    deviceType: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val key = deviceType.lowercase()
    val style = when {
        key.contains("火") || key.contains("消") || key.contains("烟") || key.contains("应急") ->
            DeviceBadgeStyle(CampusColors.CoralSoft, CampusColors.CoralError, CampusIconKind.WARNING)
        key.contains("空调") || key.contains("新风") || key.contains("温度") || key.contains("气体") || key.contains("传感") ->
            DeviceBadgeStyle(CampusColors.MintSoft, CampusColors.MintDark, CampusIconKind.INFO)
        key.contains("投影") || key.contains("激光") || key.contains("幕") || key.contains("显示") ->
            DeviceBadgeStyle(CampusColors.BlueSoft, CampusColors.BluePrimary, CampusIconKind.STAR)
        key.contains("电") || key.contains("交换") || key.contains("实验") || key.contains("稳压") || key.contains("网络") ->
            DeviceBadgeStyle(CampusColors.WarmOrangeSoft, CampusColors.WarmOrange, CampusIconKind.DEVICE)
        else ->
            DeviceBadgeStyle(CampusColors.BlueSoft, CampusColors.BluePrimary, CampusIconKind.DEVICE)
    }

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = style.containerColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            CampusIcon(
                kind = style.kind,
                tint = style.iconColor,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}
