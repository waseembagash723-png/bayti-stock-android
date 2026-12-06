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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Text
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
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.ProductSummary
import com.example.ui.components.BaytiCard
import com.example.ui.components.DepletionPill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryIcon
import com.example.ui.components.categoryTint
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
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Emerald Header + Search
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = if (isAr) "قائمة المخزون" else "My Inventory",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = if (isAr) "${filtered.size} من ${state.summaries.size} منتج"
                            else "${filtered.size} of ${state.summaries.size} products",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.goldBright,
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("inventory_sort_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = if (isAr) "ترتيب" else "Sort",
                                tint = Color.White,
                            )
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
                                    onClick = {
                                        sortBy = opt
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inventory_search_input"),
                    placeholder = {
                        Text(
                            if (isAr) "ابحث بالاسم أو العلامة أو الباركود..." else "Search name, brand, or barcode...",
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
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = ext.goldBright,
                        unfocusedBorderColor = Color.Transparent,
                    ),
                )
            }
        }

        // Status filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(StockStatusFilter.entries) { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(if (isAr) st.ar else st.en) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }

        // Category + Location chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(if (isAr) "كل الفئات" else "All Categories") },
                )
            }
            items(state.allCategories, key = { "cat_${it.id}" }) { cat ->
                FilterChip(
                    selected = selectedCategory == cat.id,
                    onClick = { selectedCategory = if (selectedCategory == cat.id) null else cat.id },
                    label = { Text(cat.displayName(isAr)) },
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = selectedLocation == null,
                    onClick = { selectedLocation = null },
                    leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isAr) "كل الأماكن" else "All Locations") },
                )
            }
            items(state.allLocations, key = { "loc_${it.id}" }) { loc ->
                FilterChip(
                    selected = selectedLocation == loc.id,
                    onClick = { selectedLocation = if (selectedLocation == loc.id) null else loc.id },
                    label = { Text(loc.displayName(isAr)) },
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
                    if (isAr) "ابدأ بتسجيل كل ما في بيتك برسالة واحدة أو بالصوت أو الكاميرا."
                    else "Start by registering everything in your home with text, voice, or camera."
                } else {
                    if (isAr) "جرّب تغيير البحث أو إزالة بعض الفلاتر."
                    else "Try adjusting your search query or clearing filters."
                },
                action = {
                    if (state.summaries.isEmpty()) {
                        Button(onClick = onOpenAdd, modifier = Modifier.testTag("inventory_empty_add")) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "أضف منتجاتك الآن" else "Add Products Now")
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.product.id }) { summary ->
                    InventoryProductCard(
                        summary = summary,
                        state = state,
                        onClick = { onOpenProduct(summary.product.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryProductCard(
    summary: ProductSummary,
    state: BaytiUiState,
    onClick: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val p = summary.product
    val cat = state.allCategories.firstOrNull { it.id == p.categoryId }
    val loc = state.allLocations.firstOrNull { it.id == p.defaultLocationId }
    val tint = categoryTint(p.categoryId)

    BaytiCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${p.id}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    categoryIcon(cat?.iconKey ?: "inventory"),
                    contentDescription = cat?.displayName(isAr),
                    tint = tint,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = p.displayName(isAr),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isAr, state.customUnits),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (p.packageCount > 1 || (p.defaultPackageSize > 0.0 && p.defaultPackageSize != p.currentQuantity)) {
                        Text(
                            text = "(${p.packageCount} × ${MeasurementEngine.formatQuantity(p.defaultPackageSize)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (loc != null) {
                        Text(
                            text = loc.displayName(isAr),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DepletionPill(summary, isAr)
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
