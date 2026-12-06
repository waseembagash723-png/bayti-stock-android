package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.ReportPeriod
import com.example.ui.components.BaytiCard
import com.example.ui.components.ConsumptionDonutChart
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
    val hhName = state.activeHousehold?.name ?: "Bayti"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Curved Emerald Header + Period Switcher (mockup aligned)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAr) "التقارير والإحصائيات والميزانية" else "Reports & Home Budget",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportPeriod.entries.forEach { p ->
                        val selected = state.selectedReportPeriod == p
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectReportPeriod(p) },
                            label = { Text(p.display(isAr), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.weight(1f).testTag("report_period_${p.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                labelColor = Color.White,
                                selectedContainerColor = Color.White,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            border = null,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Budget KPI grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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

            // Consumption Ratio Donut Chart
            item {
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isAr) "نسبة الاستهلاك مقابل المتبقي" else "Consumption vs Remaining",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        ConsumptionDonutChart(consumedPercent = report.consumedSharePercent, isArabic = isAr)
                    }
                }
            }

            // Top Consumed Products
            item {
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAr) "أهم الأصناف استهلاكاً" else "Top Consumed Products",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        if (report.topConsumed.isEmpty()) {
                            Text(
                                text = if (isAr) "لا توجد عمليات استهلاك مسجلة في هذه الفترة."
                                else "No consumption logged during this period.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            report.topConsumed.take(6).forEach { row ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (isAr) row.nameAr.ifBlank { row.nameEn } else row.nameEn.ifBlank { row.nameAr },
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${MeasurementEngine.formatWithUnit(row.totalConsumed, row.unitCode, isAr, state.customUnits)} (${(row.shareFraction * 100).toInt()}%)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { row.shareFraction.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                                        color = ext.vibrantAccent,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Spending by Category
            if (report.spendByCategory.isNotEmpty()) {
                item {
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isAr) "الإنفاق حسب الفئة" else "Spending by Category",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            report.spendByCategory.take(6).forEach { row ->
                                val catName = state.allCategories.firstOrNull { it.id == row.categoryId }?.displayName(isAr) ?: row.categoryId
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(catName, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${MeasurementEngine.formatQuantity(row.amount, 2)} $currency",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { row.shareFraction.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                        color = categoryTint(row.categoryId),
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expiration Buckets Summary
            item {
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAr) "تقرير صلاحية الدفعات" else "Expiration Status Report",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = if (isAr) "تصدير ومشاركة التقارير" else "Export & Share Reports")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                ReportExporter.sharePdfReport(
                                    context, hhName, state.summaries, report, state.activeCurrency, state.customUnits, isAr
                                ).onFailure { viewModel.showMessage(it.localizedMessage ?: "PDF export failed") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.shareCsvReport(
                                    context, hhName, state.summaries, state.allCategories, state.allLocations, state.customUnits, isAr
                                ).onFailure { viewModel.showMessage(it.localizedMessage ?: "CSV export failed") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_csv_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.shareJsonBackup(context, hhName, state.summaries)
                                    .onFailure { viewModel.showMessage(it.localizedMessage ?: "JSON export failed") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetKpiCard(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    BaytiCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ExpiryCountCell(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (count > 0) color else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
