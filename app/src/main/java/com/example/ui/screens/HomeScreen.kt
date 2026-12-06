package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.CategoryDef
import com.example.domain.model.SyncStatus
import com.example.ui.components.BaytiCard
import com.example.ui.components.DepletionPill
import com.example.ui.components.QuickActionTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryIcon
import com.example.ui.components.categoryTint
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState

enum class AddStartMode { BULK, VOICE, CAMERA, MANUAL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: BaytiUiState,
    onOpenAdd: (AddStartMode) -> Unit,
    onOpenInventory: (categoryId: String?) -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenQuickConsume: () -> Unit,
    onOpenShopping: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissFirstMinute: () -> Unit,
    onClearError: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val daily = state.dailyReport
    val currency = CatalogDefaults.findCurrency(state.activeCurrency).symbol(isAr)
    var showAllCategories by remember { mutableStateOf(false) }

    val countsByCategory = remember(state.summaries) {
        state.summaries.groupingBy { it.product.categoryId }.eachCount()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        // Curved Deep Emerald Header matching the brand mockup
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Top Bar Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("home_settings_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = if (isAr) "الإعدادات والحساب" else "Settings & Account",
                                tint = Color.White,
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isAr) "مخزون بيتي" else "Bayti Stock",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val syncIcon = when (state.syncStatus) {
                                    SyncStatus.SYNCED -> Icons.Rounded.CloudDone
                                    SyncStatus.SYNCING -> Icons.Rounded.Sync
                                    SyncStatus.OFFLINE, SyncStatus.ERROR -> Icons.Rounded.CloudOff
                                }
                                Icon(
                                    syncIcon,
                                    contentDescription = state.syncStatus.name,
                                    tint = ext.goldBright,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = state.activeHousehold?.name
                                        ?: if (isAr) "كل ما تحتاجه في مكان واحد" else "Everything in one place",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenAlerts,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("home_alerts_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (state.alerts.isNotEmpty()) {
                                        Badge(containerColor = ext.statusDanger) {
                                            Text(
                                                text = state.alerts.size.coerceAtMost(99).toString(),
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Notifications,
                                    contentDescription = if (isAr) "التنبيهات" else "Alerts",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    // Hero "كم بقي في بيتك؟" Card inside header
                    Surface(
                        onClick = { onOpenInventory(null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_hero_card"),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ext.goldBright.copy(alpha = 0.40f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isAr) "مجموع المخزون الحالي" else "Current Home Stock",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = daily.totalProducts.toString(),
                                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White,
                                    )
                                    Text(
                                        text = if (isAr) "صنف  •  ${daily.totalOpenPackages} عبوة"
                                        else "items  •  ${daily.totalOpenPackages} pkgs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.goldBright,
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }
                                Text(
                                    text = if (isAr) "إنفاق الشهر: ${MeasurementEngine.formatQuantity(daily.spentThisMonth, 2)} $currency"
                                    else "Monthly spend: ${MeasurementEngine.formatQuantity(daily.spentThisMonth, 2)} $currency",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.80f),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(ext.goldBright.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = ext.goldBright,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                    }

                    // Dual Metric Pills (mock-up inspired)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HeroStatMiniCard(
                            modifier = Modifier.weight(1f),
                            label = if (isAr) "يكفي بمتوسط" else "Avg. Coverage",
                            value = daily.averageCoverageDays?.let {
                                if (isAr) "$it يوم" else "$it days"
                            } ?: if (isAr) "غير محسوب" else "No rate",
                            icon = Icons.Rounded.CalendarMonth,
                            tint = ext.vibrantAccent,
                        )
                        HeroStatMiniCard(
                            modifier = Modifier.weight(1f),
                            label = if (isAr) "عمليات اليوم" else "Consumed Today",
                            value = if (isAr) "${daily.consumedTodayCount} استهلاك" else "${daily.consumedTodayCount} logged",
                            icon = Icons.Rounded.TrendingDown,
                            tint = ext.gold,
                        )
                    }

                    Spacer(Modifier.height(2.dp))
                }
            }
        }

        // Offline / error banner if active
        if (!state.errorBanner.isNullOrBlank()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = ext.statusWarnBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.statusWarn)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.errorBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.statusWarn,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onClearError, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = ext.statusWarn, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Search Bar Shortcut -> Inventory
        item {
            Surface(
                onClick = { onOpenInventory(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(52.dp)
                    .testTag("home_search_bar"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (isAr) "ابحث عن أي منتج في بيتك..." else "Search for any item at home...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // First-Minute Experience Card (Section 3: prominent when empty or not dismissed)
        if (state.summaries.isEmpty() || !state.prefs.seenFirstMinuteBanner) {
            item {
                FirstMinuteOnboardingCard(
                    isArabic = isAr,
                    showDismiss = state.summaries.isNotEmpty(),
                    onDismiss = onDismissFirstMinute,
                    onOpenAdd = onOpenAdd,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        // Quick Actions (6 core workflows)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(title = if (isAr) "إجراءات سريعة" else "Quick Actions")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = if (isAr) "سجّل كل ما في بيتي" else "Register All Items",
                        subtitle = if (isAr) "إدخال شامل ذكي" else "Bulk AI entry",
                        icon = Icons.Rounded.AutoAwesome,
                        tint = MaterialTheme.colorScheme.primary,
                        highlighted = true,
                        onClick = { onOpenAdd(AddStartMode.BULK) },
                        modifier = Modifier.weight(1f).testTag("qa_bulk_add"),
                    )
                    QuickActionTile(
                        title = if (isAr) "اسأل مساعد بيتي" else "Ask Bayti AI",
                        subtitle = if (isAr) "كم بقي؟ وكم يكفي؟" else "Live stock chat",
                        icon = Icons.Rounded.SmartToy,
                        tint = ext.vibrantAccent,
                        onClick = onOpenAssistant,
                        modifier = Modifier.weight(1f).testTag("qa_assistant"),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = if (isAr) "تصوير وباركود" else "Camera & Barcode",
                        subtitle = if (isAr) "منتج أو فاتورة" else "Scan items & receipts",
                        icon = Icons.Rounded.CameraAlt,
                        tint = ext.gold,
                        onClick = { onOpenAdd(AddStartMode.CAMERA) },
                        modifier = Modifier.weight(1f).testTag("qa_camera"),
                    )
                    QuickActionTile(
                        title = if (isAr) "استهلاك اليوم السريع" else "Quick Consume",
                        subtitle = if (isAr) "خصم بضغطة أو صوت" else "1-tap or voice log",
                        icon = Icons.Rounded.RemoveCircleOutline,
                        tint = ext.statusDanger,
                        onClick = onOpenQuickConsume,
                        modifier = Modifier.weight(1f).testTag("qa_quick_consume"),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = if (isAr) "إضافة يدوية" else "Add Manually",
                        subtitle = if (isAr) "عبوات وصلاحية" else "Packages & expiry",
                        icon = Icons.Rounded.AddCircle,
                        tint = ext.statusInfo,
                        onClick = { onOpenAdd(AddStartMode.MANUAL) },
                        modifier = Modifier.weight(1f).testTag("qa_manual"),
                    )
                    QuickActionTile(
                        title = if (isAr) "قائمة المشتريات" else "Shopping List",
                        subtitle = if (isAr) "${state.shoppingSuggestions.size} مقترح ذكي"
                        else "${state.shoppingSuggestions.size} smart picks",
                        icon = Icons.Rounded.ShoppingCart,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onOpenShopping,
                        modifier = Modifier.weight(1f).testTag("qa_shopping"),
                    )
                }
            }
        }

        // Categories Grid Preview (6 tiles + All Categories sheet)
        item {
            val previewCats = remember(state.allCategories, countsByCategory) {
                state.allCategories.sortedByDescending { countsByCategory[it.id] ?: 0 }.take(6)
            }
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(
                    title = if (isAr) "الفئات المنزلية" else "Categories",
                    actionLabel = if (isAr) "عرض الكل (${state.allCategories.size})" else "See All (${state.allCategories.size})",
                    onAction = { showAllCategories = true },
                )
                for (rowChunk in previewCats.chunked(3)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowChunk.forEach { cat ->
                            CategoryTileCard(
                                cat = cat,
                                count = countsByCategory[cat.id] ?: 0,
                                isArabic = isAr,
                                onClick = { onOpenInventory(cat.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowChunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        // Daily Home Report Summary ("ملخص منزلك اليوم")
        if (state.summaries.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = if (isAr) "ملخص منزلك اليوم" else "Today's Home Summary",
                        actionLabel = if (isAr) "التنبيهات (${state.alerts.size})" else "Alerts (${state.alerts.size})",
                        onAction = onOpenAlerts,
                    )
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MiniSummaryKpi(
                                    label = if (isAr) "أُضيف اليوم" else "Added",
                                    value = daily.addedTodayCount.toString(),
                                    color = ext.statusOk,
                                )
                                MiniSummaryKpi(
                                    label = if (isAr) "منخفض" else "Low",
                                    value = daily.lowStockCount.toString(),
                                    color = ext.statusWarn,
                                )
                                MiniSummaryKpi(
                                    label = if (isAr) "قرب انتهاؤه" else "Expiring",
                                    value = daily.expiringSoonCount.toString(),
                                    color = ext.statusWarn,
                                )
                                MiniSummaryKpi(
                                    label = if (isAr) "نفد / منتهي" else "Critical",
                                    value = (daily.outOfStockCount + daily.expiredCount).toString(),
                                    color = ext.statusDanger,
                                )
                            }

                            if (daily.attentionProducts.isNotEmpty()) {
                                Text(
                                    text = if (isAr) "منتجات تحتاج انتباهك" else "Needs Attention",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                daily.attentionProducts.take(4).forEach { summary ->
                                    val p = summary.product
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                            .clickable { onOpenProduct(p.id) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = p.displayName(isAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isAr, state.customUnits),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        DepletionPill(summary, isAr)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAllCategories) {
        ModalBottomSheet(
            onDismissRequest = { showAllCategories = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (isAr) "جميع الفئات المنزلية" else "All Categories",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(state.allCategories, key = { it.id }) { cat ->
                        CategoryTileCard(
                            cat = cat,
                            count = countsByCategory[cat.id] ?: 0,
                            isArabic = isAr,
                            onClick = {
                                showAllCategories = false
                                onOpenInventory(cat.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatMiniCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    value,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FirstMinuteOnboardingCard(
    isArabic: Boolean,
    showDismiss: Boolean,
    onDismiss: () -> Unit,
    onOpenAdd: (AddStartMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    BaytiCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isArabic) "أهلاً بك في مخزون بيتي" else "Welcome to Bayti Stock",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = if (isArabic) "دعنا نتعرف على الأشياء الموجودة في منزلك."
                        else "Let's get to know everything inside your home.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
                if (showDismiss) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Primary featured CTA: "سجّل كل ما في بيتي"
            Button(
                onClick = { onOpenAdd(AddStartMode.BULK) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("first_minute_register_all_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.goldBright)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "سجّل كل ما في بيتي" else "Register Everything in My Home",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            // 4 Large First-Minute Options: Speak, Write, Photograph, Add Manually
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FirstMinuteChip(
                    label = if (isArabic) "تحدّث" else "Speak",
                    icon = Icons.Rounded.Mic,
                    onClick = { onOpenAdd(AddStartMode.VOICE) },
                    modifier = Modifier.weight(1f).testTag("first_min_speak"),
                )
                FirstMinuteChip(
                    label = if (isArabic) "اكتب" else "Write",
                    icon = Icons.Rounded.EditNote,
                    onClick = { onOpenAdd(AddStartMode.BULK) },
                    modifier = Modifier.weight(1f).testTag("first_min_write"),
                )
                FirstMinuteChip(
                    label = if (isArabic) "صوّر" else "Photo",
                    icon = Icons.Rounded.CameraAlt,
                    onClick = { onOpenAdd(AddStartMode.CAMERA) },
                    modifier = Modifier.weight(1f).testTag("first_min_photo"),
                )
                FirstMinuteChip(
                    label = if (isArabic) "يدوياً" else "Manual",
                    icon = Icons.Rounded.AddCircle,
                    onClick = { onOpenAdd(AddStartMode.MANUAL) },
                    modifier = Modifier.weight(1f).testTag("first_min_manual"),
                )
            }
        }
    }
}

@Composable
private fun FirstMinuteChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(68.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalBaytiColors.current.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CategoryTileCard(
    cat: CategoryDef,
    count: Int,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = categoryTint(cat.id)
    BaytiCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    categoryIcon(cat.iconKey),
                    contentDescription = cat.displayName(isArabic),
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = cat.displayName(isArabic),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (isArabic) "$count صنف" else "$count items",
                style = MaterialTheme.typography.labelSmall,
                color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MiniSummaryKpi(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
