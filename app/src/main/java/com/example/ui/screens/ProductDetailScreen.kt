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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ExpirationEngine
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.PackageState
import com.example.domain.model.ProductPackage
import com.example.domain.model.TransactionType
import com.example.ui.components.BaytiCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SevenDayConsumptionBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryIcon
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
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        // Deep Emerald Top Bar
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Text(
                            text = if (isAr) "تفاصيل المنتج" else "Product Details",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Row {
                            IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("detail_edit_btn")) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = Color.White)
                            }
                            IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("detail_delete_btn")) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ext.goldBright)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            categoryIcon(cat?.iconKey ?: "inventory"),
                            contentDescription = cat?.displayName(isAr),
                            tint = ext.goldBright,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = p.displayName(isAr),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val secondary = p.secondaryName(isAr)
                    val metaLine = listOfNotNull(secondary, cat?.displayName(isAr), p.brand).joinToString(" • ")
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        // Hero Quantity + Daily Rate + Coverage Banner (matching mockup)
        item {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BaytiCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                if (isAr) "الكمية الحالية" else "Current Stock",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isAr, state.customUnits),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (isAr) "${summary.packages.count { it.state != PackageState.EMPTY }} عبوة نشطة"
                                else "${summary.packages.count { it.state != PackageState.EMPTY }} active pkgs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    BaytiCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                if (isAr) "الاستهلاك اليومي" else "Daily Rate",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (pred.dailyConsumption > 0.0) {
                                    MeasurementEngine.formatWithUnit(pred.dailyConsumption, p.unitCode, isAr, state.customUnits)
                                } else if (isAr) "غير محدد" else "None",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = pred.rateSource.display(isAr),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Remaining Days Highlight Banner
                val bannerBg = when {
                    pred.isOutOfStock -> ext.statusDangerBg
                    pred.hasPrediction && (pred.remainingDays ?: 99.0) <= 3.0 -> ext.statusDangerBg
                    pred.isLowStock -> ext.statusWarnBg
                    pred.hasPrediction -> ext.statusOkBg
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val bannerFg = when {
                    pred.isOutOfStock -> ext.statusDanger
                    pred.hasPrediction && (pred.remainingDays ?: 99.0) <= 3.0 -> ext.statusDanger
                    pred.isLowStock -> ext.statusWarn
                    pred.hasPrediction -> ext.statusOk
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = bannerBg,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = bannerFg, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pred.summarySentence(p.displayName(isAr), isAr),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = bannerFg,
                            )
                            if (pred.hasPrediction) {
                                Text(
                                    text = if (isAr) "النفاد المتوقع: ${DateFormats.shortDate(pred.expectedDepletionEpochMs, true)}  •  الشراء الموصى به: ${DateFormats.shortDate(pred.recommendedPurchaseEpochMs, true)}"
                                    else "Depletes: ${DateFormats.shortDate(pred.expectedDepletionEpochMs, false)}  •  Buy by: ${DateFormats.shortDate(pred.recommendedPurchaseEpochMs, false)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerFg.copy(alpha = 0.88f),
                                )
                            }
                        }
                    }
                }

                if (pred.hasHighVariance) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.statusWarnBg,
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.statusWarn, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isAr) "تنبيه: نمط استهلاك هذا المنتج متقلب، التوقع تقريبي."
                                else "Notice: Consumption varies noticeably; prediction is approximate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.statusWarn,
                            )
                        }
                    }
                }

                // Primary Action Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showConsumeDialog = true },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("detail_consume_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "استهلاك" else "Consume")
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("detail_add_stock_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.vibrantAccent),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "إضافة كمية" else "Add Stock")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showMoveDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_move_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isAr) "نقل مكان" else "Move", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showWasteDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_waste_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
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

        // Consumption Engine Breakdown & Mode Selector
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(title = if (isAr) "توقعات ومعدل الاستهلاك" else "Consumption Forecast")
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            RateMetricCell(if (isAr) "أسبوعي" else "Weekly", pred.weeklyConsumption, p.unitCode, isAr, state)
                            RateMetricCell(if (isAr) "شهري" else "Monthly", pred.monthlyConsumption, p.unitCode, isAr, state)
                            RateMetricCell(if (isAr) "سنوي" else "Yearly", pred.yearlyConsumption, p.unitCode, isAr, state)
                        }
                        Text(
                            text = if (isAr) "وضع الحساب" else "Calculation Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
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

                        Text(
                            text = if (isAr) "معدل الاستهلاك (آخر 7 أيام)" else "Consumption (Last 7 Days)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        SevenDayConsumptionBarChart(dailyTotals = summary.last7DaysDailyTotals, isArabic = isAr)
                    }
                }
            }
        }

        // Storage Locations Breakdown
        if (summary.quantityByLocation.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = if (isAr) "التوزيع حسب أماكن التخزين" else "Storage Locations")
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            summary.quantityByLocation.forEach { (locId, qty) ->
                                val locName = state.allLocations.firstOrNull { it.id == locId }?.displayName(isAr) ?: locId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Place, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                        Text(locName, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text(
                                        MeasurementEngine.formatWithUnit(qty, p.unitCode, isAr, state.customUnits),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Packages Management List
        if (summary.packages.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = if (isAr) "العبوات (${summary.packages.size})" else "Packages (${summary.packages.size})")
                    summary.packages.forEach { pkg ->
                        val locName = state.allLocations.firstOrNull { it.id == pkg.locationId }?.displayName(isAr) ?: pkg.locationId
                        val (stColor, stBg) = when (pkg.state) {
                            PackageState.UNOPENED -> ext.statusOk to ext.statusOkBg
                            PackageState.OPENED -> ext.statusWarn to ext.statusWarnBg
                            PackageState.EMPTY -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
                        }
                        BaytiCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(pkg.label, style = MaterialTheme.typography.titleSmall)
                                        StatusPill(pkg.state.displayName(isAr), stColor, stBg)
                                    }
                                    Text(
                                        text = "${MeasurementEngine.formatQuantity(pkg.remainingQuantity)} / ${MeasurementEngine.formatWithUnit(pkg.totalQuantity, pkg.unitCode, isAr, state.customUnits)} • $locName",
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

        // Batches & Expiration Dates
        if (summary.batches.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionHeader(title = if (isAr) "الدفعات وتواريخ الصلاحية" else "Batches & Expiry")
                    summary.batches.forEach { b ->
                        val bucket = ExpirationEngine.classify(b.expirationEpochMs)
                        val (fg, bg) = when {
                            bucket.isUrgent() -> ext.statusDanger to ext.statusDangerBg
                            bucket.isWarning() -> ext.statusWarn to ext.statusWarnBg
                            else -> ext.statusOk to ext.statusOkBg
                        }
                        BaytiCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = MeasurementEngine.formatWithUnit(b.remainingQuantity, b.unitCode, isAr, state.customUnits),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = buildString {
                                            append(if (isAr) "الانتهاء: " else "Expires: ")
                                            append(DateFormats.shortDate(b.expirationEpochMs, isAr))
                                            if (b.purchasePrice > 0.0) {
                                                append(" • ${MeasurementEngine.formatQuantity(b.purchasePrice, 2)} $currency")
                                            }
                                        },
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

        // Notes & Barcode metadata
        if (!p.notes.isNullOrBlank() || !p.barcode.isNullOrBlank() || p.lastPurchasePrice > 0.0) {
            item {
                BaytiCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (p.lastPurchasePrice > 0.0) {
                            Text(
                                text = if (isAr) "آخر سعر شراء: ${MeasurementEngine.formatQuantity(p.lastPurchasePrice, 2)} $currency"
                                else "Last purchase price: ${MeasurementEngine.formatQuantity(p.lastPurchasePrice, 2)} $currency",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (!p.barcode.isNullOrBlank()) {
                            Text(
                                text = if (isAr) "الباركود: ${p.barcode}" else "Barcode: ${p.barcode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!p.notes.isNullOrBlank()) {
                            Text(
                                text = if (isAr) "ملاحظات: ${p.notes}" else "Notes: ${p.notes}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }

        // Transaction History
        if (productTxs.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
                                    Column {
                                        Text(
                                            text = "${tx.type.displayName(isAr)}${tx.note?.let { " • $it" }.orEmpty()}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${tx.actorName} • ${DateFormats.shortDateTime(tx.timestampEpochMs, isAr)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = "$sign${MeasurementEngine.formatWithUnit(tx.quantity, tx.unitCode, isAr, state.customUnits)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = color,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConsumeDialog) {
        ConsumeProductDialog(
            summary = summary,
            state = state,
            asWaste = false,
            onDismiss = { showConsumeDialog = false },
            onConfirm = { qty, unit, note ->
                showConsumeDialog = false
                viewModel.consumeProduct(p.id, qty, unit, note, asWaste = false)
            },
        )
    }

    targetPkgForConsume?.let { pkg ->
        ConsumeProductDialog(
            summary = summary,
            state = state,
            asWaste = false,
            targetPackage = pkg,
            onDismiss = { targetPkgForConsume = null },
            onConfirm = { qty, unit, note ->
                targetPkgForConsume = null
                viewModel.consumeProduct(p.id, qty, unit, note, asWaste = false, targetPackageId = pkg.id)
            },
        )
    }

    if (showWasteDialog) {
        ConsumeProductDialog(
            summary = summary,
            state = state,
            asWaste = true,
            onDismiss = { showWasteDialog = false },
            onConfirm = { qty, unit, note ->
                showWasteDialog = false
                viewModel.consumeProduct(p.id, qty, unit, note, asWaste = true)
            },
        )
    }

    if (showAddDialog) {
        AddStockDialog(
            summary = summary,
            state = state,
            onDismiss = { showAddDialog = false },
            onConfirm = { qty, unit, pkgCount, loc, expMs, price, note ->
                showAddDialog = false
                viewModel.addStockToProduct(p.id, qty, unit, pkgCount, loc, expMs, price, note)
            },
        )
    }

    if (showMoveDialog) {
        MoveLocationDialog(
            summary = summary,
            state = state,
            onDismiss = { showMoveDialog = false },
            onConfirm = { from, to, qty ->
                showMoveDialog = false
                viewModel.moveProduct(p.id, from, to, qty)
            },
        )
    }

    if (showEditDialog) {
        EditProductDialog(
            product = p,
            state = state,
            onDismiss = { showEditDialog = false },
            onConfirm = { nAr, nEn, cId, lId, rate, safety, m, hDays, notes, expMs, brand, barcode ->
                showEditDialog = false
                viewModel.updateProduct(p, nAr, nEn, cId, lId, rate, safety, m, hDays, notes, expMs, brand, barcode)
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isAr) "حذف المنتج؟" else "Delete Product?") },
            text = {
                Text(
                    if (isAr) "هل أنت متأكد من حذف \"${p.displayName(true)}\" وجميع عبواته ودفعاته؟"
                    else "Delete \"${p.displayName(false)}\" and all its packages and batches?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteProduct(p.id, onDeleted = onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(if (isAr) "حذف" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(if (isAr) "إلغاء" else "Cancel") }
            },
        )
    }
}

@Composable
private fun RateMetricCell(
    label: String,
    value: Double,
    unitCode: String,
    isArabic: Boolean,
    state: BaytiUiState,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = if (value > 0.0) MeasurementEngine.formatWithUnit(value, unitCode, isArabic, state.customUnits) else "—",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
