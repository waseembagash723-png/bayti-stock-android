package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ai.BaytiAiService
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.getFirebaseAuthOrNull
import com.example.data.firebase.resolveDefaultWebClientId
import com.example.data.local.BaytiDatabase
import com.example.data.local.SettingsStore
import com.example.data.local.UserPrefs
import com.example.data.remote.BarcodeLookupRepository
import com.example.data.repository.HouseholdRepository
import com.example.data.repository.InventoryRepository
import com.example.domain.model.ShoppingStatus
import com.example.ui.components.BaytiBrandEmblem
import com.example.ui.screens.AddHubScreen
import com.example.ui.screens.AddStartMode
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.QuickConsumeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShoppingScreen
import com.example.ui.theme.BaytiStockTheme
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiViewModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_ADD = "add"
const val ROUTE_SHOPPING = "shopping"
const val ROUTE_REPORTS = "reports"
const val ROUTE_PRODUCT_DETAIL = "product_detail/{productId}"
const val ROUTE_ASSISTANT = "assistant"
const val ROUTE_QUICK_CONSUME = "quick_consume"
const val ROUTE_ALERTS = "alerts"
const val ROUTE_SETTINGS = "settings"
private const val ACTION_MORE = "__more__"

private data class BottomTab(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

/**
 * Exact 4-tab bottom navigation order matching the reference mockup (RTL: Right -> Left):
 * الرئيسية | التقارير | التنبيهات | المزيد
 */
private val MockupBottomTabs = listOf(
    BottomTab(ROUTE_HOME, "الرئيسية", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(ROUTE_REPORTS, "التقارير", "Reports", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_reports"),
    BottomTab(ROUTE_ALERTS, "التنبيهات", "Alerts", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_alerts"),
    BottomTab(ACTION_MORE, "المزيد", "More", Icons.Rounded.MoreHoriz, Icons.Rounded.MoreHoriz, "nav_more"),
)

@Composable
fun BaytiApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val settingsStore = remember(appContext) { SettingsStore(appContext) }
    val preAuthPrefs by settingsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
    val scope = rememberCoroutineScope()

    val firebaseAuth = remember(appContext) { getFirebaseAuthOrNull(appContext) }
    val isFirebaseConfigured = remember(appContext, firebaseAuth) {
        firebaseAuth != null && resolveDefaultWebClientId(appContext) != null
    }
    val currentUser by remember(firebaseAuth) {
        firebaseAuth?.authStateFlow() ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)

    BaytiStockTheme(
        themeMode = preAuthPrefs.themeMode,
        isArabic = preAuthPrefs.isArabic,
    ) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                isArabic = preAuthPrefs.isArabic,
                isFirebaseConfigured = isFirebaseConfigured,
                onToggleLanguage = { lang -> scope.launch { settingsStore.setLanguage(lang) } },
                onSignedIn = { /* authStateFlow switches automatically */ },
            )
        } else {
            // Re-scope ViewModel & Room/Firestore listeners per authenticated UID
            key(user.uid) {
                val vm: BaytiViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val localDb = BaytiDatabase.getInstance(appContext)
                            val hhRepo = HouseholdRepository(appContext, localDb)
                            val invRepo = InventoryRepository(appContext, localDb)
                            BaytiViewModel(
                                householdRepo = hhRepo,
                                inventoryRepo = invRepo,
                                aiService = BaytiAiService(),
                                barcodeRepo = BarcodeLookupRepository(),
                                settingsStore = settingsStore,
                                localDb = localDb,
                                currentUserId = user.uid,
                            )
                        }
                    },
                )
                AuthenticatedShell(viewModel = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(viewModel: BaytiViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    var inventoryInitialCat by remember { mutableStateOf<String?>(null) }
    var addInitialMode by remember { mutableStateOf(AddStartMode.MANUAL) }
    var showMoreSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val alertCount = state.alerts.size
    val pendingShoppingCount = remember(state.shoppingItems) {
        state.shoppingItems.count { it.status == ShoppingStatus.PENDING }
    }

    // Show the 4-tab bar on Home, Reports, Alerts, Inventory (all shown in mockup) and Shopping
    val showChrome = currentRoute in setOf(
        ROUTE_HOME,
        ROUTE_REPORTS,
        ROUTE_ALERTS,
        ROUTE_INVENTORY,
        ROUTE_SHOPPING,
    )
    val showQuickAddFab = currentRoute in setOf(ROUTE_HOME, ROUTE_INVENTORY)

    fun switchPrimaryTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openAdd(mode: AddStartMode) {
        addInitialMode = mode
        navController.navigate(ROUTE_ADD) { launchSingleTop = true }
    }

    fun openInventory(categoryId: String? = null) {
        inventoryInitialCat = categoryId
        navController.navigate(ROUTE_INVENTORY) { launchSingleTop = true }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (!showChrome) Modifier.navigationBarsPadding() else Modifier,
                )
            },
            floatingActionButton = {
                if (showQuickAddFab) {
                    FloatingActionButton(
                        onClick = { openAdd(AddStartMode.MANUAL) },
                        shape = CircleShape,
                        containerColor = ext.vibrantAccent,
                        contentColor = Color.White,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("quick_add_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (isAr) "إضافة منتج جديد" else "Add New Product",
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            },
            bottomBar = {
                if (showChrome && !isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        HorizontalDivider(thickness = 1.dp, color = ext.cardBorder.copy(alpha = 0.75f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            MockupBottomTabs.forEach { tab ->
                                val selected = when (tab.id) {
                                    ACTION_MORE -> showMoreSheet || currentRoute == ROUTE_SHOPPING
                                    else -> currentRoute == tab.id
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.id == ACTION_MORE) {
                                            showMoreSheet = true
                                        } else {
                                            switchPrimaryTab(tab.id)
                                        }
                                    },
                                    modifier = Modifier.testTag(tab.tag),
                                    icon = {
                                        val iconVec = if (selected) tab.selectedIcon else tab.unselectedIcon
                                        val desc = if (isAr) tab.labelAr else tab.labelEn
                                        if (tab.id == ROUTE_ALERTS && alertCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = ext.statusDanger,
                                                        contentColor = Color.White,
                                                    ) {
                                                        Text(
                                                            text = alertCount.coerceAtMost(99).toString(),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(iconVec, contentDescription = desc, modifier = Modifier.size(25.dp))
                                            }
                                        } else if (tab.id == ACTION_MORE && pendingShoppingCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = ext.vibrantAccent,
                                                        contentColor = Color.White,
                                                    )
                                                }
                                            ) {
                                                Icon(iconVec, contentDescription = desc, modifier = Modifier.size(25.dp))
                                            }
                                        } else {
                                            Icon(iconVec, contentDescription = desc, modifier = Modifier.size(25.dp))
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (isAr) tab.labelAr else tab.labelEn,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ext.vibrantAccent,
                                        selectedTextColor = ext.vibrantAccent,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Box(modifier = Modifier.padding(vertical = 12.dp)) {
                                BaytiBrandEmblem(size = 44.dp)
                            }
                        },
                    ) {
                        MockupBottomTabs.forEach { tab ->
                            val selected = when (tab.id) {
                                ACTION_MORE -> showMoreSheet || currentRoute == ROUTE_SHOPPING
                                else -> currentRoute == tab.id
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab.id == ACTION_MORE) showMoreSheet = true
                                    else switchPrimaryTab(tab.id)
                                },
                                icon = {
                                    val iconVec = if (selected) tab.selectedIcon else tab.unselectedIcon
                                    Icon(iconVec, contentDescription = if (isAr) tab.labelAr else tab.labelEn)
                                },
                                label = { Text(if (isAr) tab.labelAr else tab.labelEn) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ext.vibrantAccent,
                                    selectedTextColor = ext.vibrantAccent,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                state = state,
                                onOpenAdd = { mode -> openAdd(mode) },
                                onOpenInventory = { catId -> openInventory(catId) },
                                onOpenProduct = { id -> navController.navigate("product_detail/$id") },
                                onOpenAssistant = { navController.navigate(ROUTE_ASSISTANT) },
                                onOpenQuickConsume = { navController.navigate(ROUTE_QUICK_CONSUME) },
                                onOpenShopping = { navController.navigate(ROUTE_SHOPPING) { launchSingleTop = true } },
                                onOpenAlerts = { switchPrimaryTab(ROUTE_ALERTS) },
                                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                                onDismissFirstMinute = viewModel::dismissFirstMinuteBanner,
                                onClearError = viewModel::clearErrorBanner,
                            )
                        }

                        composable(ROUTE_INVENTORY) {
                            InventoryScreen(
                                state = state,
                                initialCategoryId = inventoryInitialCat,
                                onOpenProduct = { id -> navController.navigate("product_detail/$id") },
                                onOpenAdd = { openAdd(AddStartMode.MANUAL) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_ADD) {
                            AddHubScreen(
                                state = state,
                                viewModel = viewModel,
                                initialMode = addInitialMode,
                                onSavedNavigateInventory = {
                                    inventoryInitialCat = null
                                    navController.navigate(ROUTE_INVENTORY) {
                                        popUpTo(ROUTE_ADD) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_SHOPPING) {
                            ShoppingScreen(state = state, viewModel = viewModel)
                        }

                        composable(ROUTE_REPORTS) {
                            ReportsScreen(state = state, viewModel = viewModel)
                        }

                        composable(
                            route = ROUTE_PRODUCT_DETAIL,
                            arguments = listOf(navArgument("productId") { type = NavType.StringType }),
                        ) { entry ->
                            val id = entry.arguments?.getString("productId").orEmpty()
                            ProductDetailScreen(
                                productId = id,
                                state = state,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_ASSISTANT) {
                            AssistantScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_QUICK_CONSUME) {
                            QuickConsumeScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_ALERTS) {
                            AlertsScreen(
                                state = state,
                                viewModel = viewModel,
                                onOpenProduct = { id -> navController.navigate("product_detail/$id") },
                                onBack = null,
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                state = state,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }

        if (showMoreSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showMoreSheet = false },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                MoreMenuSheetContent(
                    isArabic = isAr,
                    householdName = state.activeHousehold?.name.orEmpty(),
                    totalProducts = state.summaries.size,
                    pendingShoppingCount = pendingShoppingCount,
                    onOpenInventory = {
                        showMoreSheet = false
                        openInventory(null)
                    },
                    onOpenAddManual = {
                        showMoreSheet = false
                        openAdd(AddStartMode.MANUAL)
                    },
                    onOpenBulkAi = {
                        showMoreSheet = false
                        openAdd(AddStartMode.BULK)
                    },
                    onOpenAssistant = {
                        showMoreSheet = false
                        navController.navigate(ROUTE_ASSISTANT)
                    },
                    onOpenShopping = {
                        showMoreSheet = false
                        navController.navigate(ROUTE_SHOPPING) { launchSingleTop = true }
                    },
                    onOpenQuickConsume = {
                        showMoreSheet = false
                        navController.navigate(ROUTE_QUICK_CONSUME)
                    },
                    onOpenSettings = {
                        showMoreSheet = false
                        navController.navigate(ROUTE_SETTINGS)
                    },
                )
            }
        }
    }
}

@Composable
private fun MoreMenuSheetContent(
    isArabic: Boolean,
    householdName: String,
    totalProducts: Int,
    pendingShoppingCount: Int,
    onOpenInventory: () -> Unit,
    onOpenAddManual: () -> Unit,
    onOpenBulkAi: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenShopping: () -> Unit,
    onOpenQuickConsume: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ext = LocalBaytiColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BaytiBrandEmblem(size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isArabic) "مخزون بيتي" else "Bayti Stock",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = householdName.ifBlank { if (isArabic) "جميع الأدوات والأقسام" else "All tools & sections" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.7f))

        MoreSheetTile(
            icon = Icons.Rounded.Inventory2,
            tint = MaterialTheme.colorScheme.primary,
            title = if (isArabic) "قائمة المخزون" else "Inventory List",
            subtitle = if (isArabic) "استعراض وبحث وفرز كل الأصناف" else "Browse, search & sort all items",
            badgeText = if (totalProducts > 0) totalProducts.toString() else null,
            onClick = onOpenInventory,
            tag = "more_inventory",
        )
        MoreSheetTile(
            icon = Icons.Rounded.Add,
            tint = ext.vibrantAccent,
            title = if (isArabic) "إضافة منتج جديد" else "Add New Product",
            subtitle = if (isArabic) "يدوياً أو بالصوت أو بتصوير المنتج" else "Manual, voice, or camera scan",
            onClick = onOpenAddManual,
            tag = "more_add_manual",
        )
        MoreSheetTile(
            icon = Icons.Rounded.AutoAwesome,
            tint = ext.gold,
            title = if (isArabic) "تسجيل شامل ذكي" else "Smart Bulk Entry",
            subtitle = if (isArabic) "أضف عدة منتجات أو فاتورة دفعة واحدة" else "Add multiple items or receipt at once",
            onClick = onOpenBulkAi,
            tag = "more_bulk_ai",
        )
        MoreSheetTile(
            icon = Icons.Rounded.ShoppingCart,
            tint = ext.statusInfo,
            title = if (isArabic) "قائمة المشتريات" else "Shopping List",
            subtitle = if (isArabic) "النواقص المقترحة والمشتريات القادمة" else "Suggested & pending groceries",
            badgeText = if (pendingShoppingCount > 0) pendingShoppingCount.toString() else null,
            onClick = onOpenShopping,
            tag = "more_shopping",
        )
        MoreSheetTile(
            icon = Icons.Rounded.Bolt,
            tint = ext.statusWarn,
            title = if (isArabic) "استهلاك اليوم السريع" else "Quick Daily Consume",
            subtitle = if (isArabic) "خصم سريع للكميات المستخدمة اليوم" else "Fast deduction for today's usage",
            onClick = onOpenQuickConsume,
            tag = "more_quick_consume",
        )
        MoreSheetTile(
            icon = Icons.Rounded.SmartToy,
            tint = ext.vibrantAccent,
            title = if (isArabic) "مساعد مخزون بيتي الذكي" else "Bayti Smart Assistant",
            subtitle = if (isArabic) "اسأل عن أي منتج أو مدة كفاية أو إنفاق" else "Ask about stock, duration, or spending",
            onClick = onOpenAssistant,
            tag = "more_assistant",
        )
        MoreSheetTile(
            icon = Icons.Rounded.Settings,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            title = if (isArabic) "الإعدادات والحساب" else "Settings & Account",
            subtitle = if (isArabic) "المنزل، الدعوات، اللغة، العملة، المظهر" else "Household, invites, language, currency, theme",
            onClick = onOpenSettings,
            tag = "more_settings",
        )

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MoreSheetTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String,
    badgeText: String? = null,
) {
    val ext = LocalBaytiColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = ext.metricTileBg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = tint,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
