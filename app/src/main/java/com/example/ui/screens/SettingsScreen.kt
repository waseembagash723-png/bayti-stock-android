package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.ui.components.BaytiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.DateFormats
import com.example.util.ReportExporter
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onBack: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current
    val activeHh = state.activeHousehold
    val isOwner = activeHh?.ownerId == state.currentUserId

    var showCreateHh by remember { mutableStateOf(false) }
    var showRenameHh by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var customMetaType by remember { mutableStateOf<String?>(null) }
    var confirmDeleteHh by remember { mutableStateOf(false) }
    var confirmEraseLocal by remember { mutableStateOf(false) }
    var deleteConfirmInput by remember { mutableStateOf("") }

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
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    text = if (isAr) "الإعدادات والمنازل" else "Settings & Households",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Local Offline Storage Mode Card (no sign-in, no internet required)
            item {
                BaytiCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.OfflinePin,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (isAr) "يعمل بدون إنترنت وبدون حساب" else "100% Offline · No Login Needed",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = if (isAr) "جميع منتجاتك وسجلاتك محفوظة بأمان على جهازك فقط وتعمل في أي وقت بدون إنترنت."
                                else "All your products and logs are safely stored on this device and work anytime offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            // Preferences: Language, Theme, Currency, Safety Days, Reminders, Sync
            item {
                SectionHeader(title = if (isAr) "التفضيلات العامة" else "Preferences")
                Spacer(Modifier.height(6.dp))
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(if (isAr) "اللغة" else "Language", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isAr,
                                onClick = { viewModel.setLanguage("ar") },
                                label = { Text("العربية (RTL)") },
                                modifier = Modifier.testTag("settings_lang_ar"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                            FilterChip(
                                selected = !isAr,
                                onClick = { viewModel.setLanguage("en") },
                                label = { Text("English (LTR)") },
                                modifier = Modifier.testTag("settings_lang_en"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }

                        Text(if (isAr) "المظهر" else "Appearance", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AppThemeMode.SYSTEM to (if (isAr) "تلقائي" else "System"),
                                AppThemeMode.LIGHT to (if (isAr) "فاتح" else "Light"),
                                AppThemeMode.DARK to (if (isAr) "داكن" else "Dark"),
                            ).forEach { (mode, lbl) ->
                                FilterChip(
                                    selected = state.prefs.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(lbl) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }

                        Text(if (isAr) "العملة" else "Currency", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CatalogDefaults.currencies, key = { it.code }) { cur ->
                                FilterChip(
                                    selected = state.activeCurrency.equals(cur.code, ignoreCase = true),
                                    onClick = { viewModel.setCurrency(cur.code) },
                                    label = { Text("${cur.code} (${cur.symbol(isAr)})") },
                                )
                            }
                        }

                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isAr) "هامش أمان التنبيه قبل النفاد" else "Default Safety Margin", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    if (isAr) "${state.prefs.defaultSafetyDays} أيام" else "${state.prefs.defaultSafetyDays} days",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = state.prefs.defaultSafetyDays.toFloat().coerceIn(0f, 30f),
                                onValueChange = { viewModel.setDefaultSafetyDays(it.roundToInt()) },
                                valueRange = 0f..30f,
                                steps = 29,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (isAr) "تفعيل تذكيرات انتهاء الصلاحية" else "Expiration Reminders", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = state.prefs.expiryRemindersEnabled,
                                onCheckedChange = viewModel::setRemindersEnabled,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.metricTileBg,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.OfflinePin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (isAr) "الحفظ التلقائي على الجهاز مفعّل (بدون إنترنت)" else "Auto-save on device enabled (offline)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Local Households
            item {
                SectionHeader(title = if (isAr) "إدارة المنازل" else "Households")
                Spacer(Modifier.height(6.dp))
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.households.isNotEmpty()) {
                            Text(if (isAr) "المنزل النشط" else "Active Household", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.households, key = { it.id }) { hh ->
                                    FilterChip(
                                        selected = hh.id == activeHh?.id,
                                        onClick = { viewModel.switchHousehold(hh.id) },
                                        leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(hh.name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    )
                                }
                            }
                        }

                        if (activeHh != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isAr) "اسم المنزل الحالي" else "Current Household",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = activeHh.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isOwner) {
                                        IconButton(onClick = { showRenameHh = true }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = if (isAr) "إعادة التسمية" else "Rename")
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showCreateHh = true },
                            modifier = Modifier.fillMaxWidth().testTag("settings_create_hh_btn"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "إضافة منزل جديد" else "Create New Household", maxLines = 1)
                        }
                    }
                }
            }

            // Custom Catalog Metadata
            item {
                SectionHeader(title = if (isAr) "تخصيص الفئات والوحدات والأماكن" else "Custom Catalog")
                Spacer(Modifier.height(6.dp))
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isAr) "الفئات المخصصة: ${state.customCategories.size} • الأماكن: ${state.customLocations.size} • الوحدات: ${state.customUnits.size}"
                            else "Custom categories: ${state.customCategories.size} • Locations: ${state.customLocations.size} • Units: ${state.customUnits.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { customMetaType = "CATEGORY" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                                Text(if (isAr) "+ فئة" else "+ Category", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(onClick = { customMetaType = "LOCATION" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                                Text(if (isAr) "+ مكان" else "+ Location", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(onClick = { customMetaType = "UNIT" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                                Text(if (isAr) "+ وحدة" else "+ Unit", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Recent Family Activity Log
            if (state.transactions.isNotEmpty()) {
                item {
                    SectionHeader(title = if (isAr) "آخر نشاطات المنزل" else "Recent Household Activity")
                    Spacer(Modifier.height(6.dp))
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.transactions.take(8).forEach { tx ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${tx.type.displayName(isAr)}: ${tx.displayProductName(isAr)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${tx.actorName} • ${DateFormats.shortDateTime(tx.timestampEpochMs, isAr)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        MeasurementEngine.formatWithUnit(tx.quantity, tx.unitCode, isAr, state.customUnits),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Backup, Privacy & Danger Zone
            item {
                SectionHeader(title = if (isAr) "النسخ الاحتياطي والخصوصية" else "Backup & Privacy")
                Spacer(Modifier.height(6.dp))
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val hhName = activeHh?.name ?: "Bayti"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { ReportExporter.shareJsonBackup(context, hhName, state.summaries) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) { Text(if (isAr) "نسخ احتياطي JSON" else "Backup JSON") }
                            OutlinedButton(
                                onClick = { ReportExporter.shareCsvReport(context, hhName, state.summaries, state.allCategories, state.allLocations, state.customUnits, isAr) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) { Text(if (isAr) "تصدير CSV" else "Export CSV") }
                        }
                        TextButton(onClick = { showPrivacy = true }) {
                            Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "سياسة الخصوصية وأمان البيانات" else "Privacy Policy & Data Safety")
                        }
                        if (isOwner && activeHh != null) {
                            OutlinedButton(
                                onClick = { confirmDeleteHh = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = ext.statusDanger)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "حذف المنزل الحالي" else "Delete Current Household", color = ext.statusDanger)
                            }
                        }
                        TextButton(onClick = { deleteConfirmInput = ""; confirmEraseLocal = true }) {
                            Text(
                                text = if (isAr) "مسح جميع البيانات المحلية" else "Erase All Local Data",
                                color = ext.statusDanger,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateHh) {
        SingleTextDialog(
            title = if (isAr) "إنشاء منزل جديد" else "Create New Household",
            label = if (isAr) "اسم المنزل (مثال: بيت العائلة)" else "Household name",
            initial = "",
            isArabic = isAr,
            onDismiss = { showCreateHh = false },
            onConfirm = { showCreateHh = false; viewModel.createHousehold(it) },
        )
    }
    if (showRenameHh && activeHh != null) {
        SingleTextDialog(
            title = if (isAr) "إعادة تسمية المنزل" else "Rename Household",
            label = if (isAr) "الاسم الجديد" else "New name",
            initial = activeHh.name,
            isArabic = isAr,
            onDismiss = { showRenameHh = false },
            onConfirm = { showRenameHh = false; viewModel.renameActiveHousehold(it) },
        )
    }
    customMetaType?.let { type ->
        AddCustomMetaDialog(
            type = type,
            isArabic = isAr,
            onDismiss = { customMetaType = null },
            onAddCategory = { a, e -> viewModel.addCustomCategory(a, e); customMetaType = null },
            onAddLocation = { a, e -> viewModel.addCustomLocation(a, e); customMetaType = null },
            onAddUnit = { a, e, sa, se, dim -> viewModel.addCustomUnit(a, e, sa, se, dim); customMetaType = null },
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(if (isAr) "الخصوصية وأمان البيانات" else "Privacy & Data Safety") },
            text = {
                Text(
                    if (isAr) "• يعمل التطبيق بالكامل بدون إنترنت وبدون الحاجة لتسجيل الدخول أو إنشاء حساب.\n• تُحفظ جميع منتجاتك وسجلاتك محلياً على جهازك فقط ولا يتم إرسالها لأي خادم.\n• تُستخدم الكاميرا والميكروفون فقط عند اختيارك لإرفاق صورة أو الإملاء الصوتي.\n• يمكنك تصدير نسخة احتياطية JSON/CSV أو مسح بياناتك المحلية في أي وقت."
                    else "• This app works completely offline with no sign-in or account required.\n• All inventory records stay locally on your device only and are never sent to any server.\n• Camera and microphone permissions are only requested when you attach a photo or dictate.\n• You can export a JSON/CSV backup or erase local data at any time."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(if (isAr) "حسناً" else "OK") } },
        )
    }
    if (confirmDeleteHh && activeHh != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteHh = false },
            title = { Text(if (isAr) "حذف المنزل؟" else "Delete Household?") },
            text = {
                Text(
                    if (isAr) "سيتم حذف \"${activeHh.name}\" وجميع منتجاته وسجلاته. لا يمكن التراجع."
                    else "This will delete \"${activeHh.name}\" and all its inventory records permanently."
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirmDeleteHh = false; viewModel.deleteActiveHousehold() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(if (isAr) "حذف نهائي" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteHh = false }) { Text(if (isAr) "إلغاء" else "Cancel") } },
        )
    }
    if (confirmEraseLocal) {
        val keyword = "DELETE"
        AlertDialog(
            onDismissRequest = { confirmEraseLocal = false },
            title = { Text(if (isAr) "تأكيد مسح البيانات المحلية" else "Confirm Local Data Erase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isAr) "اكتب DELETE للتأكيد النهائي على مسح جميع المنتجات والسجلات المحفوظة على هذا الجهاز:"
                        else "Type DELETE to permanently erase all inventory records stored on this device:"
                    )
                    OutlinedTextField(value = deleteConfirmInput, onValueChange = { deleteConfirmInput = it }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = deleteConfirmInput.trim().equals(keyword, ignoreCase = true),
                    onClick = {
                        confirmEraseLocal = false
                        viewModel.deleteAccount {
                            viewModel.showMessage(if (isAr) "تم مسح جميع البيانات المحلية بنجاح" else "All local data erased")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(if (isAr) "مسح البيانات" else "Erase Data") }
            },
            dismissButton = { TextButton(onClick = { confirmEraseLocal = false }) { Text(if (isAr) "إلغاء" else "Cancel") } },
        )
    }
}

@Composable
private fun SingleTextDialog(
    title: String,
    label: String,
    initial: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = {
            Button(enabled = value.isNotBlank(), onClick = { onConfirm(value.trim()) }) {
                Text(if (isArabic) "تأكيد" else "Confirm")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isArabic) "إلغاء" else "Cancel") } },
    )
}
