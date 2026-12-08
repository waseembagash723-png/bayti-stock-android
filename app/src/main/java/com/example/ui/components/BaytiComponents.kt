package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.ProductSummary
import com.example.ui.theme.LocalBaytiColors
import java.util.Calendar

/**
 * Brand emblem featuring the Bayti Stock (مخزون بيتي) glossy house,
 * glowing four-pane golden window, fresh lime leaves, and checkmark.
 */
@Composable
fun BaytiBrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    showBadgeBackground: Boolean = true,
) {
    val ext = LocalBaytiColors.current
    if (showBadgeBackground) {
        val corner = size * 0.25f
        Box(
            modifier = modifier
                .size(size)
                .shadow(10.dp, RoundedCornerShape(corner), ambientColor = ext.headerEnd, spotColor = ext.headerEnd)
                .clip(RoundedCornerShape(corner))
                .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(corner)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_app_icon_fg),
                contentDescription = "شعار مخزون بيتي",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Image(
            painter = painterResource(id = R.drawable.img_brand_mark),
            contentDescription = "شعار مخزون بيتي",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    }
}

/**
 * Signature glossy vertical emerald gradient button matching the reference mockup's
 * primary CTA buttons ("ابدأ الآن / Get Started" and "حفظ المنتج").
 */
@Composable
fun EmeraldGradientButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 28.dp,
    height: Dp = 56.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val ext = LocalBaytiColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val brush = if (enabled) {
        Brush.verticalGradient(listOf(ext.ctaStart, ext.ctaEnd))
    } else {
        Brush.verticalGradient(
            listOf(
                ext.ctaStart.copy(alpha = 0.42f),
                ext.ctaEnd.copy(alpha = 0.42f),
            )
        )
    }

    Box(
        modifier = modifier
            .height(height)
            .shadow(
                elevation = if (enabled) 8.dp else 0.dp,
                shape = shape,
                ambientColor = ext.ctaEnd.copy(alpha = 0.5f),
                spotColor = ext.ctaEnd.copy(alpha = 0.6f),
            )
            .clip(shape)
            .background(brush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.32f), Color.Transparent)
                ),
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/**
 * Crisp emerald corner scanner brackets drawn over the camera/photo preview frame
 * on the Add Product screen, matching the reference mockup.
 */
