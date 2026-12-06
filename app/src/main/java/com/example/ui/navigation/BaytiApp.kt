package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

private data class NavTab(
    val route: String,
    val labelAr: String,
    val labelEn: String,
    val icon: ImageVector,
    val tag: String,
)

private val TopTabs = listOf(
    NavTab(ROUTE_HOME, "الرئيسية", "Home", Icons.Rounded.Home, "nav_home"),
    NavTab(ROUTE_INVENTORY, "مخزوني", "Stock", Icons.Rounded.Inventory2, "nav_inventory"),
    NavTab(ROUTE_ADD, "إضافة", "Add", Icons.Rounded.AddCircle, "nav_add"),
    NavTab(ROUTE_SHOPPING, "المشتريات", "Shop", Icons.Rounded.ShoppingCart, "nav_shopping"),
    NavTab(ROUTE_REPORTS, "التقارير", "Reports", Icons.Rounded.BarChart, "nav_reports"),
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

@Composable
private fun AuthenticatedShell(viewModel: BaytiViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isAr = state.isArabic
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    var inventoryInitialCat by remember { mutableStateOf<String?>(null) }
    var addInitialMode by remember { mutableStateOf(AddStartMode.BULK) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val pendingShoppingCount = remember(state.shoppingItems) {
        state.shoppingItems.count { it.status == ShoppingStatus.PENDING }
    }

    val showChrome = currentRoute in setOf(ROUTE_HOME, ROUTE_INVENTORY, ROUTE_ADD, ROUTE_SHOPPING, ROUTE_REPORTS)

    fun switchTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (!showChrome) Modifier.navigationBarsPadding() else Modifier,
                )
            },
            bottomBar = {
                if (showChrome && !isExpanded) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                    ) {
                        TopTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == ROUTE_INVENTORY) inventoryInitialCat = null
                                    switchTab(tab.route)
                                },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    if (tab.route == ROUTE_SHOPPING && pendingShoppingCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingShoppingCount.coerceAtMost(99).toString()) } }) {
                                            Icon(tab.icon, contentDescription = if (isAr) tab.labelAr else tab.labelEn)
                                        }
                                    } else {
                                        Icon(
                                            tab.icon,
                                            contentDescription = if (isAr) tab.labelAr else tab.labelEn,
                                            modifier = Modifier.size(if (tab.route == ROUTE_ADD) 28.dp else 24.dp),
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = if (isAr) tab.labelAr else tab.labelEn,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && isExpanded) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TopTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == ROUTE_INVENTORY) inventoryInitialCat = null
                                    switchTab(tab.route)
                                },
                                icon = { Icon(tab.icon, contentDescription = if (isAr) tab.labelAr else tab.labelEn) },
                                label = { Text(if (isAr) tab.labelAr else tab.labelEn) },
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
                                onOpenAdd = { mode ->
                                    addInitialMode = mode
                                    switchTab(ROUTE_ADD)
                                },
                                onOpenInventory = { catId ->
                                    inventoryInitialCat = catId
                                    switchTab(ROUTE_INVENTORY)
                                },
                                onOpenProduct = { id -> navController.navigate("product_detail/$id") },
                                onOpenAssistant = { navController.navigate(ROUTE_ASSISTANT) },
                                onOpenQuickConsume = { navController.navigate(ROUTE_QUICK_CONSUME) },
                                onOpenShopping = { switchTab(ROUTE_SHOPPING) },
                                onOpenAlerts = { navController.navigate(ROUTE_ALERTS) },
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
                                onOpenAdd = {
                                    addInitialMode = AddStartMode.BULK
                                    switchTab(ROUTE_ADD)
                                },
                            )
                        }

                        composable(ROUTE_ADD) {
                            AddHubScreen(
                                state = state,
                                viewModel = viewModel,
                                initialMode = addInitialMode,
                                onSavedNavigateInventory = {
                                    inventoryInitialCat = null
                                    switchTab(ROUTE_INVENTORY)
                                },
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
                                onBack = { navController.popBackStack() },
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
    }
}
