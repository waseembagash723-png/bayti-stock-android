package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.Product
import com.example.domain.model.ProductPackage
import com.example.domain.model.ProductSummary
import com.example.util.DateFormats
import com.example.ui.viewmodel.BaytiUiState

@Composable
fun ConsumeProductDialog(
    summary: ProductSummary,
    state: BaytiUiState,
    asWaste: Boolean,
    targetPackage: ProductPackage? = null,
    onDismiss: () -> Unit,
    onConfirm: (qty: Double, unitCode: String, note: String?) -> Unit,
) {
    val isAr = state.isArabic
    val p = summary.product
    val compatible = remember(p.unitCode, state.customUnits) {
        MeasurementEngine.compatibleUnitsFor(p.unitCode, state.customUnits)
    }
    var qtyText by remember { mutableStateOf("") }
    var selectedUnit by remember { mutableStateOf(p.unitCode) }
    var note by remember { mutableStateOf("") }

    val parsedQty = ArabicNumberParser.parseNumberOrNull(qtyText)
    val previewRemaining = remember(parsedQty, selectedUnit, p.currentQuantity, p.unitCode, state.customUnits) {
        if (parsedQty != null && parsedQty > 0.0 && MeasurementEngine.canConvert(selectedUnit, p.unitCode, state.customUnits)) {
            MeasurementEngine.subtract(p.currentQuantity, p.unitCode, parsedQty, selectedUnit, state.customUnits)
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    asWaste -> if (isAr) "تسجيل هدر / تلف" else "Mark as Wasted"
                    targetPackage != null -> if (isAr) "استهلاك من ${targetPackage.label}" else "Consume from ${targetPackage.label}"
                    else -> if (isAr) "تسجيل استهلاك" else "Record Consumption"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAr) "المتوفر: ${MeasurementEngine.formatWithUnit(targetPackage?.remainingQuantity ?: p.currentQuantity, p.unitCode, true, state.customUnits)}"
                    else "Available: ${MeasurementEngine.formatWithUnit(targetPackage?.remainingQuantity ?: p.currentQuantity, p.unitCode, false, state.customUnits)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(if (isAr) "الكمية (مثال: 1.5 أو نصف أو ٢٠٠)" else "Quantity (e.g. 1.5, 200, half)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_consume_qty"),
                )
                if (compatible.size > 1) {
                    Text(
                        text = if (isAr) "الوحدة (تحويل تلقائي دقيق)" else "Unit (exact conversion)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(compatible, key = { it.code }) { u ->
                            FilterChip(
                                selected = selectedUnit == u.code,
                                onClick = { selectedUnit = u.code },
                                label = { Text(u.symbol(isAr)) },
                            )
                        }
                    }
                }
                if (previewRemaining != null) {
                    Text(
                        text = if (isAr) "المتبقي بعد الخصم: ${MeasurementEngine.formatWithUnit(previewRemaining, p.unitCode, true, state.customUnits)}"
                        else "Remaining after update: ${MeasurementEngine.formatWithUnit(previewRemaining, p.unitCode, false, state.customUnits)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (isAr) "ملاحظة (اختياري)" else "Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedQty != null && parsedQty > 0.0) {
                        onConfirm(parsedQty, selectedUnit, note.takeIf { it.isNotBlank() })
                    }
                },
                enabled = parsedQty != null && parsedQty > 0.0,
                colors = if (asWaste) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors(),
                modifier = Modifier.testTag("dialog_consume_confirm"),
            ) {
                Text(if (isAr) "تأكيد" else "Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isAr) "إلغاء" else "Cancel")
            }
        },
    )
}

