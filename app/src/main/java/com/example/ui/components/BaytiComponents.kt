package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.ProductSummary
import com.example.ui.theme.LocalBaytiColors

/**
 * Custom vector emblem echoing the Bayti Stock brand icon:
 * Emerald badge + white-to-gold house silhouette + golden window + fresh leaf + checkmark.
 */
@Composable
fun BaytiBrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 92.dp,
    showBadgeBackground: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showBadgeBackground) {
                    Modifier
                        .clip(RoundedCornerShape(size * 0.26f))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF128252), Color(0xFF074A2E), Color(0xFF042B1B))
                            )
                        )
                        .border(1.5.dp, Color(0x44F3C86A), RoundedCornerShape(size * 0.26f))
                } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.78f)) {
            val w = this.size.width
            val h = this.size.height

            // House roof & walls
            val house = Path().apply {
                moveTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.13f, h * 0.45f)
                lineTo(w * 0.22f, h * 0.45f)
                lineTo(w * 0.22f, h * 0.80f)
                lineTo(w * 0.78f, h * 0.80f)
                lineTo(w * 0.78f, h * 0.62f)
                lineTo(w * 0.68f, h * 0.62f)
                lineTo(w * 0.68f, h * 0.70f)
                lineTo(w * 0.32f, h * 0.70f)
                lineTo(w * 0.32f, h * 0.42f)
                lineTo(w * 0.50f, h * 0.27f)
                lineTo(w * 0.68f, h * 0.42f)
                lineTo(w * 0.87f, h * 0.45f)
                close()
            }
            drawPath(
                path = house,
                brush = Brush.linearGradient(
                    listOf(Color.White, Color(0xFFFFF6DC), Color(0xFFF3C86A)),
                    start = Offset(w * 0.15f, h * 0.2f),
                    end = Offset(w * 0.88f, h * 0.7f),
                ),
            )

            // 4 golden window panes
            val winColor = Color(0xFFF3C86A)
            val pane = w * 0.085f
            val gap = w * 0.03f
            val wx = w * 0.50f - pane - gap / 2f
            val wy = h * 0.44f
            drawRoundRect(winColor, Offset(wx, wy), Size(pane, pane), CornerRadius(3f, 3f))
            drawRoundRect(winColor, Offset(wx + pane + gap, wy), Size(pane, pane), CornerRadius(3f, 3f))
            drawRoundRect(winColor, Offset(wx, wy + pane + gap), Size(pane, pane), CornerRadius(3f, 3f))
            drawRoundRect(winColor, Offset(wx + pane + gap, wy + pane + gap), Size(pane, pane), CornerRadius(3f, 3f))

            // Vibrant green leaf on bottom-left
            val leaf = Path().apply {
                moveTo(w * 0.08f, h * 0.58f)
                cubicTo(w * 0.08f, h * 0.74f, w * 0.20f, h * 0.84f, w * 0.35f, h * 0.82f)
                cubicTo(w * 0.33f, h * 0.67f, w * 0.22f, h * 0.57f, w * 0.08f, h * 0.58f)
                close()
            }
            drawPath(leaf, color = Color(0xFF6EDB5E))

            // Gold-to-mint checkmark on bottom-right
            val check = Path().apply {
                moveTo(w * 0.56f, h * 0.62f)
                lineTo(w * 0.69f, h * 0.75f)
                lineTo(w * 0.92f, h * 0.48f)
            }
            drawPath(
                path = check,
                brush = Brush.linearGradient(listOf(Color(0xFFF3C86A), Color(0xFF7BE362))),
                style = Stroke(width = w * 0.095f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun BaytiCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = LocalBaytiColors.current
    val shape = RoundedCornerShape(20.dp)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.dp, ext.cardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(1.dp, ext.cardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            content = content,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = backgroundColor,
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun DepletionPill(summary: ProductSummary, isArabic: Boolean, modifier: Modifier = Modifier) {
    val ext = LocalBaytiColors.current
    val pred = summary.prediction
    val (label, fg, bg) = when {
        pred.isOutOfStock -> Triple(
            if (isArabic) "نفد" else "Empty",
            ext.statusDanger, ext.statusDangerBg
        )
        summary.nearestExpiryBucket == ExpirationBucket.EXPIRED -> Triple(
            if (isArabic) "منتهي الصلاحية" else "Expired",
            ext.statusDanger, ext.statusDangerBg
        )
        pred.hasPrediction -> {
            val d = pred.remainingDays ?: 0.0
            val dStr = if (d < 10.0) MeasurementEngine.formatQuantity(d, 1) else d.toInt().toString()
            val lbl = if (isArabic) "يكفي $dStr يوم" else "$dStr d left"
            when {
                d <= 3.0 -> Triple(lbl, ext.statusDanger, ext.statusDangerBg)
                pred.isLowStock -> Triple(lbl, ext.statusWarn, ext.statusWarnBg)
                else -> Triple(lbl, ext.statusOk, ext.statusOkBg)
            }
        }
        else -> Triple(
            if (isArabic) "بدون معدل" else "No rate",
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
    }
    StatusPill(label, fg, bg, modifier)
}

@Composable
fun QuickActionTile(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val ext = LocalBaytiColors.current
    val bg = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val subFg = if (highlighted) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    val iconBg = if (highlighted) Color.White.copy(alpha = 0.18f) else tint.copy(alpha = 0.13f)
    val iconTint = if (highlighted) ext.goldBright else tint

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = if (highlighted) BorderStroke(1.dp, ext.gold.copy(alpha = 0.5f)) else BorderStroke(1.dp, ext.cardBorder),
        shadowElevation = if (highlighted) 4.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Text(
                text = title,
                color = fg,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = subFg,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * Interactive-style crisp Compose Canvas Donut Chart for Reports & Consumption ratio.
 */
@Composable
fun ConsumptionDonutChart(
    consumedPercent: Float,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    val consumedColor = ext.vibrantAccent
    val remainingColor = ext.gold
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val clamped = consumedPercent.coerceIn(0f, 100f)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Box(
            modifier = Modifier.size(136.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(136.dp)) {
                val strokeWidth = size.minDimension * 0.21f
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth),
                )
                val consumedSweep = (clamped / 100f) * 360f
                val remainingSweep = 360f - consumedSweep
                if (remainingSweep > 0.5f) {
                    drawArc(
                        color = remainingColor,
                        startAngle = -90f + consumedSweep,
                        sweepAngle = remainingSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                }
                if (consumedSweep > 0.5f) {
                    drawArc(
                        color = consumedColor,
                        startAngle = -90f,
                        sweepAngle = consumedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${clamped.toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isArabic) "مستهلك" else "Used",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDotRow(
                color = consumedColor,
                label = if (isArabic) "مستهلك" else "Consumed",
                value = "${clamped.toInt()}%",
            )
            LegendDotRow(
                color = remainingColor,
                label = if (isArabic) "متبقي" else "Remaining",
                value = "${(100f - clamped).toInt()}%",
            )
        }
    }
}

@Composable
private fun LegendDotRow(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(color))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * 7-day product consumption bar chart mirroring the Bayti Stock product detail mockup.
 */
@Composable
fun SevenDayConsumptionBarChart(
    dailyTotals: List<Double>,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    val labels = if (isArabic) listOf("6-", "5-", "4-", "3-", "2-", "أمس", "اليوم")
    else listOf("-6d", "-5d", "-4d", "-3d", "-2d", "Yest", "Today")
    val safeValues = if (dailyTotals.size == 7) dailyTotals else List(7) { 0.0 }
    val maxVal = (safeValues.maxOrNull() ?: 0.0).coerceAtLeast(0.001)
    val barColor = ext.vibrantAccent
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .padding(horizontal = 6.dp)
        ) {
            val count = 7
            val slotW = size.width / count
            val barW = slotW * 0.44f
            for (i in 0 until count) {
                val x = i * slotW + (slotW - barW) / 2f
                // Track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 6f),
                    size = Size(barW, size.height - 6f),
                    cornerRadius = CornerRadius(14f, 14f),
                )
                val v = safeValues[i].coerceAtLeast(0.0)
                if (v > 0.0) {
                    val hFrac = (v / maxVal).toFloat().coerceIn(0.12f, 1f)
                    val bh = (size.height - 6f) * hFrac
                    drawRoundRect(
                        color = if (i == 6) ext.gold else barColor,
                        topLeft = Offset(x, size.height - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { idx, lbl ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (safeValues[idx] > 0.0) MeasurementEngine.formatQuantity(safeValues[idx], 1) else "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (safeValues[idx] > 0.0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(6.dp))
            action()
        }
    }
}
