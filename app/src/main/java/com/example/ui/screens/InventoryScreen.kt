package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.ProductSummary
import com.example.ui.components.DepletionPill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductArtwork
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState

private enum class StockStatusFilter(val ar: String, val en: String) {
    ALL("الكل", "All"),
    LOW("منخفض", "Low Stock"),
    EXPIRING("قرب انتهاؤه", "Expiring"),
    EXPIRED("منتهي", "Expired"),
    EMPTY("نفد", "Empty"),
}

private enum class InventorySort(val ar: String, val en: String) {
    DEPLETION("الأقرب للنفاد", "Soonest Depletion"),
    EXPIRY("الأقرب لانتهاء الصلاحية", "Soonest Expiry"),
    NAME("الاسم أبجدياً", "Name (A–Z)"),
    QTY_DESC("الأكبر كمية", "Largest Quantity"),
    RECENT("الأحدث تحديثاً", "Recently Updated"),
}

@Composable
fun InventoryScreen(
    state: BaytiUiState,
    initialCategoryId: String? = null,
    onOpenProduct: (String) -> Unit,
    onOpenAdd: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var selectedLocation by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf(StockStatusFilter.ALL) }
    var sortBy by remember { mutableStateOf(InventorySort.DEPLETION) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filtered = remember(state.summaries, query, selectedCategory, selectedLocation, statusFilter, sortBy, isAr) {
        val q = query.trim().lowercase()
        state.summaries.filter { s ->
            val p = s.product
            val matchesQ = q.isBlank() ||
                p.nameAr.lowercase().contains(q) ||
                p.nameEn.lowercase().contains(q) ||
                (p.brand?.lowercase()?.contains(q) == true) ||
                (p.barcode?.contains(q) == true)
            val matchesCat = selectedCategory == null || p.categoryId == selectedCategory
            val matchesLoc = selectedLocation == null ||
                p.defaultLocationId == selectedLocation ||
                (s.quantityByLocation[selectedLocation] ?: 0.0) > 0.0
            val matchesStatus = when (statusFilter) {
                StockStatusFilter.ALL -> true
                StockStatusFilter.LOW -> s.prediction.isLowStock && !s.prediction.isOutOfStock
                StockStatusFilter.EXPIRING -> s.nearestExpiryBucket in setOf(
                    ExpirationBucket.EXPIRES_TODAY,
                    ExpirationBucket.WITHIN_3_DAYS,
                    ExpirationBucket.WITHIN_7_DAYS,
                    ExpirationBucket.WITHIN_30_DAYS,
                )
                StockStatusFilter.EXPIRED -> s.nearestExpiryBucket == ExpirationBucket.EXPIRED
                StockStatusFilter.EMPTY -> s.prediction.isOutOfStock
            }
            matchesQ && matchesCat && matchesLoc && matchesStatus
        }.let { list ->
            when (sortBy) {
                InventorySort.DEPLETION -> list.sortedWith(
                    compareBy<ProductSummary> { !it.prediction.isOutOfStock }
                        .thenBy { it.prediction.remainingDays ?: Double.MAX_VALUE }
                        .thenBy { it.product.displayName(isAr) }
                )
                InventorySort.EXPIRY -> list.sortedBy { it.product.nearestExpirationMs ?: Long.MAX_VALUE }
                InventorySort.NAME -> list.sortedBy { it.product.displayName(isAr).lowercase() }
                InventorySort.QTY_DESC -> list.sortedByDescending { it.product.currentQuantity }
                InventorySort.RECENT -> list.sortedByDescending { it.product.updatedEpochMs }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart))),
    ) {
        // Deep Emerald Top Header ("قائمة المخزون" — Mockup Phone #7)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("inventory_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isAr) "رجوع" else "Back", tint = Color.White)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isAr) "قائمة المخزون" else "Inventory List",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                )
                if (state.summaries.isNotEmpty()) {
                    Text(
                        text = if (isAr) "${filtered.size} من ${state.summaries.size} صنف"
                        else "${filtered.size} of ${state.summaries.size} items",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.goldBright,
                    )
                }
            }

            Box {
                IconButton(onClick = { sortMenuExpanded = true }, modifier = Modifier.size(48.dp).testTag("inventory_sort_button")) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = if (isAr) "ترتيب" else "Sort", tint = Color.White)
                }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    InventorySort.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isAr) opt.ar else opt.en,
                                    fontWeight = if (opt == sortBy) FontWeight.Bold else FontWeight.Normal,
                                    color = if (opt == sortBy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = { sortBy = opt; sortMenuExpanded = false },
                        )
                    }
                }
            }
        }

        // Rounded Soft-White Sheet Canvas (Mockup Phone #7)
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pill Search Bar ("ابحث عن منتج...")
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                        .testTag("inventory_search_input"),
                    placeholder = {
                        Text(
                            if (isAr) "ابحث عن منتج..." else "Search for a product...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = ext.vibrantAccent,
                        unfocusedBorderColor = ext.cardBorder,
                    ),
                )

                // Compact Status + Category Filter Row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(StockStatusFilter.entries) { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text(if (isAr) st.ar else st.en) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                    if (selectedCategory != null) {
                        val catLabel = state.allCategories.firstOrNull { it.id == selectedCategory }?.displayName(isAr) ?: selectedCategory.orEmpty()
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { selectedCategory = null },
                                label = { Text("$catLabel ×") },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.vibrantAccent,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                }

                // Category Chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null && selectedLocation == null,
                            onClick = { selectedCategory = null; selectedLocation = null },
                            label = { Text(if (isAr) "كل الفئات" else "All Categories") },
                            shape = RoundedCornerShape(50),
                        )
                    }
                    items(state.allCategories, key = { "cat_${it.id}" }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.id,
                            onClick = { selectedCategory = if (selectedCategory == cat.id) null else cat.id },
                            label = { Text(cat.displayName(isAr)) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                    items(state.allLocations, key = { "loc_${it.id}" }) { loc ->
                        FilterChip(
                            selected = selectedLocation == loc.id,
                            onClick = { selectedLocation = if (selectedLocation == loc.id) null else loc.id },
                            leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text(loc.displayName(isAr)) },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Inventory2,
                        title = if (state.summaries.isEmpty()) {
                            if (isAr) "مخزون بيتك فارغ حالياً" else "Your Inventory Is Empty"
                        } else {
                            if (isAr) "لا توجد نتائج مطابقة" else "No Matching Items"
                        },
                        body = if (state.summaries.isEmpty()) {
                            if (isAr) "ابدأ بإضافة منتجاتك بالتصوير أو الصوت أو يدوياً."
                            else "Start adding your products by camera, voice, or manually."
                        } else {
                            if (isAr) "جرّب تغيير البحث أو إزالة الفلاتر."
                            else "Try adjusting your search or clearing filters."
                        },
                        action = {
                            if (state.summaries.isEmpty()) {
                                Button(onClick = onOpenAdd, modifier = Modifier.testTag("inventory_empty_add")) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAr) "أضف منتجاً الآن" else "Add Product Now")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        query = ""
                                        selectedCategory = null
                                        selectedLocation = null
                                        statusFilter = StockStatusFilter.ALL
                                    }
                                ) {
                                    Text(if (isAr) "إعادة ضبط الفلاتر" else "Reset Filters")
                                }
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filtered, key = { it.product.id }) { summary ->
                            MockupInventoryRowCard(
                                summary = summary,
                                state = state,
                                onClick = { onOpenProduct(summary.product.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MockupInventoryRowCard(
    summary: ProductSummary,
    state: BaytiUiState,
    onClick: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val p = summary.product
    val cat = state.allCategories.firstOrNull { it.id == p.categoryId }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${p.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, ext.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Crisp 3D product artwork (start/right in RTL — exact Mockup Phone #7)
            ProductArtwork(
                nameAr = p.nameAr,
                nameEn = p.nameEn,
                categoryId = p.categoryId,
                iconKey = cat?.iconKey ?: "inventory",
                contentDescription = p.displayName(isAr),
                size = 62.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = p.displayName(isAr),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isAr, state.customUnits),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (summary.prediction.hasPrediction || summary.prediction.isOutOfStock) {
                        DepletionPill(summary, isAr)
                    }
                    if (summary.nearestExpiryBucket.isUrgent() || summary.nearestExpiryBucket == ExpirationBucket.WITHIN_7_DAYS) {
                        StatusPill(
                            text = summary.nearestExpiryBucket.display(isAr),
                            textColor = if (summary.nearestExpiryBucket.isUrgent()) ext.statusDanger else ext.statusWarn,
                            backgroundColor = if (summary.nearestExpiryBucket.isUrgent()) ext.statusDangerBg else ext.statusWarnBg,
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.vibrantAccent,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