@Composable
fun AddStockDialog(
    summary: ProductSummary,
    state: BaytiUiState,
    onDismiss: () -> Unit,
    onConfirm: (qty: Double, unitCode: String, pkgCount: Int, locationId: String, expMs: Long?, price: Double, note: String?) -> Unit,
) {
    val isAr = state.isArabic
    val p = summary.product
    val compatible = remember(p.unitCode, state.customUnits) {
        MeasurementEngine.compatibleUnitsFor(p.unitCode, state.customUnits)
    }
    var qtyText by remember { mutableStateOf("") }
    var pkgCountText by remember { mutableStateOf("1") }
    var selectedUnit by remember { mutableStateOf(p.unitCode) }
    var selectedLoc by remember { mutableStateOf(p.defaultLocationId) }
    var priceText by remember { mutableStateOf("") }
    var expiryIso by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val parsedQty = ArabicNumberParser.parseNumberOrNull(qtyText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "إضافة كمية / شراء جديد" else "Add Stock / Restock") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text(if (isAr) "الكمية المضافة" else "Added Qty") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).testTag("dialog_add_qty"),
                    )
                    OutlinedTextField(
                        value = pkgCountText,
                        onValueChange = { pkgCountText = it },
                        label = { Text(if (isAr) "العبوات" else "Pkgs") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                if (compatible.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(compatible, key = { it.code }) { u ->
                            FilterChip(
                                selected = selectedUnit == u.code,
                                onClick = { selectedUnit = u.code },
                                label = { Text(u.symbol(isAr)) },
                            )
                        }
                    }
                }
                Text(if (isAr) "مكان التخزين" else "Storage Location", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allLocations, key = { it.id }) { loc ->
                        FilterChip(
                            selected = selectedLoc == loc.id,
                            onClick = { selectedLoc = loc.id },
                            label = { Text(loc.displayName(isAr)) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text(if (isAr) "السعر (${state.activeCurrency})" else "Price (${state.activeCurrency})") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = expiryIso,
                        onValueChange = { expiryIso = it },
                        label = { Text(if (isAr) "الانتهاء YYYY-MM-DD" else "Expiry YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (isAr) "ملاحظة (اختياري)" else "Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedQty != null && parsedQty > 0.0) {
                        val pkgs = (ArabicNumberParser.parseNumberOrNull(pkgCountText)?.toInt() ?: 1).coerceAtLeast(1)
                        val price = (ArabicNumberParser.parseNumberOrNull(priceText) ?: 0.0).coerceAtLeast(0.0)
                        onConfirm(parsedQty, selectedUnit, pkgs, selectedLoc, DateFormats.parseIsoDate(expiryIso), price, note.takeIf { it.isNotBlank() })
                    }
                },
                enabled = parsedQty != null && parsedQty > 0.0,
                modifier = Modifier.testTag("dialog_add_confirm"),
            ) {
                Text(if (isAr) "إضافة" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") }
        },
    )
}

@Composable
fun MoveLocationDialog(
    summary: ProductSummary,
    state: BaytiUiState,
    onDismiss: () -> Unit,
    onConfirm: (fromLoc: String, toLoc: String, qty: Double) -> Unit,
) {
    val isAr = state.isArabic
    val p = summary.product
    var fromLoc by remember {
        mutableStateOf(summary.quantityByLocation.entries.firstOrNull { it.value > 0.0 }?.key ?: p.defaultLocationId)
    }
    var toLoc by remember {
        mutableStateOf(state.allLocations.firstOrNull { it.id != fromLoc }?.id ?: p.defaultLocationId)
    }
    var qtyText by remember { mutableStateOf(MeasurementEngine.formatQuantity(p.currentQuantity)) }
    val parsedQty = ArabicNumberParser.parseNumberOrNull(qtyText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "نقل بين أماكن التخزين" else "Move Storage Location") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAr) "سيتم نقل الكمية دون تغيير إجمالي المخزون في البيت."
                    else "Total household stock will remain unchanged after moving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(if (isAr) "من مكان:" else "From:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allLocations, key = { "from_${it.id}" }) { loc ->
                        FilterChip(
                            selected = fromLoc == loc.id,
                            onClick = { fromLoc = loc.id },
                            label = { Text(loc.displayName(isAr)) },
                        )
                    }
                }
                Text(if (isAr) "إلى مكان:" else "To:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allLocations, key = { "to_${it.id}" }) { loc ->
                        FilterChip(
                            selected = toLoc == loc.id,
                            onClick = { toLoc = loc.id },
                            label = { Text(loc.displayName(isAr)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(if (isAr) "الكمية المنقولة" else "Quantity to Move") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_move_qty"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedQty != null && parsedQty > 0.0 && fromLoc != toLoc) {
                        onConfirm(fromLoc, toLoc, parsedQty)
                    }
                },
                enabled = parsedQty != null && parsedQty > 0.0 && fromLoc != toLoc,
                modifier = Modifier.testTag("dialog_move_confirm"),
            ) {
                Text(if (isAr) "نقل" else "Move")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") }
        },
    )
}

