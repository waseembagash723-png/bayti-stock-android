package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.ReportPeriod
import com.example.ui.components.BaytiCard
import com.example.ui.components.ConsumptionDonutChart
import com.example.ui.components.EmeraldGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryTint
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.ReportExporter

@Composable
fun ReportsScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current
    val currency = CatalogDefaults.findCurrency(state.activeCurrency).symbol(isAr)
    val report = remember(state.selectedReportPeriod, state.summaries, state.transactions, state.customUnits) {
        state.periodReport(state.selectedReportPeriod)
    }
    val hhName = state.activeHousehold?.name ?: (if (isAr) "بيتي" else "Bayti")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Clean pure airy top header + segmented emerald pill tabs (mockup Phone #6)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (isAr) "التقارير والإحصائيات" else "Reports & Stats",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 25.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReportPeriod.entries.forEach { period ->
                    val selected = state.selectedReportPeriod == period
                    val shape = RoundedCornerShape(50)
                    val pillModifier = if (selected) {
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .shadow(
                                elevation = 4.dp,
                                shape = shape,
                                ambientColor = ext.ctaEnd.copy(alpha = 0.45f),
                                spotColor = ext.ctaEnd.copy(alpha = 0.5f),
                            )
                            .clip(shape)
                            .background(Brush.verticalGradient(listOf(ext.ctaStart, ext.ctaEnd)))
                            .clickable { viewModel.selectReportPeriod(period) }
                            .testTag("report_period_${period.name.lowercase()}")
                    } else {
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, ext.cardBorder, shape)
                            .clickable { viewModel.selectReportPeriod(period) }
                            .testTag("report_period_${period.name.lowercase()}")
                    }
                    Box(
                        modifier = pillModifier.padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = periodPillLabel(period, isAr),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 13.sp,
                            ),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Card 1: Consumption Ratio Donut Chart (mockup Phone #6 primary card)
            item {
                BaytiCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    cornerRadius = 22.dp,
                    elevation = 3.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (isAr) "نسبة الاستهلاك" else "Consumption Ratio",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ConsumptionDonutChart(
                            consumedPercent = report.consumedSharePercent,
                            isArabic = isAr,
                        )
                    }
                }
            }

            // Card 2: Top Consumed Products with sleek horizontal emerald bars (mockup Phone #6)
            item {
                BaytiCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    cornerRadius = 22.dp,
                    elevation = 3.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = if (isAr) "أهم الأصناف استهلاكاً" else "Top Consumed Items",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (report.topConsumed.isEmpty()) {
                            Text(
                                text = if (isAr) {
                                    "لا توجد عمليات استهلاك مسجلة في هذه الفترة بعد."
                                } else {
                                    "No consumption logged during this period yet."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            report.topConsumed.take(6).forEach { row ->
                                val pct = (row.shareFraction.coerceIn(0f, 1f) * 100).toInt()
                                val barFraction = row.shareFraction.coerceIn(0.06f, 1f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = if (isAr) row.nameAr.ifBlank { row.nameEn } else row.nameEn.ifBlank { row.nameAr },
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(0.28f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(0.54f)
                                            .height(13.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(ext.metricTileBg),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(barFraction)
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(ext.ctaStart, ext.ctaEnd)
                                                    )
                                                ),
                                        )
                                    }
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.width(42.dp),
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Below the fold: Real Budget KPI 2x2 grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(title = if (isAr) "ملخص الميزانية" else "Budget Summary")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BudgetKpiCard(
                            label = if (isAr) "إجمالي الإنفاق" else "Total Spent",
                            value = "${MeasurementEngine.formatQuantity(report.totalSpent, 2)} $currency",
                            sub = if (isAr) "${report.purchaseCount} عملية شراء" else "${report.purchaseCount} purchases",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        BudgetKpiCard(
                            label = if (isAr) "متوسط الشراء" else "Avg Purchase",
                            value = "${MeasurementEngine.formatQuantity(report.averagePurchaseCost, 2)} $currency",
                            sub = if (isAr) "تقدير شهري: ${MeasurementEngine.formatQuantity(report.estimatedMonthlyCost, 0)}"
                            else "Est/mo: ${MeasurementEngine.formatQuantity(report.estimatedMonthlyCost, 0)}",
                            color = ext.vibrantAccent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BudgetKpiCard(
                            label = if (isAr) "عمليات الاستهلاك" else "Consumptions",
                            value = report.consumptionEvents.toString(),
                            sub = report.period.display(isAr),
                            color = ext.gold,
                            modifier = Modifier.weight(1f),
                        )
                        BudgetKpiCard(
                            label = if (isAr) "الهدر والتلف" else "Waste",
                            value = "${MeasurementEngine.formatQuantity(report.wasteValue, 2)} $currency",
                            sub = if (isAr) "${report.wasteEvents} سجل هدر" else "${report.wasteEvents} wasted items",
                            color = ext.statusDanger,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Spending by Category
            if (report.spendByCategory.isNotEmpty()) {
                item {
                    BaytiCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp),
                        cornerRadius = 22.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (isAr) "الإنفاق حسب الفئة" else "Spending by Category",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            )
                            report.spendByCategory.take(6).forEach { row ->
                                val catName = state.allCategories
                                    .firstOrNull { it.id == row.categoryId }
                                    ?.displayName(isAr) ?: row.categoryId
                                val tint = categoryTint(row.categoryId)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = catName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "${MeasurementEngine.formatQuantity(row.amount, 2)} $currency",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(ext.metricTileBg),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(row.shareFraction.coerceIn(0.05f, 1f))
                                                .clip(RoundedCornerShape(50))
                                                .background(tint),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Expiration Buckets Summary
            item {
                BaytiCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    cornerRadius = 22.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (isAr) "تقرير صلاحية الدفعات" else "Expiration Status Report",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ExpiryCountCell(if (isAr) "منتهي" else "Expired", report.expiredCount, ext.statusDanger)
                            ExpiryCountCell(if (isAr) "اليوم" else "Today", report.expiresTodayCount, ext.statusDanger)
                            ExpiryCountCell(if (isAr) "≤3 أيام" else "≤3d", report.expires3DaysCount, ext.statusDanger)
                            ExpiryCountCell(if (isAr) "≤7 أيام" else "≤7d", report.expires7DaysCount, ext.statusWarn)
                            ExpiryCountCell(if (isAr) "≤30 يوم" else "≤30d", report.expires30DaysCount, ext.statusInfo)
                        }
                    }
                }
            }

            // Real File Export (PDF, CSV, JSON via FileProvider)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(title = if (isAr) "تصدير ومشاركة التقارير" else "Export & Share Reports")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EmeraldGradientButton(
                            onClick = {
                                ReportExporter.sharePdfReport(
                                    context, hhName, state.summaries, report, state.activeCurrency, state.customUnits, isAr
                                ).onFailure { viewModel.showMessage(it.localizedMessage ?: "PDF export failed") }
                            },
                            cornerRadius = 16.dp,
                            height = 48.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_pdf_btn"),
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("PDF", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.shareCsvReport(
                                    context, hhName, state.summaries, state.allCategories, state.allLocations, state.customUnits, isAr
                                ).onFailure { viewModel.showMessage(it.localizedMessage ?: "CSV export failed") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_csv_btn"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("CSV", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.shareJsonBackup(context, hhName, state.summaries)
                                    .onFailure { viewModel.showMessage(it.localizedMessage ?: "JSON export failed") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_json_btn"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("JSON", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun periodPillLabel(period: ReportPeriod, isArabic: Boolean): String = when (period.name) {
    "DAILY" -> if (isArabic) "اليوم" else "Today"
    "WEEKLY" -> if (isArabic) "هذا الأسبوع" else "This Week"
    "MONTHLY" -> if (isArabic) "هذا الشهر" else "This Month"
    "YEARLY" -> if (isArabic) "هذا العام" else "This Year"
    else -> period.display(isArabic)
}

@Composable
private fun BudgetKpiCard(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    BaytiCard(modifier = modifier, cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExpiryCountCell(label: String, count: Int, color: Color) {
    val active = count > 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (active) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (active) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
