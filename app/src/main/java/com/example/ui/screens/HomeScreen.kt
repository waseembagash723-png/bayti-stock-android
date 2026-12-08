package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CategoryDef
import com.example.domain.model.ShoppingStatus
import com.example.domain.model.SyncStatus
import com.example.ui.components.BaytiCard
import com.example.ui.components.CategoryArtwork
import com.example.ui.components.DepletionPill
import com.example.ui.components.EmeraldGradientButton
import com.example.ui.components.ProductArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState

enum class AddStartMode { BULK, VOICE, CAMERA, MANUAL }

private data class HomeShowcaseCategory(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val drawableRes: Int?,
    val openSheet: Boolean = false,
)

private val MockupHomeCategories = listOf(
    HomeShowcaseCategory("FOOD", "مواد غذائية", "Food", R.drawable.img_cat_food),
    HomeShowcaseCategory("DRINKS", "مشروبات", "Drinks", R.drawable.img_cat_drinks),
    HomeShowcaseCategory("CLEANING", "منظفات", "Cleaning", R.drawable.img_cat_cleaning),
    HomeShowcaseCategory("BATHROOM", "مستلزمات", "Supplies", R.drawable.img_cat_supplies),
    HomeShowcaseCategory("TOOLS", "أدوات منزلية", "Household", R.drawable.img_cat_household),
    HomeShowcaseCategory("OTHER", "أخرى", "More", null, openSheet = true),
)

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
    onOpenGuide: () -> Unit = {},
    onDismissFirstMinute: () -> Unit,
    onClearError: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val daily = state.dailyReport
    var showAllCategories by remember { mutableStateOf(false) }

    val countsByCategory = remember(state.summaries) {
        state.summaries.groupingBy { it.product.categoryId }.eachCount()
    }

    val totalDailyRate = remember(state.summaries) {
        state.summaries.sumOf { it.prediction.dailyConsumption.coerceAtLeast(0.0) }
    }

    val pendingShoppingCount = remember(state.shoppingItems) {
        state.shoppingItems.count { it.status == ShoppingStatus.PENDING }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 92.dp),
    ) {
        // Deep Glossy Emerald Top Header + Floating Cardboard-Box Hero Card (Mockup Phone #2)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                    .statusBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Top Bar Row: Bell (start in RTL) | مخزون بيتي | Profile (end in RTL)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onOpenAlerts,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_alerts_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (state.alerts.isNotEmpty()) {
                                        Badge(containerColor = Color(0xFFE53935)) {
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
                                    modifier = Modifier.size(27.dp),
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isAr) "مخزون بيتي" else "Bayti Stock",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 23.sp,
                                ),
                                color = Color.White,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                val (statusIcon, statusText) = when {
                                    state.isLocalOfflineMode -> Icons.Rounded.OfflinePin to (
                                        if (isAr) "محفوظ على جهازك • بدون إنترنت" else "Saved on device · Offline"
                                    )
                                    state.syncStatus == SyncStatus.SYNCED -> Icons.Rounded.CloudDone to (
                                        if (isAr) "متزامن مع حسابك" else "Synced with your account"
                                    )
                                    state.syncStatus == SyncStatus.SYNCING -> Icons.Rounded.Sync to (
                                        if (isAr) "جارٍ المزامنة..." else "Syncing..."
                                    )
                                    else -> Icons.Rounded.OfflinePin to (
                                        if (isAr) "وضع بدون إنترنت • يُحفظ محلياً" else "Offline mode · Saved locally"
                                    )
                                }
                                Icon(
                                    statusIcon,
                                    contentDescription = statusText,
                                    tint = ext.goldBright,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.90f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_settings_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1AA35B))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = if (isAr) "الإعدادات والحساب" else "Settings & Account",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    // Glossy Emerald Hero Card ("مجموع المخزون الحالي" + 3D Cardboard Box)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(10.dp, RoundedCornerShape(22.dp), spotColor = Color.Black.copy(alpha = 0.35f))
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(ext.heroCardStart, ext.heroCardEnd)
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))
                                ),
                                shape = RoundedCornerShape(22.dp),
                            )
                            .clickable { onOpenInventory(null) }
                            .testTag("home_hero_card")
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_box),
                                contentDescription = if (isAr) "صندوق المخزون" else "Inventory box",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(84.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = if (isAr) "مجموع المخزون الحالي" else "Current Home Stock",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White.copy(alpha = 0.94f),
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (isAr) "صنف" else "items",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White.copy(alpha = 0.90f),
                                        modifier = Modifier.padding(bottom = 7.dp),
                                    )
                                    Text(
                                        text = daily.totalProducts.toString(),
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 44.sp,
                                        ),
                                        color = Color.White,
                                    )
                                }
                                if (daily.totalOpenPackages > 0) {
                                    Text(
                                        text = if (isAr) "${daily.totalOpenPackages} عبوة نشطة"
                                        else "${daily.totalOpenPackages} active packages",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.goldBright,
                                    )
                                }
                            }
                        }
                    }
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

        // Dual Soft Metric Cards ("المستهلك اليومي" + "يكفي لمدة" with green calendar icon — Mockup Phone #2)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = onOpenQuickConsume,
                    modifier = Modifier.weight(1f).height(104.dp).testTag("home_metric_daily"),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, ext.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (isAr) "المستهلك اليومي" else "Daily Usage",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val primaryValue = if (totalDailyRate > 0.0) {
                                MeasurementEngine.formatQuantity(totalDailyRate, 1)
                            } else {
                                daily.consumedTodayCount.toString()
                            }
                            Text(
                                text = primaryValue,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = if (totalDailyRate > 0.0) {
                                    if (isAr) "وحدة/يوم" else "unit/d"
                                } else {
                                    if (isAr) "اليوم" else "today"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 5.dp),
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = if (isAr) "اضغط لخصم استخدام اليوم" else "Tap to log today's use",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    onClick = { onOpenInventory(null) },
                    modifier = Modifier.weight(1f).height(104.dp).testTag("home_metric_coverage"),
                    shape = RoundedCornerShape(20.dp),
                    color = ext.metricTileBg,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, ext.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (isAr) "يكفي لمدة" else "Lasts For",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = ext.vibrantAccent,
                                modifier = Modifier.size(23.dp),
                            )
                            Text(
                                text = daily.averageCoverageDays?.let {
                                    if (isAr) "$it يوم" else "$it days"
                                } ?: if (isAr) "— يوم" else "— days",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isAr) "متوسط كفاية مخزونك" else "Average stock coverage",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Clean Pill Search Bar ("البحث عن منتج..." — Mockup Phone #2)
        item {
            Surface(
                onClick = { onOpenInventory(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
                    .testTag("home_search_bar"),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, ext.cardBorder),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isAr) "البحث عن منتج..." else "Search for a product...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = if (isAr) "بحث" else "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // Signature 3×2 Category Grid with Crisp 3D Illustrations (Mockup Phone #2)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (rowChunk in MockupHomeCategories.chunked(3)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowChunk.forEach { item ->
                            val count = if (item.openSheet) state.summaries.size else (countsByCategory[item.id] ?: 0)
                            Surface(
                                onClick = {
                                    if (item.openSheet) showAllCategories = true
                                    else onOpenInventory(item.id)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(114.dp)
                                    .testTag("home_cat_${item.id.lowercase()}"),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, ext.cardBorder),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    if (item.drawableRes != null) {
                                        Image(
                                            painter = painterResource(id = item.drawableRes),
                                            contentDescription = if (isAr) item.labelAr else item.labelEn,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(56.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .background(ext.metricTileBg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Rounded.MoreHoriz,
                                                contentDescription = if (isAr) item.labelAr else item.labelEn,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(30.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (isAr) item.labelAr else item.labelEn,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (count > 0 && !item.openSheet) {
                                        Text(
                                            text = if (isAr) "$count صنف" else "$count",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Clean, organized 2×2 Quick Actions grid so every core task is obvious at a glance
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader(
                    title = if (isAr) "إجراءات سريعة" else "Quick Actions",
                    actionLabel = if (isAr) "دليل سريع ؟" else "Quick Guide",
                    onAction = onOpenGuide,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        title = if (isAr) "إضافة منتج" else "Add Item",
                        subtitle = if (isAr) "يدوي أو بالكتابة" else "Manual or list",
                        icon = Icons.Rounded.AddCircle,
                        tint = ext.vibrantAccent,
                        onClick = { onOpenAdd(AddStartMode.MANUAL) },
                        modifier = Modifier.weight(1f).testTag("qa_manual"),
                    )
                    QuickActionTile(
                        title = if (isAr) "استهلاك اليوم" else "Daily Usage",
                        subtitle = if (isAr) "خصم سريع بضغطة" else "1-tap deduct",
                        icon = Icons.Rounded.Bolt,
                        tint = ext.statusWarn,
                        onClick = onOpenQuickConsume,
                        modifier = Modifier.weight(1f).testTag("qa_quick_consume"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(
                        title = if (isAr) "قائمة المشتريات" else "Shopping List",
                        subtitle = if (pendingShoppingCount > 0) {
                            if (isAr) "$pendingShoppingCount صنف للشراء" else "$pendingShoppingCount pending"
                        } else {
                            if (isAr) "النواقص المقترحة" else "Needed items"
                        },
                        icon = Icons.Rounded.ShoppingCart,
                        tint = ext.statusInfo,
                        badgeCount = pendingShoppingCount,
                        onClick = onOpenShopping,
                        modifier = Modifier.weight(1f).testTag("qa_shopping"),
                    )
                    QuickActionTile(
                        title = if (isAr) "اسأل عن مخزونك" else "Ask Stock",
                        subtitle = if (isAr) "إجابة فورية محلياً" else "Instant answers",
                        icon = Icons.Rounded.SmartToy,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onOpenAssistant,
                        modifier = Modifier.weight(1f).testTag("qa_assistant"),
                    )
                }
            }
        }

        // First-Minute Onboarding Card when empty or not dismissed
        if (state.summaries.isEmpty() || !state.prefs.seenFirstMinuteBanner) {
            item {
                Spacer(Modifier.height(16.dp))
                FirstMinuteOnboardingCard(
                    isArabic = isAr,
                    showDismiss = state.summaries.isNotEmpty(),
                    onDismiss = onDismissFirstMinute,
                    onOpenAdd = onOpenAdd,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        // Needs Attention & Daily Summary (real user inventory)
        if (state.summaries.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionHeader(
                        title = if (isAr) "ملخص منزلك اليوم" else "Today's Home Summary",
                        actionLabel = if (isAr) "قائمة المخزون ←" else "View All",
                        onAction = { onOpenInventory(null) },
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
                                MiniSummaryKpi(if (isAr) "أُضيف اليوم" else "Added", daily.addedTodayCount.toString(), ext.statusOk)
                                MiniSummaryKpi(if (isAr) "منخفض" else "Low", daily.lowStockCount.toString(), ext.statusWarn)
                                MiniSummaryKpi(if (isAr) "قرب انتهاؤه" else "Expiring", daily.expiringSoonCount.toString(), ext.statusWarn)
                                MiniSummaryKpi(if (isAr) "نفد / منتهي" else "Critical", (daily.outOfStockCount + daily.expiredCount).toString(), ext.statusDanger)
                            }

                            if (daily.attentionProducts.isNotEmpty()) {
                                Text(
                                    text = if (isAr) "منتجات تحتاج انتباهك" else "Needs Attention",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                daily.attentionProducts.take(4).forEach { summary ->
                                    val p = summary.product
                                    val cat = state.allCategories.firstOrNull { it.id == p.categoryId }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ext.metricTileBg)
                                            .clickable { onOpenProduct(p.id) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ProductArtwork(
                                            nameAr = p.nameAr,
                                            nameEn = p.nameEn,
                                            categoryId = p.categoryId,
                                            iconKey = cat?.iconKey ?: "inventory",
                                            contentDescription = p.displayName(isAr),
                                            size = 38.dp,
                                        )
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

    // "جميع الفئات / All Categories" Rich Deep-Emerald Bottom Sheet (Matches bottom-right mockup card!)
    if (showAllCategories) {
        ModalBottomSheet(
            onDismissRequest = { showAllCategories = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ext.headerEnd,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 6.dp)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.35f))
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isAr) "جميع الفئات" else "All Categories",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                    Text(
                        text = if (isAr) "All Categories (${state.allCategories.size})" else "${state.allCategories.size} Categories",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.80f),
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    items(state.allCategories, key = { it.id }) { cat ->
                        AllCategorySheetCard(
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
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
) {
    val ext = LocalBaytiColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(74.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (badgeCount > 0) {
                        Surface(shape = CircleShape, color = tint) {
                            Text(
                                text = badgeCount.coerceAtMost(99).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.vibrantAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isArabic) "كيف تبدأ في 3 خطوات بسيطة" else "Get Started in 3 Easy Steps",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (isArabic) "يعمل بالكامل بدون إنترنت ويُحفظ تلقائياً على جهازك"
                            else "Works completely offline and saves automatically",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                        )
                    }
                }
                if (showDismiss) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OnboardingStepItem(
                    number = "1",
                    title = if (isArabic) "أضف أغراض بيتك" else "Add your home items",
                    subtitle = if (isArabic) "سجّل المنتج وكميته يدوياً أو اكتب قائمة دفعة واحدة" else "Add manually or write a list at once",
                )
                OnboardingStepItem(
                    number = "2",
                    title = if (isArabic) "سجّل استهلاكك اليومي" else "Log daily usage",
                    subtitle = if (isArabic) "اخصم ما تستخدمه ليحسب التطبيق كم يوماً سيكفيك" else "Deduct what you use to predict coverage days",
                )
                OnboardingStepItem(
                    number = "3",
                    title = if (isArabic) "احصل على تنبيهات قبل النفاد" else "Get alerts before running out",
                    subtitle = if (isArabic) "تذكيرات الصلاحية وقائمة المشتريات والتقارير تلقائياً" else "Expiry reminders, shopping list & reports",
                )
            }

            EmeraldGradientButton(
                onClick = { onOpenAdd(AddStartMode.MANUAL) },
                height = 52.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.fillMaxWidth().testTag("first_minute_register_all_button"),
            ) {
                Icon(Icons.Rounded.AddCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "أضف أول منتج الآن" else "Add Your First Item",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                )
            }

            Surface(
                onClick = { onOpenAdd(AddStartMode.BULK) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("first_min_write"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "إضافة عدة منتجات بالكتابة (بدون إنترنت)" else "Add multiple items by typing (offline)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepItem(
    number: String,
    title: String,
    subtitle: String,
) {
    val ext = LocalBaytiColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ext.vibrantAccent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AllCategorySheetCard(
    cat: CategoryDef,
    count: Int,
    isArabic: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(112.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CategoryArtwork(
                categoryId = cat.id,
                iconKey = cat.iconKey,
                contentDescription = cat.displayName(isArabic),
                size = 50.dp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = cat.displayName(isArabic),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF112218),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (isArabic) "$count صنف" else "$count items",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (count > 0) Color(0xFF0E7D45) else Color(0xFF6B7B72),
            )
        }
    }
}

@Composable
private fun MiniSummaryKpi(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