@Composable
fun EditProductDialog(
    product: Product,
    state: BaytiUiState,
    onDismiss: () -> Unit,
    onConfirm: (
        nameAr: String,
        nameEn: String,
        categoryId: String,
        locationId: String,
        estimatedDailyRate: Double,
        safetyMarginDays: Int,
        mode: ConsumptionMode,
        historyDays: Int,
        notes: String?,
        nearestExpMs: Long?,
        brand: String?,
        barcode: String?,
    ) -> Unit,
) {
    val isAr = state.isArabic
    var nameAr by remember { mutableStateOf(product.nameAr) }
    var nameEn by remember { mutableStateOf(product.nameEn) }
    var catId by remember { mutableStateOf(product.categoryId) }
    var locId by remember { mutableStateOf(product.defaultLocationId) }
    var rateText by remember { mutableStateOf(if (product.estimatedDailyRate > 0.0) MeasurementEngine.formatQuantity(product.estimatedDailyRate, 3) else "") }
    var safetyText by remember { mutableStateOf(product.safetyMarginDays.toString()) }
    var mode by remember { mutableStateOf(product.consumptionMode) }
    var histDays by remember { mutableStateOf(product.historyPeriodDays) }
    var expIso by remember { mutableStateOf(DateFormats.isoDate(product.nearestExpirationMs)) }
    var brand by remember { mutableStateOf(product.brand.orEmpty()) }
    var barcode by remember { mutableStateOf(product.barcode.orEmpty()) }
    var notes by remember { mutableStateOf(product.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "تعديل بيانات المنتج" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text(if (isAr) "الاسم بالعربية" else "Arabic Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(if (isAr) "الاسم بالإنجليزية" else "English Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text(if (isAr) "الاستهلاك اليومي" else "Daily Rate") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = safetyText,
                        onValueChange = { safetyText = it },
                        label = { Text(if (isAr) "هامش الأمان (أيام)" else "Safety (days)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(if (isAr) "الفئة" else "Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allCategories, key = { it.id }) { c ->
                        FilterChip(
                            selected = catId == c.id,
                            onClick = { catId = c.id },
                            label = { Text(c.displayName(isAr)) },
                        )
                    }
                }
                Text(if (isAr) "المكان الافتراضي" else "Default Location", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allLocations, key = { it.id }) { l ->
                        FilterChip(
                            selected = locId == l.id,
                            onClick = { locId = l.id },
                            label = { Text(l.displayName(isAr)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = expIso,
                    onValueChange = { expIso = it },
                    label = { Text(if (isAr) "أقرب انتهاء صلاحية (YYYY-MM-DD)" else "Nearest Expiry (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(if (isAr) "العلامة" else "Brand") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(if (isAr) "الباركود" else "Barcode") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isAr) "ملاحظات" else "Notes") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = (ArabicNumberParser.parseNumberOrNull(rateText) ?: 0.0).coerceAtLeast(0.0)
                    val safety = (ArabicNumberParser.parseNumberOrNull(safetyText)?.toInt() ?: product.safetyMarginDays).coerceIn(0, 365)
                    onConfirm(
                        nameAr.trim().ifBlank { nameEn.trim() },
                        nameEn.trim().ifBlank { nameAr.trim() },
                        catId,
                        locId,
                        rate,
                        safety,
                        mode,
                        histDays,
                        notes.trim().takeIf { it.isNotBlank() },
                        DateFormats.parseIsoDate(expIso),
                        brand.trim().takeIf { it.isNotBlank() },
                        barcode.trim().takeIf { it.isNotBlank() },
                    )
                },
                enabled = nameAr.isNotBlank() || nameEn.isNotBlank(),
            ) {
                Text(if (isAr) "حفظ" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") }
        },
    )
}
