package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.credentials.CredentialManager
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutSafely
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.HouseholdRole
import com.example.ui.components.BaytiCard
import com.example.ui.components.EmeraldGradientButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.DateFormats
import com.example.util.NetworkUtils
import com.example.util.ReportExporter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    isFirebaseConfigured: Boolean = true,
    onBack: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val user = if (state.isLocalOfflineMode) null else runCatching { Firebase.auth.currentUser }.getOrNull()
    val activeHh = state.activeHousehold
    val myMember = state.members.firstOrNull { it.userId == state.currentUserId }
    val isOwner = activeHh?.ownerId == state.currentUserId

    var linkingGoogle by remember { mutableStateOf(false) }
    var showCreateHh by remember { mutableStateOf(false) }
    var showRenameHh by remember { mutableStateOf(false) }
    var showJoinHh by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var customMetaType by remember { mutableStateOf<String?>(null) }
    var confirmDeleteHh by remember { mutableStateOf(false) }
    var confirmDeleteAccount by remember { mutableStateOf(false) }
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
                    text = if (isAr) "الإعدادات والأسرة" else "Settings & Family",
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
            // Profile / Storage Mode Card
            item {
                if (state.isLocalOfflineMode) {
                    BaytiCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isAr) "الوضع المحلي (بدون إنترنت)" else "Local Offline Mode",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = if (isAr) "بياناتك محفوظة على هذا الجهاز فقط وتعمل في أي وقت بدون إنترنت."
                                        else "Your data is saved only on this device and works anytime offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            if (isFirebaseConfigured) {
                                EmeraldGradientButton(
                                    onClick = {
                                        if (linkingGoogle) return@EmeraldGradientButton
                                        if (!NetworkUtils.isOnline(context)) {
                                            viewModel.showMessage(
                                                if (isAr) "اتصل بالإنترنت أولاً لربط حساب Google. جميع بياناتك محفوظة محلياً بأمان."
                                                else "Connect to the internet first to link Google. Your data stays safe locally."
                                            )
                                            return@EmeraldGradientButton
                                        }
                                        linkingGoogle = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                linkingGoogle = false
                                                viewModel.showMessage(if (isAr) "تم ربط حساب Google بنجاح" else "Google account connected")
                                            },
                                            onAuthError = { msg ->
                                                linkingGoogle = false
                                                viewModel.showMessage(msg)
                                            },
                                            scope = scope,
                                            onAuthCancelled = {
                                                linkingGoogle = false
                                            },
                                        )
                                    },
                                    enabled = !linkingGoogle,
                                    height = 48.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.fillMaxWidth().testTag("settings_connect_google_btn"),
                                ) {
                                    if (linkingGoogle) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (isAr) "جارٍ الربط بحساب Google..." else "Connecting Google...",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                "G",
                                                color = Color(0xFF0A663B),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (isAr) "ربط حساب Google للمزامنة (اختياري)" else "Link Google for Cloud Sync (Optional)",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user?.displayName?.takeIf { it.isNotBlank() } ?: (if (isAr) "مستخدم Google" else "Google User"),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = user?.email.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    signOutSafely(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        beforeSignOut = { viewModel.prepareForSignOut() },
                                    )
                                },
                                modifier = Modifier.testTag("settings_sign_out_btn"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "خروج" else "Sign Out")
                            }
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

                        if (state.isLocalOfflineMode) {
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
                        } else {
                            OutlinedButton(
                                onClick = viewModel::triggerManualSync,
                                modifier = Modifier.fillMaxWidth().testTag("settings_sync_now_btn"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "مزامنة الآن مع السحابة (${state.syncStatus.name})" else "Sync Now (${state.syncStatus.name})")
                            }
                        }
                    }
                }
            }

            // Shared Family Households
            item {
                SectionHeader(
                    title = if (state.isLocalOfflineMode) {
                        if (isAr) "إدارة المنازل" else "Households"
                    } else {
                        if (isAr) "المنازل والمشاركة العائلية" else "Family & Shared Households"
                    }
                )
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
                                            text = if (state.isLocalOfflineMode) {
                                                if (isAr) "اسم المنزل الحالي" else "Current Household"
                                            } else {
                                                if (isAr) "رمز دعوة العائلة السري" else "Family Invite Code"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = if (state.isLocalOfflineMode) activeHh.name else activeHh.inviteCode,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row {
                                        if (!state.isLocalOfflineMode) {
                                            IconButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("Bayti Invite Code", activeHh.inviteCode))
                                                    viewModel.showMessage(if (isAr) "تم نسخ رمز الدعوة" else "Invite code copied")
                                                }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                                            }
                                            IconButton(
                                                onClick = {
                                                    val text = if (isAr) "انضم إلى منزلنا \"${activeHh.name}\" في تطبيق مخزون بيتي باستخدام الرمز: ${activeHh.inviteCode}"
                                                    else "Join our household \"${activeHh.name}\" on Bayti Stock with invite code: ${activeHh.inviteCode}"
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, text)
                                                    }
                                                    context.startActivity(Intent.createChooser(intent, "Invite"))
                                                }
                                            ) {
                                                Icon(Icons.Rounded.Share, contentDescription = "Share")
                                            }
                                        }
                                        if (isOwner) {
                                            IconButton(onClick = { showRenameHh = true }) {
                                                Icon(Icons.Rounded.Edit, contentDescription = if (isAr) "إعادة التسمية" else "Rename")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showCreateHh = true },
                                modifier = Modifier.weight(1f).testTag("settings_create_hh_btn"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isAr) "إضافة منزل جديد" else "Create Household", maxLines = 1)
                            }
                            if (!state.isLocalOfflineMode) {
                                Button(
                                    onClick = { showJoinHh = true },
                                    modifier = Modifier.weight(1f).testTag("settings_join_hh_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "انضمام برمز" else "Join Code", maxLines = 1)
                                }
                            }
                        }

                        if (state.isLocalOfflineMode) {
                            Text(
                                text = if (isAr) "المشاركة العائلية عبر رمز الدعوة متاحة اختيارياً بعد ربط حساب Google أعلاه."
                                else "Family sharing via invite code is optionally available after linking a Google account above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            if (state.members.isNotEmpty()) {
                                Text(
                                    text = if (isAr) "أفراد المنزل (${state.members.size})" else "Household Members (${state.members.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                state.members.forEach { m ->
                                    var menuOpen by remember(m.id) { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Text(m.displayName, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Box {
                                            StatusPill(
                                                text = m.role.displayName(isAr),
                                                textColor = MaterialTheme.colorScheme.primary,
                                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                            )
                                            if (isOwner && m.userId != state.currentUserId) {
                                                TextButton(onClick = { menuOpen = true }) {
                                                    Text(if (isAr) "تغيير" else "Role", style = MaterialTheme.typography.labelSmall)
                                                }
                                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                                    listOf(HouseholdRole.ADMIN, HouseholdRole.MEMBER, HouseholdRole.GUEST).forEach { r ->
                                                        DropdownMenuItem(
                                                            text = { Text(r.displayName(isAr)) },
                                                            onClick = {
                                                                menuOpen = false
                                                                viewModel.updateMemberRole(m.userId, r)
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (isOwner || myMember?.role == HouseholdRole.ADMIN) {
                                OutlinedButton(
                                    onClick = viewModel::syncMemberAccess,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(if (isAr) "مزامنة صلاحيات الأعضاء على جميع السجلات" else "Sync Member Access to All Records")
                                }
                            }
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
                        TextButton(onClick = { deleteConfirmInput = ""; confirmDeleteAccount = true }) {
                            Text(
                                text = if (state.isLocalOfflineMode) {
                                    if (isAr) "مسح جميع البيانات المحلية" else "Erase All Local Data"
                                } else {
                                    if (isAr) "حذف الحساب وجميع البيانات نهائياً" else "Delete Account & All Data"
                                },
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
            title = if (isAr) "إنشاء منزل مشترك جديد" else "Create New Household",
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
    if (showJoinHh) {
        SingleTextDialog(
            title = if (isAr) "الانضمام لمنزل برمز الدعوة" else "Join Household by Code",
            label = if (isAr) "أدخل رمز الدعوة (مثال: A1B2C3D4)" else "Enter invite code",
            initial = "",
            isArabic = isAr,
            onDismiss = { showJoinHh = false },
            onConfirm = { showJoinHh = false; viewModel.joinHousehold(it) },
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
                    if (isAr) "• يعمل التطبيق بدون إنترنت وتحفظ جميع بيانات مخزونك محلياً على جهازك فقط.\n• ربط حساب Google اختياري بالكامل للمزامنة السحابية ومشاركة العائلة، وتُحمى بياناتك بقواعد أمان صارمة.\n• تُستخدم الكاميرا والميكروفون فقط عند طلبك المباشر لتحليل المنتجات أو الإملاء الصوتي.\n• يمكنك تصدير نسخة احتياطية JSON/CSV أو مسح بياناتك في أي وقت."
                    else "• The app works offline and stores all inventory data locally on your device.\n• Connecting a Google account is completely optional for cloud sync and family sharing, protected by strict security rules.\n• Camera and microphone permissions are only requested when you scan or speak.\n• You can export a JSON/CSV backup or erase your data at any time."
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
    if (confirmDeleteAccount) {
        val keyword = "DELETE"
        AlertDialog(
            onDismissRequest = { confirmDeleteAccount = false },
            title = {
                Text(
                    if (state.isLocalOfflineMode) {
                        if (isAr) "تأكيد مسح البيانات المحلية" else "Confirm Local Data Erase"
                    } else {
                        if (isAr) "تأكيد حذف الحساب" else "Confirm Account Deletion"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (state.isLocalOfflineMode) {
                            if (isAr) "اكتب DELETE للتأكيد النهائي على مسح جميع المنتجات والسجلات المحفوظة على هذا الجهاز:"
                            else "Type DELETE to permanently erase all inventory records stored on this device:"
                        } else {
                            if (isAr) "اكتب DELETE للتأكيد النهائي على حذف حسابك وبياناتك:"
                            else "Type DELETE to permanently delete your account and data:"
                        }
                    )
                    OutlinedTextField(value = deleteConfirmInput, onValueChange = { deleteConfirmInput = it }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = deleteConfirmInput.trim().equals(keyword, ignoreCase = true),
                    onClick = {
                        confirmDeleteAccount = false
                        viewModel.deleteAccount {
                            if (!state.isLocalOfflineMode) {
                                signOutSafely(credentialManager, scope, beforeSignOut = { viewModel.prepareForSignOut() })
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(
                        if (state.isLocalOfflineMode) {
                            if (isAr) "مسح البيانات" else "Erase Data"
                        } else {
                            if (isAr) "حذف الحساب" else "Delete Account"
                        }
                    )
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAccount = false }) { Text(if (isAr) "إلغاء" else "Cancel") } },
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
