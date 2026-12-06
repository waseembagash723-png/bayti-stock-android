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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.AlertSeverity
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingStatus
import com.example.ui.components.BaytiCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.DateFormats

@Composable
fun ShoppingScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val currency = CatalogDefaults.findCurrency(state.activeCurrency).symbol(isAr)

    var newName by remember { mutableStateOf("") }
    var newQty by remember { mutableStateOf("1") }
    var newUnit by remember { mutableStateOf("piece") }
    var completingItem by remember { mutableStateOf<ShoppingItem?>(null) }

    val pending = remember(state.shoppingItems) {
        state.shoppingItems.filter { it.status == ShoppingStatus.PENDING }
    }
    val purchased = remember(state.shoppingItems) {
        state.shoppingItems.filter { it.status == ShoppingStatus.PURCHASED }.take(20)
    }
    val estimatedTotal = remember(pending) { pending.sumOf { it.estimatedPrice } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (isAr) "قائمة المشتريات الذكية" else "Smart Shopping List",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = if (isAr) "${pending.size} مطلوب للشراء  •  ${state.shoppingSuggestions.size} مقترح"
                        else "${pending.size} pending  •  ${state.shoppingSuggestions.size} suggestions",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.goldBright,
                    )
                }
                if (estimatedTotal > 0.0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            if (isAr) "تقدير التكلفة" else "Est. Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Text(
                            "${MeasurementEngine.formatQuantity(estimatedTotal, 2)} $currency",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Quick manual add
            item {
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isAr) "إضافة سريعة للقائمة" else "Quick Add Item",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                placeholder = { Text(if (isAr) "اسم المنتج..." else "Item name...") },
                                singleLine = true,
                                modifier = Modifier.weight(1.7f).testTag("shopping_add_name"),
                                shape = RoundedCornerShape(12.dp),
                            )
                            OutlinedTextField(
                                value = newQty,
                                onValueChange = { newQty = it },
                                placeholder = { Text("1") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            Button(
                                onClick = {
                                    val q = (ArabicNumberParser.parseNumberOrNull(newQty) ?: 1.0).coerceAtLeast(0.01)
                                    val clean = newName.trim()
                                    if (clean.isNotBlank()) {
                                        viewModel.addShoppingItem(clean, clean, q, newUnit)
                                        newName = ""
                                        newQty = "1"
                                    }
                                },
                                enabled = newName.isNotBlank(),
                                modifier = Modifier.height(54.dp).testTag("shopping_add_btn"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.allUnits.take(10), key = { it.code }) { u ->
                                FilterChip(
                                    selected = newUnit == u.code,
                                    onClick = { newUnit = u.code },
                                    label = { Text(u.symbol(isAr)) },
                                )
                            }
                        }
                    }
                }
            }

            // Smart auto-suggestions (duplicate-free)
            if (state.shoppingSuggestions.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = if (isAr) "مقترحات تلقائية قبل النفاد" else "Smart Restock Suggestions",
                        actionLabel = if (isAr) "إضافة الكل" else "Add All",
                        onAction = viewModel::addAllSuggestionsToShopping,
                    )
                }
                items(state.shoppingSuggestions, key = { "sug_${it.productId}" }) { sug ->
                    val (fg, bg) = when (sug.urgency) {
                        AlertSeverity.CRITICAL -> ext.statusDanger to ext.statusDangerBg
                        AlertSeverity.WARNING -> ext.statusWarn to ext.statusWarnBg
                        AlertSeverity.INFO -> ext.statusInfo to ext.statusInfoBg
                    }
                    BaytiCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.gold, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (isAr) sug.nameAr.ifBlank { sug.nameEn } else sug.nameEn.ifBlank { sug.nameAr },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "${MeasurementEngine.formatWithUnit(sug.suggestedQuantity, sug.unitCode, isAr, state.customUnits)} • ${if (isAr) sug.reasonAr else sug.reasonEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                text = if (sug.urgency == AlertSeverity.CRITICAL) (if (isAr) "عاجل" else "Urgent") else (if (isAr) "قريباً" else "Soon"),
                                textColor = fg,
                                backgroundColor = bg,
                            )
                            IconButton(
                                onClick = {
                                    viewModel.addShoppingItem(
                                        nameAr = sug.nameAr,
                                        nameEn = sug.nameEn,
                                        quantity = sug.suggestedQuantity,
                                        unitCode = sug.unitCode,
                                        productId = sug.productId,
                                        estimatedPrice = sug.estimatedPrice,
                                        autoSuggested = true,
                                        reasonAr = sug.reasonAr,
                                        reasonEn = sug.reasonEn,
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add suggestion", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // Pending items
            item {
                SectionHeader(title = if (isAr) "مطلوب شراؤه (${pending.size})" else "To Buy (${pending.size})")
            }

            if (pending.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ShoppingCart,
                        title = if (isAr) "قائمة المشتريات فارغة" else "Shopping List Is Empty",
                        body = if (isAr) "عند اقتراب نفاد أي منتج سيظهر هنا كمقترح تلقائي، أو يمكنك الإضافة يدوياً."
                        else "Items nearing depletion will appear as smart suggestions, or add items manually above.",
                    )
                }
            } else {
                items(pending, key = { it.id }) { item ->
                    BaytiCard(modifier = Modifier.fillMaxWidth().testTag("shopping_item_${item.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = { completingItem = item },
                                modifier = Modifier.testTag("shopping_complete_${item.id}"),
                            ) {
                                Icon(
                                    Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isAr) "تأكيد الشراء" else "Mark purchased",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName(isAr),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(MeasurementEngine.formatWithUnit(item.quantity, item.unitCode, isAr, state.customUnits))
                                        if (item.estimatedPrice > 0.0) {
                                            append(" • ~${MeasurementEngine.formatQuantity(item.estimatedPrice, 2)} $currency")
                                        }
                                        val reason = if (isAr) item.reasonAr else item.reasonEn
                                        if (!reason.isNullOrBlank()) append(" • $reason")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { completingItem = item }) {
                                Text(if (isAr) "تم الشراء" else "Bought")
                            }
                            IconButton(onClick = { viewModel.deleteShoppingItem(item) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ext.statusDanger)
                            }
                        }
                    }
                }
            }

            // Purchased archive
            if (purchased.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    SectionHeader(title = if (isAr) "تم شراؤها مؤخراً (${purchased.size})" else "Recently Purchased (${purchased.size})")
                }
                items(purchased, key = { it.id }) { item ->
                    BaytiCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.statusOk)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName(isAr),
                                    style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${MeasurementEngine.formatWithUnit(item.quantity, item.unitCode, isAr, state.customUnits)}${if (item.actualPrice > 0.0) " • ${MeasurementEngine.formatQuantity(item.actualPrice, 2)} $currency" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.deleteShoppingItem(item) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    completingItem?.let { item ->
        CompletePurchaseDialog(
            item = item,
            state = state,
            onDismiss = { completingItem = null },
            onConfirm = { qty, pkgSize, price, expMs ->
                completingItem = null
                viewModel.markShoppingPurchased(item, qty, pkgSize, price, expMs)
            },
        )
    }
}

