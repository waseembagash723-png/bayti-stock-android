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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.ExpirationEngine
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.PackageState
import com.example.domain.model.ProductPackage
import com.example.domain.model.TransactionType
import com.example.ui.components.BaytiCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.components.SevenDayConsumptionBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryTint
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.DateFormats

@Composable
fun ProductDetailScreen(
    productId: String,
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onBack: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val summary = state.summaryFor(productId)

    var showConsumeDialog by remember { mutableStateOf(false) }
    var showWasteDialog by remember { mutableStateOf(false) }
    var targetPkgForConsume by remember { mutableStateOf<ProductPackage?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (summary == null) {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            EmptyStatePanel(
                icon = Icons.Rounded.Inventory2,
                title = if (isAr) "المنتج غير موجود" else "Product Not Found",
                body = if (isAr) "ربما تم حذف هذا المنتج من المخزون." else "This product may have been removed.",
                action = { Button(onClick = onBack) { Text(if (isAr) "عودة" else "Go Back") } },
            )
        }
        return
    }

    val p = summary.product
    val pred = summary.prediction
    val cat = state.allCategories.firstOrNull { it.id == p.categoryId }
    val tint = categoryTint(p.categoryId)
    val currency = CatalogDefaults.findCurrency(p.currency.ifBlank { state.activeCurrency }).symbol(isAr)
    val productTxs = remember(state.transactions, p.id) {
        state.transactions.filter { it.productId == p.id }.sortedByDescending { it.timestampEpochMs }.take(20)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Clean Deep Emerald Top Bar ("تفاصيل المنتج" — Mockup Phone #4)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("detail_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isAr) "رجوع" else "Back", tint = Color.White)
                }
                Text(
                    text = if (isAr) "تفاصيل المنتج" else "Product Details",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                )
                IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(48.dp).testTag("detail_delete_btn")) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = if (isAr) "حذف" else "Delete", tint = Color.White.copy(alpha = 0.90f))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // Crisp Pure-White Hero Product Stage + Floating Green Pencil FAB (Mockup Phone #4)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(174.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProductArtwork(
                            nameAr = p.nameAr,
                            nameEn = p.nameEn,
                            categoryId = p.categoryId,
                            iconKey = cat?.iconKey ?: "inventory",
                            contentDescription = p.displayName(isAr),
                            size = 156.dp,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .size(48.dp)
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(ext.ctaStart, ext.ctaEnd)))
                                .border(2.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                .clickable { showEditDialog = true }
                                .testTag("detail_edit_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = if (isAr) "تعديل" else "Edit", tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = p.displayName(isAr),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 27.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val metaLine = listOfNotNull(p.secondaryName(isAr), cat?.displayName(isAr), p.brand).joinToString(" • ")
                    if (metaLine.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Dual Soft-Gray Metric Cards + Full-Width Coverage Banner + Notes + 7-Day Bar Chart (Mockup Phone #4)
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            color = ext.metricTileBg,
                            border = BorderStroke(1.dp, ext.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (isAr) "الكمية الحالية" else "Current Stock",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isAr, state.customUnits),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 21.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            color = ext.metricTileBg,
                            border = BorderStroke(1.dp, ext.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (isAr) "الاستهلاك اليومي" else "Daily Rate",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (pred.dailyConsumption > 0.0) {
                                        MeasurementEngine.formatWithUnit(pred.dailyConsumption, p.unitCode, isAr, state.customUnits)
                                    } else if (isAr) "غير محدد" else "None",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 21.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Full-Width "يكفي لمدة XX يوم" Pill Card with Green Calendar Icon (Mockup Phone #4)
                    val isUrgent = pred.isOutOfStock || (pred.hasPrediction && (pred.remainingDays ?: 99.0) <= 3.0)
                    val bannerBg = when {
                        isUrgent -> ext.statusDangerBg
                        pred.isLowStock -> ext.statusWarnBg
                        else -> ext.metricTileBg
                    }
                    val bannerFg = when {
                        isUrgent -> ext.statusDanger
                        pred.isLowStock -> ext.statusWarn
                        pred.hasPrediction -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = bannerBg,
                        border = BorderStroke(1.dp, ext.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = bannerFg, modifier = Modifier.size(32.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (isAr) "يكفي لمدة" else "Lasts For",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val daysDisplay = when {
                                    pred.isOutOfStock -> if (isAr) "نفد المخزون" else "Out of Stock"
                                    pred.hasPrediction -> {
                                        val d = pred.remainingDays ?: 0.0
                                        val dStr = if (d < 10.0) MeasurementEngine.formatQuantity(d, 1) else d.toInt().toString()
                                        if (isAr) "$dStr يوم" else "$dStr days"
                                    }
                                    else -> if (isAr) "أضف معدل الاستهلاك" else "Set daily rate"
                                }
                                Text(
                                    text = daysDisplay,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
                                    color = bannerFg,
                                )
                                if (pred.hasPrediction) {
                                    Text(
                                        text = if (isAr) "النفاد: ${DateFormats.shortDate(pred.expectedDepletionEpochMs, true)} • اشترِ قبل: ${DateFormats.shortDate(pred.recommendedPurchaseEpochMs, true)}"
                                        else "Depletes: ${DateFormats.shortDate(pred.expectedDepletionEpochMs, false)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.size(32.dp))
                        }
                    }

                    // Notes block matching Phone #4
                    if (!p.notes.isNullOrBlank() || p.lastPurchasePrice > 0.0 || !p.barcode.isNullOrBlank()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (isAr) "ملاحظات" else "Notes",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (!p.notes.isNullOrBlank()) {
                                Text(p.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val extraMeta = buildList {
                                if (p.lastPurchasePrice > 0.0) add(if (isAr) "آخر سعر: ${MeasurementEngine.formatQuantity(p.lastPurchasePrice, 2)} $currency" else "Last price: ${MeasurementEngine.formatQuantity(p.lastPurchasePrice, 2)} $currency")
                                if (!p.barcode.isNullOrBlank()) add(if (isAr) "الباركود: ${p.barcode}" else "Barcode: ${p.barcode}")
                            }.joinToString("  •  ")
                            if (extraMeta.isNotBlank()) {
                                Text(extraMeta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // 7-Day Rounded Emerald Consumption Bar Chart ("معدل الاستهلاك" — Mockup Phone #4)
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isAr) "معدل الاستهلاك" else "Consumption Rate",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            )
                            SevenDayConsumptionBarChart(dailyTotals = summary.last7DaysDailyTotals, isArabic = isAr)
                        }
                    }

                    if (pred.hasHighVariance) {
                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = ext.statusWarnBg) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.statusWarn, modifier = Modifier.size(18.dp))
                                Text(
                                    if (isAr) "نمط استهلاك هذا المنتج متقلب، التوقع تقريبي." else "Consumption varies noticeably; prediction is approximate.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.statusWarn,
                                )
                            }
                        }
                    }

                    // Action Buttons (Consume, Add Stock, Move, Waste, Shopping)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showConsumeDialog = true },
                            modifier = Modifier.weight(1f).height(50.dp).testTag("detail_consume_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "استهلاك" else "Consume")
                        }
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.weight(1f).height(50.dp).testTag("detail_add_stock_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.vibrantAccent),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "إضافة كمية" else "Add Stock")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showMoveDialog = true }, modifier = Modifier.weight(1f).height(48.dp).testTag("detail_move_btn"), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "نقل مكان" else "Move", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = { showWasteDialog = true }, modifier = Modifier.weight(1f).height(48.dp).testTag("detail_waste_btn"), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp), tint = ext.statusDanger)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isAr) "هدر/تلف" else "Waste", color = ext.statusDanger, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.addShoppingItem(
                                    nameAr = p.nameAr,
                                    nameEn = p.nameEn,
                                    quantity = p.defaultPackageSize.takeIf { it > 0.0 } ?: 1.0,
                                    unitCode = p.unitCode,
                                    productId = p.id,
                                    estimatedPrice = p.lastPurchasePrice,
                                )
                            },
                            modifier = Modifier.height(48.dp).testTag("detail_add_shopping_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.ShoppingCart, contentDescription = if (isAr) "إضافة للمشتريات" else "Add to shopping", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Forecast & Calculation Mode
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = if (isAr) "توقعات الاستهلاك" else "Forecast & Mode")
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                RateMetricCell(if (isAr) "أسبوعي" else "Weekly", pred.weeklyConsumption, p.unitCode, isAr, state)
                                RateMetricCell(if (isAr) "شهري" else "Monthly", pred.monthlyConsumption, p.unitCode, isAr, state)
                                RateMetricCell(if (isAr) "سنوي" else "Yearly", pred.yearlyConsumption, p.unitCode, isAr, state)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ConsumptionMode.entries) { m ->
                                    FilterChip(
                                        selected = p.consumptionMode == m,
                                        onClick = {
                                            viewModel.updateProduct(
                                                p, p.nameAr, p.nameEn, p.categoryId, p.defaultLocationId,
                                                p.estimatedDailyRate, p.safetyMarginDays, m, p.historyPeriodDays,
                                                p.notes, p.nearestExpirationMs, p.brand, p.barcode,
                                            )
                                        },
                                        label = { Text(m.displayName(isAr)) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.White),
                                    )
                                }
                            }
                            if (p.consumptionMode == ConsumptionMode.AUTO_HISTORY) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(7, 30, 90).forEach { days ->
                                        FilterChip(
                                            selected = p.historyPeriodDays == days,
                                            onClick = {
                                                viewModel.updateProduct(
                                                    p, p.nameAr, p.nameEn, p.categoryId, p.defaultLocationId,
                                                    p.estimatedDailyRate, p.safetyMarginDays, p.consumptionMode, days,
                                                    p.notes, p.nearestExpirationMs, p.brand, p.barcode,
                                                )
                                            },
                                            label = { Text(if (isAr) "$days يوم" else "${days}d") },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Storage Locations
            if (summary.quantityByLocation.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = if (isAr) "أماكن التخزين" else "Storage Locations")
                        BaytiCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                summary.quantityByLocation.forEach { (locId, qty) ->
                                    val locName = state.allLocations.firstOrNull { it.id == locId }?.displayName(isAr) ?: locId
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.Place, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                            Text(locName, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text(MeasurementEngine.formatWithUnit(qty, p.unitCode, isAr, state.customUnits), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Packages
            if (summary.packages.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = if (isAr) "العبوات (${summary.packages.size})" else "Packages (${summary.packages.size})")
                        summary.packages.forEach { pkg ->
                            val locName = state.allLocations.firstOrNull { it.id == pkg.locationId }?.displayName(isAr) ?: pkg.locationId
                            val (stColor, stBg) = when (pkg.state) {
                                PackageState.UNOPENED -> ext.statusOk to ext.statusOkBg
                                PackageState.OPENED -> ext.statusWarn to ext.statusWarnBg
                                PackageState.EMPTY -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
                            }
                            BaytiCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(pkg.label, style = MaterialTheme.typography.titleSmall)
                                            StatusPill(pkg.state.displayName(isAr), stColor, stBg)
                                        }
                                        Text(
                                            "${MeasurementEngine.formatQuantity(pkg.remainingQuantity)} / ${MeasurementEngine.formatWithUnit(pkg.totalQuantity, pkg.unitCode, isAr, state.customUnits)} • $locName",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (pkg.state != PackageState.EMPTY) {
                                        Row {
                                            IconButton(onClick = { viewModel.togglePackageOpened(pkg) }) {
                                                Icon(Icons.Rounded.LockOpen, contentDescription = "Toggle open", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(onClick = { targetPkgForConsume = pkg }) {
                                                Icon(Icons.Rounded.Remove, contentDescription = "Consume from package", tint = ext.statusDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Batches & Expiry
            if (summary.batches.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = if (isAr) "الدفعات وتواريخ الصلاحية" else "Batches & Expiry")
                        summary.batches.forEach { b ->
                            val bucket = ExpirationEngine.classify(b.expirationEpochMs)
                            val (fg, bg) = when {
                                bucket.isUrgent() -> ext.statusDanger to ext.statusDangerBg
                                bucket.isWarning() -> ext.statusWarn to ext.statusWarnBg
                                else -> ext.statusOk to ext.statusOkBg
                            }
                            BaytiCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(MeasurementEngine.formatWithUnit(b.remainingQuantity, b.unitCode, isAr, state.customUnits), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${if (isAr) "الانتهاء: " else "Expires: "}${DateFormats.shortDate(b.expirationEpochMs, isAr)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusPill(bucket.display(isAr), fg, bg)
                                }
                            }
                        }
                    }
                }
            }

            // Activity History
            if (productTxs.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = if (isAr) "سجل العمليات" else "Activity History")
                        productTxs.forEach { tx ->
                            val isOut = tx.type == TransactionType.CONSUME || tx.type == TransactionType.WASTE
                            val sign = if (isOut) "-" else if (tx.type == TransactionType.ADD || tx.type == TransactionType.PURCHASE) "+" else ""
                            val color = when (tx.type) {
                                TransactionType.ADD, TransactionType.PURCHASE -> ext.statusOk
                                TransactionType.CONSUME -> ext.statusWarn
                                TransactionType.WASTE -> ext.statusDanger
                                else -> ext.statusInfo
                            }
                            BaytiCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
                                        Column {
                                            Text("${tx.type.displayName(isAr)}${tx.note?.let { " • $it" }.orEmpty()}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${tx.actorName} • ${DateFormats.shortDateTime(tx.timestampEpochMs, isAr)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text("$sign${MeasurementEngine.formatWithUnit(tx.quantity, tx.unitCode, isAr, state.customUnits)}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConsumeDialog) {
        ConsumeProductDialog(summary, state, asWaste = false, onDismiss = { showConsumeDialog = false }) { qty, unit, note ->
            showConsumeDialog = false
            viewModel.consumeProduct(p.id, qty, unit, note, asWaste = false)
        }
    }
    targetPkgForConsume?.let { pkg ->
        ConsumeProductDialog(summary, state, asWaste = false, targetPackage = pkg, onDismiss = { targetPkgForConsume = null }) { qty, unit, note ->
            targetPkgForConsume = null
            viewModel.consumeProduct(p.id, qty, unit, note, asWaste = false, targetPackageId = pkg.id)
        }
    }
    if (showWasteDialog) {
        ConsumeProductDialog(summary, state, asWaste = true, onDismiss = { showWasteDialog = false }) { qty, unit, note ->
            showWasteDialog = false
            viewModel.consumeProduct(p.id, qty, unit, note, asWaste = true)
        }
    }
    if (showAddDialog) {
        AddStockDialog(summary, state, onDismiss = { showAddDialog = false }) { qty, unit, pkgCount, loc, expMs, price, note ->
            showAddDialog = false
            viewModel.addStockToProduct(p.id, qty, unit, pkgCount, loc, expMs, price, note)
        }
    }
    if (showMoveDialog) {
        MoveLocationDialog(summary, state, onDismiss = { showMoveDialog = false }) { from, to, qty ->
            showMoveDialog = false
            viewModel.moveProduct(p.id, from, to, qty)
        }
    }
    if (showEditDialog) {
        EditProductDialog(p, state, onDismiss = { showEditDialog = false }) { nAr, nEn, cId, lId, rate, safety, m, hDays, notes, expMs, brand, barcode ->
            showEditDialog = false
            viewModel.updateProduct(p, nAr, nEn, cId, lId, rate, safety, m, hDays, notes, expMs, brand, barcode)
        }
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isAr) "حذف المنتج؟" else "Delete Product?") },
            text = { Text(if (isAr) "هل أنت متأكد من حذف \"${p.displayName(true)}\" وجميع عبواته ودفعاته؟" else "Delete \"${p.displayName(false)}\" and all packages?") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; viewModel.deleteProduct(p.id, onDeleted = onBack) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(if (isAr) "حذف" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(if (isAr) "إلغاء" else "Cancel") } },
        )
    }
}

@Composable
private fun RateMetricCell(label: String, value: Double, unitCode: String, isArabic: Boolean, state: BaytiUiState) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = if (value > 0.0) MeasurementEngine.formatWithUnit(value, unitCode, isArabic, state.customUnits) else "—",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