@Composable
fun CameraScannerBracketsOverlay(
    modifier: Modifier = Modifier,
    bracketColor: Color = Color(0xFF1DB963),
) {
    Canvas(modifier = modifier) {
        val strokePx = 4.dp.toPx()
        val arm = size.minDimension * 0.16f
        val pad = 16.dp.toPx()
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
        val r = 10.dp.toPx()

        // Top-left
        drawLine(bracketColor, Offset(pad + r, pad), Offset(pad + arm, pad), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(bracketColor, Offset(pad, pad + r), Offset(pad, pad + arm), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawArc(bracketColor, 180f, 90f, false, Offset(pad, pad), Size(r * 2, r * 2), style = stroke)

        // Top-right
        drawLine(bracketColor, Offset(size.width - pad - arm, pad), Offset(size.width - pad - r, pad), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(bracketColor, Offset(size.width - pad, pad + r), Offset(size.width - pad, pad + arm), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawArc(bracketColor, 270f, 90f, false, Offset(size.width - pad - r * 2, pad), Size(r * 2, r * 2), style = stroke)

        // Bottom-left
        drawLine(bracketColor, Offset(pad + r, size.height - pad), Offset(pad + arm, size.height - pad), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(bracketColor, Offset(pad, size.height - pad - arm), Offset(pad, size.height - pad - r), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawArc(bracketColor, 90f, 90f, false, Offset(pad, size.height - pad - r * 2), Size(r * 2, r * 2), style = stroke)

        // Bottom-right
        drawLine(bracketColor, Offset(size.width - pad - arm, size.height - pad), Offset(size.width - pad - r, size.height - pad), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(bracketColor, Offset(size.width - pad, size.height - pad - arm), Offset(size.width - pad, size.height - pad - r), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawArc(bracketColor, 0f, 90f, false, Offset(size.width - pad - r * 2, size.height - pad - r * 2), Size(r * 2, r * 2), style = stroke)
    }
}

@Composable
fun BaytiCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 2.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = LocalBaytiColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.85f))
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = elevation),
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = elevation),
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
    val iconBg = if (highlighted) Color.White.copy(alpha = 0.18f) else tint.copy(alpha = 0.12f)
    val iconTint = if (highlighted) ext.goldBright else tint

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = if (highlighted) BorderStroke(1.dp, ext.gold.copy(alpha = 0.45f)) else BorderStroke(1.dp, ext.cardBorder),
        shadowElevation = if (highlighted) 4.dp else 1.5.dp,
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(21.dp))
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
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
 * Thick clean emerald + warm olive-gold Donut Chart matching the Reports screen mockup.
 */
@Composable
fun ConsumptionDonutChart(
    consumedPercent: Float,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    val consumedColor = ext.vibrantAccent
    val remainingColor = Color(0xFFB7C4BA)
    val secondaryGold = ext.chartRemaining
    val surfaceBg = MaterialTheme.colorScheme.surface
    val clamped = consumedPercent.coerceIn(0f, 100f)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            LegendDotRow(
                color = consumedColor,
                label = if (isArabic) "مستهلك" else "Consumed",
                value = "${clamped.toInt()}%",
            )
            LegendDotRow(
                color = secondaryGold,
                label = if (isArabic) "متبقي" else "Remaining",
                value = "${(100f - clamped).toInt()}%",
            )
        }

        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(144.dp)) {
                val strokeWidth = size.minDimension * 0.24f
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val gapDeg = if (clamped in 2f..98f) 4f else 0f
                val consumedSweep = ((clamped / 100f) * 360f - gapDeg).coerceAtLeast(0f)
                val remainingSweep = (360f - (clamped / 100f) * 360f - gapDeg).coerceAtLeast(0f)

                drawArc(
                    color = surfaceBg,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth),
                )

                if (remainingSweep > 0.5f) {
                    val splitSweep = if (remainingSweep > 38f) remainingSweep * 0.65f else remainingSweep
                    drawArc(
                        color = remainingColor,
                        startAngle = -90f + (clamped / 100f) * 360f + gapDeg / 2f,
                        sweepAngle = splitSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                    if (remainingSweep > 38f) {
                        drawArc(
                            color = Color(0xFF7CB846),
                            startAngle = -90f + (clamped / 100f) * 360f + gapDeg / 2f + splitSweep + 2f,
                            sweepAngle = (remainingSweep - splitSweep - 2f).coerceAtLeast(0f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                        )
                    }
                }

                if (consumedSweep > 0.5f) {
                    drawArc(
                        color = consumedColor,
                        startAngle = -90f + gapDeg / 2f,
                        sweepAngle = consumedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${clamped.toInt()}%",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isArabic) "مستهلك" else "Used",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LegendDotRow(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.size(13.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 7-day rounded emerald consumption bar chart matching the Product Detail mockup
 * with real Arabic/English weekday labels aligned to the trailing 7 calendar days.
 */
@Composable
fun SevenDayConsumptionBarChart(
    dailyTotals: List<Double>,
    isArabic: Boolean,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    val labels = remember(isArabic) {
        val arDays = arrayOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
        val enDays = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val cal = Calendar.getInstance()
        val list = MutableList(7) { "" }
        for (i in 6 downTo 0) {
            val idx = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
            list[i] = if (isArabic) arDays[idx] else enDays[idx]
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        list
    }
    val safeValues = if (dailyTotals.size == 7) dailyTotals else List(7) { 0.0 }
    val hasAny = safeValues.any { it > 0.0 }
    val maxVal = (safeValues.maxOrNull() ?: 0.0).coerceAtLeast(0.001)
    val barTop = ext.ctaStart
    val barBottom = ext.ctaEnd
    val trackColor = ext.metricTileBg

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .padding(horizontal = 4.dp)
        ) {
            val count = 7
            val slotW = size.width / count
            val barW = (slotW * 0.48f).coerceAtMost(24.dp.toPx())
            val radius = CornerRadius(8.dp.toPx(), 8.dp.toPx())

            // Subtle baseline
            drawLine(
                color = trackColor,
                start = Offset(0f, size.height - 1f),
                end = Offset(size.width, size.height - 1f),
                strokeWidth = 2f,
            )

            for (i in 0 until count) {
                val x = i * slotW + (slotW - barW) / 2f
                val v = safeValues[i].coerceAtLeast(0.0)
                if (hasAny && v > 0.0) {
                    val hFrac = (v / maxVal).toFloat().coerceIn(0.18f, 1f)
                    val bh = (size.height - 8f) * hFrac
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(barTop, barBottom),
                            startY = size.height - bh,
                            endY = size.height,
                        ),
                        topLeft = Offset(x, size.height - bh),
                        size = Size(barW, bh),
                        cornerRadius = radius,
                    )
                } else {
                    val stubH = 12.dp.toPx()
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, size.height - stubH),
                        size = Size(barW, stubH),
                        cornerRadius = radius,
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
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (idx == 6) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (idx == 6) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (safeValues[idx] > 0.0) {
                        Text(
                            text = MeasurementEngine.formatQuantity(safeValues[idx], 1),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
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
