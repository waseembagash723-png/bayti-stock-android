package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.PackageCalculator
import com.example.domain.engine.UnitDimension
import com.example.domain.model.DraftInventoryItem
import com.example.ui.components.CameraScannerBracketsOverlay
import com.example.ui.components.EmeraldGradientButton
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.DateFormats

@Composable
internal fun ManualProductForm(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    selectedImageUri: Uri?,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onSaved: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current

    var nameAr by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var pkgCountText by remember { mutableStateOf("1") }
    var unitCode by remember { mutableStateOf("kg") }
    var expectedDaysText by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf("FOOD") }
    var locId by remember { mutableStateOf("KITCHEN") }
    var dailyRateText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var expIso by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var showUnitPicker by remember { mutableStateOf(false) }
    var showCustomDialogType by remember { mutableStateOf<String?>(null) }

    val pkgCount = (ArabicNumberParser.parseNumberOrNull(pkgCountText)?.toInt() ?: 1).coerceAtLeast(1)
    val pkgSize = (ArabicNumberParser.parseNumberOrNull(qtyText) ?: 0.0).coerceAtLeast(0.0)
    val totalCalc = PackageCalculator.calculateTotal(pkgCount, pkgSize, unitCode, customUnits = state.customUnits)
    val unitLabel = state.allUnits.firstOrNull { it.code == unitCode }?.label(isAr) ?: unitCode

    val computedDailyRate = remember(dailyRateText, expectedDaysText, totalCalc.totalQuantity) {
        val explicitRate = (ArabicNumberParser.parseNumberOrNull(dailyRateText) ?: 0.0).coerceAtLeast(0.0)
        if (explicitRate > 0.0) explicitRate
        else {
            val days = (ArabicNumberParser.parseNumberOrNull(expectedDaysText) ?: 0.0)
            if (days > 0.0 && totalCalc.totalQuantity > 0.0) totalCalc.totalQuantity / days else 0.0
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Signature Camera Viewfinder Preview Card with Emerald Scanner Brackets (Mockup Phone #3)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .shadow(4.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF4F3E2D), Color(0xFF7B5B3A), Color(0xFF9C7248))
                    )
                )
                .clickable(onClick = onTakePhoto),
            contentAlignment = Alignment.Center,
        ) {
            if (selectedImageUri != null) {
                AsyncImage(
                    model = selectedImageUri,
                    contentDescription = if (isAr) "صورة المنتج" else "Product photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_pantry_rice),
                    contentDescription = if (isAr) "معاينة تصوير المنتج" else "Product scan preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(152.dp)
                        .padding(top = 6.dp),
                )
            }

            CameraScannerBracketsOverlay(
                modifier = Modifier.fillMaxSize(),
                bracketColor = Color(0xFF20C169),
            )

            // Secondary gallery chip
            Surface(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .testTag("manual_gallery_btn"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isAr) "المعرض" else "Gallery",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            // Floating glossy emerald Camera button (Mockup Phone #3)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(54.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(ext.ctaStart, ext.ctaEnd)))
                    .border(2.5.dp, Color.White, CircleShape)
                    .clickable(onClick = onTakePhoto)
                    .testTag("manual_camera_fab"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.CameraAlt,
                    contentDescription = if (isAr) "التقاط صورة" else "Take Photo",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Clean Product Name Input ("اسم المنتج" — Mockup Phone #3)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isAr) "اسم المنتج" else "Product Name",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            OutlinedTextField(
                value = nameAr,
                onValueChange = { nameAr = it },
                placeholder = { Text(if (isAr) "مثال: أرز بسمتي" else "e.g. Basmati Rice") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("manual_name_ar"),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = ext.vibrantAccent,
                    unfocusedBorderColor = ext.cardBorder,
                ),
            )
        }

        // Quantity Stepper Row ("الكمية":  -  [50]  +  |  كيلو  |  +  — Mockup Phone #3)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isAr) "الكمية" else "Quantity",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Stepper Pill: [+] [value] [-]
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    shadowElevation = 1.dp,
                    modifier = Modifier.weight(1.45f).height(54.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = {
                                val next = (pkgSize + 1.0)
                                qtyText = MeasurementEngine.formatQuantity(next, 2)
                            },
                            modifier = Modifier.size(44.dp).testTag("manual_qty_plus"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = ext.vibrantAccent)
                        }
                        BasicTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                fontSize = 20.sp,
                            ),
                            modifier = Modifier.weight(1f).testTag("manual_pkg_size"),
                        )
                        IconButton(
                            onClick = {
                                val next = (pkgSize - 1.0).coerceAtLeast(0.0)
                                qtyText = MeasurementEngine.formatQuantity(next, 2)
                            },
                            modifier = Modifier.size(44.dp).testTag("manual_qty_minus"),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Unit Pill
                Surface(
                    onClick = { showUnitPicker = !showUnitPicker },
                    shape = RoundedCornerShape(18.dp),
                    color = ext.metricTileBg,
                    border = BorderStroke(1.dp, if (showUnitPicker) ext.vibrantAccent else ext.cardBorder),
                    modifier = Modifier.weight(0.9f).height(54.dp).testTag("manual_unit_pill"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Custom unit (+) circle
                Surface(
                    onClick = { showCustomDialogType = "UNIT" },
                    shape = CircleShape,
                    color = ext.vibrantAccent,
                    modifier = Modifier.size(48.dp).testTag("manual_add_unit_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = if (isAr) "وحدة مخصصة" else "Custom Unit", tint = Color.White)
                    }
                }
            }

            AnimatedVisibility(visible = showUnitPicker) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    items(state.allUnits, key = { it.code }) { u ->
                        FilterChip(
                            selected = unitCode == u.code,
                            onClick = {
                                unitCode = u.code
                                showUnitPicker = false
                            },
                            label = { Text(u.label(isAr)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            }
        }

        // Expected Usage Duration Pill Row ("مدة الاستخدام المتوقعة" — Mockup Phone #3)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ext.metricTileBg,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAr) "مدة الاستخدام المتوقعة" else "Expected Usage Duration",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (computedDailyRate > 0.0) {
                        Text(
                            text = if (isAr) "≈ ${MeasurementEngine.formatWithUnit(computedDailyRate, unitCode, true, state.customUnits)} / يوم"
                            else "≈ ${MeasurementEngine.formatWithUnit(computedDailyRate, unitCode, false, state.customUnits)} / day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.width(106.dp).height(44.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        BasicTextField(
                            value = expectedDaysText,
                            onValueChange = { expectedDaysText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.weight(1f).testTag("manual_expected_days"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (expectedDaysText.isEmpty()) {
                                        Text("30", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), style = MaterialTheme.typography.titleMedium)
                                    }
                                    inner()
                                }
                            },
                        )
                        Text(
                            text = if (isAr) "يوم" else "d",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Category Quick Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.allCategories.take(10), key = { it.id }) { c ->
                FilterChip(
                    selected = catId == c.id,
                    onClick = { catId = c.id },
                    label = { Text(c.displayName(isAr)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }

        // Collapsible Advanced Details (Packages, Location, Daily Rate, Price, Expiry, Brand, Barcode, Notes)
        Surface(
            onClick = { showAdvanced = !showAdvanced },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("manual_advanced_toggle"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isAr) "تفاصيل إضافية (العبوات، المكان، السعر، الصلاحية)" else "More Details (Packages, Location, Price, Expiry)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(if (isAr) "اسم المنتج (إنجليزي - اختياري)" else "Product Name (English)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_name_en"),
                    shape = RoundedCornerShape(14.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pkgCountText,
                        onValueChange = { pkgCountText = it },
                        label = { Text(if (isAr) "عدد العبوات" else "Packages") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("manual_pkg_count"),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = dailyRateText,
                        onValueChange = { dailyRateText = it },
                        label = { Text(if (isAr) "الاستهلاك اليومي" else "Daily Rate") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                if (pkgCount > 1 && pkgSize > 0.0) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isAr) "الإجمالي: $pkgCount × ${MeasurementEngine.formatQuantity(pkgSize)} = ${MeasurementEngine.formatWithUnit(totalCalc.totalQuantity, unitCode, true, state.customUnits)}"
                            else "Total: $pkgCount × ${MeasurementEngine.formatQuantity(pkgSize)} = ${MeasurementEngine.formatWithUnit(totalCalc.totalQuantity, unitCode, false, state.customUnits)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "مكان التخزين" else "Storage Location", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { showCustomDialogType = "LOCATION" }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(if (isAr) "مكان جديد" else "Custom")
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text(if (isAr) "السعر (${state.activeCurrency})" else "Price (${state.activeCurrency})") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = expIso,
                        onValueChange = { expIso = it },
                        label = { Text(if (isAr) "الصلاحية YYYY-MM-DD" else "Expiry YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(if (isAr) "العلامة التجارية" else "Brand") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(if (isAr) "الباركود" else "Barcode") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isAr) "ملاحظات (مثال: جودة ممتازة)" else "Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        }

        // Full-Width Glossy Emerald Pill CTA Button ("✓ حفظ المنتج" — Mockup Phone #3)
        EmeraldGradientButton(
            onClick = {
                val draft = DraftInventoryItem(
                    nameAr = nameAr.trim().ifBlank { nameEn.trim() },
                    nameEn = nameEn.trim().ifBlank { nameAr.trim() },
                    packageCount = pkgCount,
                    packageSize = if (pkgSize > 0.0) pkgSize else 1.0,
                    totalQuantity = if (pkgSize > 0.0) totalCalc.totalQuantity else pkgCount.toDouble(),
                    unitCode = unitCode,
                    categoryId = catId,
                    locationId = locId,
                    estimatedDailyRate = computedDailyRate,
                    purchasePrice = (ArabicNumberParser.parseNumberOrNull(priceText) ?: 0.0).coerceAtLeast(0.0),
                    expirationEpochMs = DateFormats.parseIsoDate(expIso),
                    brand = brand.trim().takeIf { it.isNotBlank() },
                    barcode = barcode.trim().takeIf { it.isNotBlank() },
                    notes = notes.trim().takeIf { it.isNotBlank() },
                )
                viewModel.addManualProduct(draft, onDone = onSaved)
            },
            enabled = (nameAr.isNotBlank() || nameEn.isNotBlank()) && !state.isBusy,
            height = 58.dp,
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth().testTag("manual_save_btn"),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isAr) "حفظ المنتج" else "Save Product",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            )
        }
    }

    showCustomDialogType?.let { type ->
        AddCustomMetaDialog(
            type = type,
            isArabic = isAr,
            onDismiss = { showCustomDialogType = null },
            onAddCategory = { a, e -> viewModel.addCustomCategory(a, e); showCustomDialogType = null },
            onAddLocation = { a, e -> viewModel.addCustomLocation(a, e); showCustomDialogType = null },
            onAddUnit = { a, e, sa, se, dim -> viewModel.addCustomUnit(a, e, sa, se, dim); showCustomDialogType = null },
        )
    }
}

@Composable
fun AddCustomMetaDialog(
    type: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onAddCategory: (String, String) -> Unit,
    onAddLocation: (String, String) -> Unit,
    onAddUnit: (String, String, String, String, UnitDimension) -> Unit,
) {
    var nameAr by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var symbolAr by remember { mutableStateOf("") }
    var symbolEn by remember { mutableStateOf("") }
    var dim by remember { mutableStateOf(UnitDimension.OTHER) }

    val title = when (type) {
        "CATEGORY" -> if (isArabic) "فئة مخصصة جديدة" else "New Custom Category"
        "LOCATION" -> if (isArabic) "مكان تخزين جديد" else "New Storage Location"
        else -> if (isArabic) "وحدة قياس مخصصة" else "New Custom Unit"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nameAr, onValueChange = { nameAr = it }, label = { Text(if (isArabic) "الاسم بالعربية" else "Arabic Name") }, singleLine = true)
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(if (isArabic) "الاسم بالإنجليزية" else "English Name") }, singleLine = true)
                if (type == "UNIT") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = symbolAr, onValueChange = { symbolAr = it }, label = { Text(if (isArabic) "الرمز عربي" else "Symbol AR") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = symbolEn, onValueChange = { symbolEn = it }, label = { Text(if (isArabic) "الرمز إنجليزي" else "Symbol EN") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UnitDimension.entries) { d ->
                            FilterChip(selected = dim == d, onClick = { dim = d }, label = { Text(d.displayName(isArabic)) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = nameAr.isNotBlank() || nameEn.isNotBlank(),
                onClick = {
                    val a = nameAr.trim().ifBlank { nameEn.trim() }
                    val e = nameEn.trim().ifBlank { nameAr.trim() }
                    when (type) {
                        "CATEGORY" -> onAddCategory(a, e)
                        "LOCATION" -> onAddLocation(a, e)
                        else -> onAddUnit(a, e, symbolAr.trim(), symbolEn.trim(), dim)
                    }
                },
            ) { Text(if (isArabic) "إضافة" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isArabic) "إلغاء" else "Cancel") } },
    )
}
