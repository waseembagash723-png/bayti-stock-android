package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.PackageCalculator
import com.example.domain.model.DraftConsumptionItem
import com.example.domain.model.DraftInventoryItem
import com.example.ui.components.BaytiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.util.DateFormats

@Composable
fun BulkInventoryReviewSection(
    state: BaytiUiState,
    onUpdateDraft: (DraftInventoryItem) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onAddEmptyDraft: () -> Unit,
    onClearAll: () -> Unit,
    onConfirmAll: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    var editingDraft by remember { mutableStateOf<DraftInventoryItem?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = if (isAr) "مراجعة المنتجات المستخرجة (${state.bulkDrafts.size})"
            else "Review Extracted Products (${state.bulkDrafts.size})",
            actionLabel = if (isAr) "مسح الكل" else "Clear",
            onAction = onClearAll,
        )

        if (!state.bulkVisionNote.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ext.statusInfoBg,
            ) {
                Text(
                    text = state.bulkVisionNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.statusInfo,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        state.bulkDrafts.forEachIndexed { idx, draft ->
            val catName = state.allCategories.firstOrNull { it.id == draft.categoryId }?.displayName(isAr) ?: draft.categoryId
            val locName = state.allLocations.firstOrNull { it.id == draft.locationId }?.displayName(isAr) ?: draft.locationId
            val totalStr = MeasurementEngine.formatWithUnit(draft.totalQuantity, draft.unitCode, isAr, state.customUnits)

            BaytiCard(modifier = Modifier.fillMaxWidth().testTag("bulk_draft_row_$idx")) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${(if (isAr) draft.nameAr.ifBlank { draft.nameEn } else draft.nameEn.ifBlank { draft.nameAr }).ifBlank { if (isAr) "منتج جديد" else "New item" }}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "$totalStr  (${draft.packageCount} × ${MeasurementEngine.formatQuantity(draft.packageSize)}) • $catName • $locName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (draft.purchasePrice > 0.0 || draft.expirationEpochMs != null) {
                                Text(
                                    text = listOfNotNull(
                                        draft.purchasePrice.takeIf { it > 0.0 }?.let { "${MeasurementEngine.formatQuantity(it, 2)} ${state.activeCurrency}" },
                                        draft.expirationEpochMs?.let { (if (isAr) "انتهاء: " else "Exp: ") + DateFormats.isoDate(it) },
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { editingDraft = draft }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onRemoveDraft(draft.draftId) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = ext.statusDanger)
                            }
                        }
                    }

                    if (!draft.clarificationQuestion.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ext.statusWarnBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = ext.statusWarn, modifier = Modifier.size(16.dp))
                                Text(
                                    text = draft.clarificationQuestion,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.statusWarn,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onAddEmptyDraft,
                modifier = Modifier.height(50.dp).testTag("bulk_add_row_btn"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isAr) "صف جديد" else "Add Row")
            }
            Button(
                onClick = onConfirmAll,
                enabled = !state.isBusy && state.bulkDrafts.isNotEmpty(),
                modifier = Modifier.weight(1f).height(50.dp).testTag("bulk_confirm_all_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isAr) "إضافة جميع المنتجات (${state.bulkDrafts.size})"
                    else "Add All Products (${state.bulkDrafts.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }

    editingDraft?.let { item ->
        EditBulkDraftDialog(
            draft = item,
            state = state,
            onDismiss = { editingDraft = null },
            onSave = { updated ->
                onUpdateDraft(updated)
                editingDraft = null
            },
        )
    }
}

@Composable
private fun EditBulkDraftDialog(
    draft: DraftInventoryItem,
    state: BaytiUiState,
    onDismiss: () -> Unit,
    onSave: (DraftInventoryItem) -> Unit,
) {
    val isAr = state.isArabic
    var nameAr by remember { mutableStateOf(draft.nameAr) }
    var nameEn by remember { mutableStateOf(draft.nameEn) }
    var pkgCountText by remember { mutableStateOf(draft.packageCount.toString()) }
    var pkgSizeText by remember { mutableStateOf(MeasurementEngine.formatQuantity(draft.packageSize, 3)) }
    var unitCode by remember { mutableStateOf(draft.unitCode) }
    var catId by remember { mutableStateOf(draft.categoryId) }
    var locId by remember { mutableStateOf(draft.locationId) }
    var priceText by remember { mutableStateOf(if (draft.purchasePrice > 0.0) MeasurementEngine.formatQuantity(draft.purchasePrice, 2) else "") }
    var expIso by remember { mutableStateOf(DateFormats.isoDate(draft.expirationEpochMs)) }

    val count = (ArabicNumberParser.parseNumberOrNull(pkgCountText)?.toInt() ?: 1).coerceAtLeast(1)
    val size = (ArabicNumberParser.parseNumberOrNull(pkgSizeText) ?: 0.0).coerceAtLeast(0.0)
    val total = PackageCalculator.calculateTotal(count, size, unitCode, customUnits = state.customUnits).totalQuantity

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAr) "تعديل المنتج" else "Edit Extracted Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        value = pkgCountText,
                        onValueChange = { pkgCountText = it },
                        label = { Text(if (isAr) "عدد العبوات" else "Packages") },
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
                Text(
                    text = if (isAr) "الإجمالي: ${MeasurementEngine.formatWithUnit(total, unitCode, true, state.customUnits)}"
                    else "Total: ${MeasurementEngine.formatWithUnit(total, unitCode, false, state.customUnits)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allUnits, key = { it.code }) { u ->
                        FilterChip(
                            selected = unitCode == u.code,
                            onClick = { unitCode = u.code },
                            label = { Text(u.symbol(isAr)) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allCategories, key = { it.id }) { c ->
                        FilterChip(
                            selected = catId == c.id,
                            onClick = { catId = c.id },
                            label = { Text(c.displayName(isAr)) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.allLocations, key = { it.id }) { l ->
                        FilterChip(
                            selected = locId == l.id,
                            onClick = { locId = l.id },
                            label = { Text(l.displayName(isAr)) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text(if (isAr) "السعر" else "Price") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = expIso,
                        onValueChange = { expIso = it },
                        label = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        draft.copy(
                            nameAr = nameAr.trim().ifBlank { nameEn.trim() },
                            nameEn = nameEn.trim().ifBlank { nameAr.trim() },
                            packageCount = count,
                            packageSize = size,
                            totalQuantity = total,
                            unitCode = unitCode,
                            categoryId = catId,
                            locationId = locId,
                            purchasePrice = (ArabicNumberParser.parseNumberOrNull(priceText) ?: 0.0).coerceAtLeast(0.0),
                            expirationEpochMs = DateFormats.parseIsoDate(expIso),
                            clarificationQuestion = null,
                        )
                    )
                }
            ) { Text(if (isAr) "حفظ" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAr) "إلغاء" else "Cancel") }
        },
    )
}

@Composable
fun BatchActionsReviewSection(
    state: BaytiUiState,
    onRemoveAction: (String) -> Unit,
    onConfirmAll: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = if (isAr) "مراجعة العمليات المستخرجة (${state.actionDrafts.size})"
            else "Review Extracted Actions (${state.actionDrafts.size})",
        )
        state.actionDrafts.forEach { act ->
            val matched = act.matchedProductId?.let { state.summaryFor(it)?.product?.displayName(isAr) }
            val actionLabel = when (act.actionType) {
                "CONSUME" -> if (isAr) "استهلاك" else "Consume"
                "ADD" -> if (isAr) "إضافة" else "Add"
                "MOVE" -> if (isAr) "نقل" else "Move"
                "EMPTY" -> if (isAr) "نفد" else "Empty"
                else -> act.actionType
            }
            val (fg, bg) = when (act.actionType) {
                "CONSUME" -> ext.statusWarn to ext.statusWarnBg
                "ADD" -> ext.statusOk to ext.statusOkBg
                "EMPTY" -> ext.statusDanger to ext.statusDangerBg
                else -> ext.statusInfo to ext.statusInfoBg
            }
            BaytiCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(actionLabel, fg, bg)
                            Text(
                                text = matched ?: act.spokenName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        if (act.quantity > 0.0) {
                            Text(
                                text = MeasurementEngine.formatWithUnit(act.quantity, act.unitCode, isAr, state.customUnits),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (matched == null && act.actionType != "ADD") {
                            Text(
                                text = if (isAr) "لم يطابق منتجاً محفوظاً — سيُتجاهل" else "No matching inventory item found",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.statusDanger,
                            )
                        }
                    }
                    IconButton(onClick = { onRemoveAction(act.draftId) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = ext.statusDanger)
                    }
                }
            }
        }
        Button(
            onClick = onConfirmAll,
            enabled = !state.isBusy && state.actionDrafts.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("actions_confirm_all_btn"),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (isAr) "تنفيذ جميع العمليات" else "Apply All Operations")
        }
    }
}