@Composable
private fun CompletePurchaseDialog(
    item: ShoppingItem,
    state: BaytiUiState,
    onDismiss: () -> Unit,
    onConfirm: (actualQty: Double, pkgSize: Double, actualPrice: Double, expMs: Long?) -> Unit,
) {
    val isAr = state.isArabic
    var qtyText by remember { mutableStateOf(MeasurementEngine.formatQuantity(item.quantity)) }
    var pkgSizeText by remember { mutableStateOf(MeasurementEngine.formatQuantity(item.packageSize.takeIf { it > 0.0 } ?: item.quantity)) }
    var priceText by remember { mutableStateOf(if (item.estimatedPrice > 0.0) MeasurementEngine.formatQuantity(item.estimatedPrice, 2) else "") }
    var expIso by remember { mutableStateOf("") }

    val parsedQty = ArabicNumberParser.parseNumberOrNull(qtyText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "تأكيد شراء: ${item.displayName(true)}" else "Confirm Purchase: ${item.displayName(false)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAr) "سيُضاف المنتج تلقائياً إلى مخزون منزلك وميزانية الإنفاق."
                    else "This purchase will automatically update your inventory and budget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text(if (isAr) "الكمية المشتراة" else "Actual Qty") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = pkgSizeText,
                        onValueChange = { pkgSizeText = it },
                        label = { Text(if (isAr) "حجم العبوة" else "Pkg Size") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (isAr) "السعر الفعلي (${state.activeCurrency})" else "Actual Price (${state.activeCurrency})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = expIso,
                    onValueChange = { expIso = it },
                    label = { Text(if (isAr) "تاريخ الانتهاء YYYY-MM-DD (اختياري)" else "Expiry YYYY-MM-DD (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = parsedQty != null && parsedQty > 0.0,
                onClick = {
                    val q = parsedQty ?: item.quantity
                    val ps = (ArabicNumberParser.parseNumberOrNull(pkgSizeText) ?: q).coerceAtLeast(0.01)
                    val pr = (ArabicNumberParser.parseNumberOrNull(priceText) ?: 0.0).coerceAtLeast(0.0)
                    onConfirm(q, ps, pr, DateFormats.parseIsoDate(expIso))
                },
            ) {
                Text(if (isAr) "حفظ وإضافة للمخزون" else "Save & Restock")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") } },
    )
}
