package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BaytiAiService
import com.example.data.ai.CameraAnalysisMode
import com.example.data.firebase.unwrapFirestoreException
import com.example.data.local.BaytiDatabase
import com.example.data.local.SettingsStore
import com.example.data.local.UserPrefs
import com.example.data.remote.BarcodeLookupRepository
import com.example.data.remote.BarcodeLookupResult
import com.example.data.repository.HouseholdRepository
import com.example.data.repository.InventoryRepository
import com.example.domain.engine.IncompatibleUnitException
import com.example.domain.engine.InventoryAnalytics
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.MeasurementUnitDef
import com.example.domain.engine.UnitDimension
import com.example.domain.model.AlertItem
import com.example.domain.model.AssistantMessage
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.CategoryDef
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.DailyHomeReport
import com.example.domain.model.DraftConsumptionItem
import com.example.domain.model.DraftInventoryItem
import com.example.domain.model.Household
import com.example.domain.model.HouseholdMember
import com.example.domain.model.HouseholdRole
import com.example.domain.model.InventoryTransaction
import com.example.domain.model.LocationDef
import com.example.domain.model.PeriodReport
import com.example.domain.model.Product
import com.example.domain.model.ProductPackage
import com.example.domain.model.ProductSummary
import com.example.domain.model.ReportPeriod
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingSuggestion
import com.example.domain.model.SyncStatus
import com.example.ui.theme.AppThemeMode
import com.example.util.LocalOfflineEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VM_TAG = "BaytiViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val partialText: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class BaytiUiState(
    val initialized: Boolean = false,
    val currentUserId: String = "",
    val isLocalOfflineMode: Boolean = false,
    val prefs: UserPrefs = UserPrefs(),
    val syncStatus: SyncStatus = SyncStatus.OFFLINE,
    val errorBanner: String? = null,
    val snackbarMessage: String? = null,
    val households: List<Household> = emptyList(),
    val activeHousehold: Household? = null,
    val members: List<HouseholdMember> = emptyList(),
    val customCategories: List<CategoryDef> = emptyList(),
    val customLocations: List<LocationDef> = emptyList(),
    val customUnits: List<MeasurementUnitDef> = emptyList(),
    val summaries: List<ProductSummary> = emptyList(),
    val transactions: List<InventoryTransaction> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val shoppingSuggestions: List<ShoppingSuggestion> = emptyList(),
    val alerts: List<AlertItem> = emptyList(),
    val dailyReport: DailyHomeReport = DailyHomeReport(0, 0, 0, 0, 0, 0, 0, 0, 0.0, 0.0, null, emptyList()),
    val selectedReportPeriod: ReportPeriod = ReportPeriod.MONTHLY,
    val messages: List<AssistantMessage> = emptyList(),
    // AI Extraction & Review states
    val bulkAiState: AiTaskState = AiTaskState.Idle,
    val bulkDrafts: List<DraftInventoryItem> = emptyList(),
    val bulkVisionNote: String? = null,
    val detectedBarcode: String? = null,
    val actionsAiState: AiTaskState = AiTaskState.Idle,
    val actionDrafts: List<DraftConsumptionItem> = emptyList(),
    val assistantState: AiTaskState = AiTaskState.Idle,
    val barcodeLoading: Boolean = false,
    val barcodeResult: BarcodeLookupResult? = null,
    val isBusy: Boolean = false,
) {
    val isArabic: Boolean get() = prefs.isArabic
    val allCategories: List<CategoryDef> get() = CatalogDefaults.defaultCategories + customCategories
    val allLocations: List<LocationDef> get() = CatalogDefaults.defaultLocations + customLocations
    val allUnits: List<MeasurementUnitDef> get() = MeasurementEngine.defaultUnits + customUnits
    val activeCurrency: String get() = activeHousehold?.currency?.takeIf { it.isNotBlank() } ?: prefs.currency
    val currentMemberUids: List<String> get() = activeHousehold?.memberUids?.ifEmpty { listOf(currentUserId) } ?: listOf(currentUserId)

    fun periodReport(period: ReportPeriod = selectedReportPeriod): PeriodReport =
        InventoryAnalytics.buildPeriodReport(period, summaries, transactions, customUnits)

    fun summaryFor(productId: String): ProductSummary? =
        summaries.firstOrNull { it.product.id == productId }
}

class BaytiViewModel(
    private val householdRepo: HouseholdRepository,
    private val inventoryRepo: InventoryRepository,
    private val aiService: BaytiAiService,
    private val barcodeRepo: BarcodeLookupRepository,
    private val settingsStore: SettingsStore,
    private val localDb: BaytiDatabase,
    private val currentUserId: String,
    private val isLocalOfflineMode: Boolean = false,
    private val isOnlineCheck: () -> Boolean = { true },
) : ViewModel() {

    private val _state = MutableStateFlow(
        BaytiUiState(
            currentUserId = currentUserId,
            isLocalOfflineMode = isLocalOfflineMode,
            syncStatus = if (isLocalOfflineMode) SyncStatus.OFFLINE else SyncStatus.SYNCING,
        )
    )
    val state: StateFlow<BaytiUiState> = _state.asStateFlow()

    private var activeHouseholdJobs: MutableList<Job> = mutableListOf()
    private var globalSyncJobs: MutableList<Job> = mutableListOf()
    private var observedHouseholdId: String? = null

    init {
        if (currentUserId.isNotBlank()) {
            bootstrapSession()
        }
    }

    private fun bootstrapSession() {
        // Observe local user preferences continuously
        globalSyncJobs += viewModelScope.launch {
            settingsStore.prefsFlow.collect { prefs ->
                _state.update { it.copy(prefs = prefs) }
            }
        }
        // Observe local households immediately (offline-first)
        globalSyncJobs += viewModelScope.launch {
            householdRepo.observeLocalHouseholds().collect { hhList ->
                val curActive = _state.value.activeHousehold?.id ?: _state.value.prefs.activeHouseholdId
                val picked = hhList.firstOrNull { it.id == curActive } ?: hhList.firstOrNull()
                _state.update { it.copy(households = hhList, activeHousehold = picked) }
                if (picked != null && picked.id != observedHouseholdId) {
                    attachHouseholdStreams(picked.id)
                }
            }
        }
        // Local Offline Mode: instant Room setup with ZERO network calls or login walls
        if (isLocalOfflineMode) {
            viewModelScope.launch {
                val prefs = settingsStore.prefsFlow.first()
                val defaultName = if (prefs.isArabic) "بيتي" else "My Home"
                val ownerLabel = if (prefs.isArabic) "صاحب المنزل" else "Home Owner"
                val hhId = householdRepo.ensureLocalDefaultHousehold(
                    defaultName = defaultName,
                    currency = prefs.currency,
                    ownerLabel = ownerLabel,
                )
                val targetId = prefs.activeHouseholdId?.takeIf { id ->
                    _state.value.households.any { it.id == id }
                } ?: hhId
                settingsStore.setActiveHouseholdId(targetId)
                attachHouseholdStreams(targetId)
                _state.update {
                    it.copy(
                        initialized = true,
                        isLocalOfflineMode = true,
                        syncStatus = SyncStatus.OFFLINE,
                        errorBanner = null,
                    )
                }
            }
            return
        }

        // Start cloud households listener (two-tier Flow error unwrapping)
        globalSyncJobs += viewModelScope.launch {
            householdRepo.observeCloudHouseholds(currentUserId)
                .catch { error ->
                    val fsErr = error.unwrapFirestoreException()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(VM_TAG, "Cloud households sync error", fsErr ?: error)
                    _state.update { it.copy(syncStatus = SyncStatus.OFFLINE) }
                }
                .collect {
                    _state.update { it.copy(syncStatus = SyncStatus.SYNCED, errorBanner = null) }
                }
        }

        // Ensure Firestore profile & personal household document exist (gracefully offline-tolerant)
        viewModelScope.launch {
            val prefs = settingsStore.prefsFlow.first()
            val defaultName = if (prefs.isArabic) "بيتي" else "My Home"
            if (!isOnlineCheck()) {
                val localId = householdRepo.ensureLocalDefaultHousehold(
                    defaultName = defaultName,
                    currency = prefs.currency,
                    ownerLabel = if (prefs.isArabic) "صاحب المنزل" else "Owner",
                )
                attachHouseholdStreams(prefs.activeHouseholdId ?: localId)
                _state.update { it.copy(initialized = true, syncStatus = SyncStatus.OFFLINE, errorBanner = null) }
                return@launch
            }
            val result = householdRepo.ensureUserAndDefaultHousehold(
                defaultName = defaultName,
                language = prefs.language,
                themeMode = prefs.themeMode.name,
                currency = prefs.currency,
                safetyDays = prefs.defaultSafetyDays,
            )
            result.onSuccess { hhId ->
                settingsStore.setActiveHouseholdId(hhId)
                attachHouseholdStreams(hhId)
                _state.update { it.copy(initialized = true, syncStatus = SyncStatus.SYNCED, errorBanner = null) }
            }.onFailure {
                val fallbackHhId = "hh_${currentUserId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(110)}"
                attachHouseholdStreams(fallbackHhId)
                _state.update {
                    it.copy(
                        initialized = true,
                        syncStatus = SyncStatus.OFFLINE,
                        errorBanner = null,
                    )
                }
            }
        }
    }

    private fun attachHouseholdStreams(householdId: String) {
        if (observedHouseholdId == householdId && activeHouseholdJobs.isNotEmpty()) return
        activeHouseholdJobs.forEach { it.cancel() }
        activeHouseholdJobs.clear()
        observedHouseholdId = householdId

        // 1. Combine local Room inventory tables into computed ProductSummaries & reports
        activeHouseholdJobs += viewModelScope.launch {
            combine(
                inventoryRepo.observeLocalProducts(householdId),
                inventoryRepo.observeLocalPackages(householdId),
                inventoryRepo.observeLocalBatches(householdId),
                inventoryRepo.observeLocalTransactions(householdId),
                inventoryRepo.observeLocalCustomUnits(householdId),
            ) { prods, pkgs, bats, txs, customUnits ->
                val summaries = InventoryAnalytics.buildProductSummaries(prods, pkgs, bats, txs, customUnits)
                val daily = InventoryAnalytics.buildDailyHomeReport(summaries, txs)
                val alerts = InventoryAnalytics.buildAlerts(summaries)
                Triple(summaries, txs, Pair(daily, Pair(alerts, customUnits)))
            }.collect { (summaries, txs, rest) ->
                val (daily, pair) = rest
                val (alerts, customUnits) = pair
                _state.update { s ->
                    val suggestions = InventoryAnalytics.buildShoppingSuggestions(summaries, s.shoppingItems)
                    s.copy(
                        summaries = summaries,
                        transactions = txs,
                        dailyReport = daily,
                        alerts = alerts,
                        customUnits = customUnits,
                        shoppingSuggestions = suggestions,
                    )
                }
            }
        }

        // 2. Local shopping, custom categories/locations, members, assistant messages
        activeHouseholdJobs += viewModelScope.launch {
            inventoryRepo.observeLocalShopping(householdId).collect { items ->
                _state.update { s ->
                    s.copy(
                        shoppingItems = items,
                        shoppingSuggestions = InventoryAnalytics.buildShoppingSuggestions(s.summaries, items),
                    )
                }
            }
        }
        activeHouseholdJobs += viewModelScope.launch {
            combine(
                inventoryRepo.observeLocalCustomCategories(householdId),
                inventoryRepo.observeLocalCustomLocations(householdId),
                householdRepo.observeLocalMembers(householdId),
                inventoryRepo.observeLocalMessages(householdId),
            ) { cats, locs, members, msgs ->
                listOf(cats, locs, members, msgs)
            }.collect { list ->
                @Suppress("UNCHECKED_CAST")
                _state.update {
                    it.copy(
                        customCategories = list[0] as List<CategoryDef>,
                        customLocations = list[1] as List<LocationDef>,
                        members = list[2] as List<HouseholdMember>,
                        messages = list[3] as List<AssistantMessage>,
                    )
                }
            }
        }

        // 3. Real-time Cloud Firestore -> Room snapshot mirror streams (ONLY when signed in with Google)
        if (!isLocalOfflineMode) {
            val cloudFlows = listOf(
                inventoryRepo.syncProducts(householdId, currentUserId),
                inventoryRepo.syncPackages(householdId, currentUserId),
                inventoryRepo.syncBatches(householdId, currentUserId),
                inventoryRepo.syncTransactions(householdId, currentUserId),
                inventoryRepo.syncShopping(householdId, currentUserId),
                inventoryRepo.syncMeta(householdId, currentUserId),
                inventoryRepo.syncMessages(householdId, currentUserId),
                householdRepo.observeCloudMembers(householdId, currentUserId).catch { e -> throw e },
            )
            cloudFlows.forEach { flow ->
                activeHouseholdJobs += viewModelScope.launch {
                    flow.catch { error ->
                        val fsErr = error.unwrapFirestoreException()
                        if (fsErr == null && error is CancellationException) throw error
                        Log.w(VM_TAG, "Subcollection sync error", fsErr ?: error)
                        _state.update { it.copy(syncStatus = SyncStatus.OFFLINE) }
                    }.collect {
                        _state.update { it.copy(syncStatus = SyncStatus.SYNCED) }
                    }
                }
            }
        }
    }

    fun triggerManualSync() {
        if (isLocalOfflineMode) {
            showMessage(
                if (_state.value.isArabic) "بياناتك محفوظة محلياً على جهازك وتعمل بدون إنترنت"
                else "Your data is saved locally on your device (offline mode)"
            )
            return
        }
        val hhId = _state.value.activeHousehold?.id ?: return
        _state.update { it.copy(syncStatus = SyncStatus.SYNCING, errorBanner = null) }
        observedHouseholdId = null
        attachHouseholdStreams(hhId)
        showMessage(if (_state.value.isArabic) "تم تحديث المزامنة مع السحابة" else "Cloud sync refreshed")
    }

    suspend fun prepareForSignOut() {
        activeHouseholdJobs.forEach { it.cancel() }
        activeHouseholdJobs.clear()
        globalSyncJobs.forEach { it.cancel() }
        globalSyncJobs.clear()
        observedHouseholdId = null
        localDb.clearAllUserData()
    }

    override fun onCleared() {
        super.onCleared()
        activeHouseholdJobs.forEach { it.cancel() }
        globalSyncJobs.forEach { it.cancel() }
    }

    // --- UI Feedback helpers ---
    fun clearSnackbar() = _state.update { it.copy(snackbarMessage = null) }
    fun clearErrorBanner() = _state.update { it.copy(errorBanner = null) }
    fun showMessage(msg: String) = _state.update { it.copy(snackbarMessage = msg) }
    fun selectReportPeriod(p: ReportPeriod) = _state.update { it.copy(selectedReportPeriod = p) }

    // --- Preferences ---
    fun setLanguage(lang: String) {
        viewModelScope.launch {
            settingsStore.setLanguage(lang)
            val s = _state.value
            s.activeHousehold?.id?.let { hhId ->
                householdRepo.updateUserPreferencesInCloud(lang, s.prefs.themeMode.name, s.prefs.currency, s.prefs.defaultSafetyDays, hhId)
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsStore.setThemeMode(mode)
            val s = _state.value
            s.activeHousehold?.id?.let { hhId ->
                householdRepo.updateUserPreferencesInCloud(s.prefs.language, mode.name, s.prefs.currency, s.prefs.defaultSafetyDays, hhId)
            }
        }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch {
            settingsStore.setCurrency(code)
            val s = _state.value
            s.activeHousehold?.id?.let { hhId ->
                householdRepo.updateUserPreferencesInCloud(s.prefs.language, s.prefs.themeMode.name, code, s.prefs.defaultSafetyDays, hhId)
            }
        }
    }

    fun setDefaultSafetyDays(days: Int) {
        viewModelScope.launch {
            val safe = days.coerceIn(0, 365)
            settingsStore.setDefaultSafetyDays(safe)
            val s = _state.value
            s.activeHousehold?.id?.let { hhId ->
                householdRepo.updateUserPreferencesInCloud(s.prefs.language, s.prefs.themeMode.name, s.prefs.currency, safe, hhId)
            }
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setRemindersEnabled(enabled) }
    }

    fun dismissFirstMinuteBanner() {
        viewModelScope.launch { settingsStore.setSeenFirstMinuteBanner(true) }
    }

    // --- PRODUCT & INVENTORY OPERATIONS ---

    fun addManualProduct(draft: DraftInventoryItem, onDone: () -> Unit = {}) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = inventoryRepo.addProductWithPackagesAndBatch(
                householdId = hhId,
                memberUids = s.currentMemberUids,
                draft = draft,
                currency = s.activeCurrency,
                defaultSafetyDays = s.prefs.defaultSafetyDays,
                customUnits = s.customUnits,
            )
            _state.update { it.copy(isBusy = false) }
            r.onSuccess {
                showMessage(if (s.isArabic) "تم حفظ المنتج في مخزونك" else "Product saved to inventory")
                onDone()
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Failed to save product")
            }
        }
    }

    fun consumeProduct(
        productId: String,
        quantity: Double,
        unitCode: String,
        note: String? = null,
        asWaste: Boolean = false,
        targetPackageId: String? = null,
    ) {
        val s = _state.value
        val summary = s.summaryFor(productId) ?: return
        viewModelScope.launch {
            try {
                val r = inventoryRepo.recordConsumption(
                    product = summary.product,
                    memberUids = s.currentMemberUids,
                    consumedQty = quantity,
                    consumedUnitCode = unitCode,
                    packages = summary.packages,
                    batches = summary.batches,
                    customUnits = s.customUnits,
                    note = note,
                    asWaste = asWaste,
                    targetPackageId = targetPackageId,
                )
                r.onSuccess { rem ->
                    val name = summary.product.displayName(s.isArabic)
                    val remStr = MeasurementEngine.formatWithUnit(rem, summary.product.unitCode, s.isArabic, s.customUnits)
                    showMessage(
                        if (s.isArabic) "تم التحديث: المتبقي من $name هو $remStr"
                        else "Updated: $remStr of $name remaining"
                    )
                }.onFailure { e ->
                    showMessage(
                        if (e is IncompatibleUnitException) {
                            if (s.isArabic) "لا يمكن التحويل بين وحدات غير متوافقة (مثل الوزن والحجم)."
                            else "Cannot convert between incompatible dimensions (e.g., weight and volume)."
                        } else e.localizedMessage ?: "Failed to update quantity"
                    )
                }
            } catch (e: IncompatibleUnitException) {
                showMessage(
                    if (s.isArabic) "لا يمكن التحويل بين وحدات غير متوافقة."
                    else "Incompatible measurement units."
                )
            }
        }
    }

    fun addStockToProduct(
        productId: String,
        quantity: Double,
        unitCode: String,
        packageCount: Int,
        locationId: String,
        expirationEpochMs: Long?,
        purchasePrice: Double,
        note: String? = null,
    ) {
        val s = _state.value
        val summary = s.summaryFor(productId) ?: return
        viewModelScope.launch {
            val r = inventoryRepo.addStockToProduct(
                product = summary.product,
                memberUids = s.currentMemberUids,
                addedQty = quantity,
                addedUnitCode = unitCode,
                packageCountToAdd = packageCount,
                locationId = locationId,
                expirationEpochMs = expirationEpochMs,
                purchasePrice = purchasePrice,
                customUnits = s.customUnits,
                note = note,
            )
            r.onSuccess { newTotal ->
                val txt = MeasurementEngine.formatWithUnit(newTotal, summary.product.unitCode, s.isArabic, s.customUnits)
                showMessage(if (s.isArabic) "تمت الإضافة — الإجمالي الآن $txt" else "Added — total now $txt")
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Failed to add stock")
            }
        }
    }

    fun moveProduct(productId: String, fromLocationId: String, toLocationId: String, moveQty: Double) {
        val s = _state.value
        val summary = s.summaryFor(productId) ?: return
        viewModelScope.launch {
            val r = inventoryRepo.moveProductLocation(
                product = summary.product,
                memberUids = s.currentMemberUids,
                fromLocationId = fromLocationId,
                toLocationId = toLocationId,
                moveQty = moveQty,
                packages = summary.packages,
                batches = summary.batches,
            )
            r.onSuccess {
                showMessage(if (s.isArabic) "تم النقل مع الحفاظ على إجمالي المخزون" else "Moved without changing total household stock")
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Move failed")
            }
        }
    }

    fun updateProduct(
        product: Product,
        nameAr: String,
        nameEn: String,
        categoryId: String,
        locationId: String,
        estimatedDailyRate: Double,
        safetyMarginDays: Int,
        consumptionMode: ConsumptionMode,
        historyPeriodDays: Int,
        notes: String?,
        nearestExpirationMs: Long?,
        brand: String?,
        barcode: String?,
    ) {
        val isAr = _state.value.isArabic
        viewModelScope.launch {
            val r = inventoryRepo.updateProductMetadata(
                product, nameAr, nameEn, categoryId, locationId,
                estimatedDailyRate, safetyMarginDays, consumptionMode, historyPeriodDays,
                notes, nearestExpirationMs, brand, barcode,
            )
            r.onSuccess {
                showMessage(if (isAr) "تم تحديث بيانات المنتج" else "Product updated")
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Update failed")
            }
        }
    }

    fun togglePackageOpened(pkg: ProductPackage) {
        viewModelScope.launch { inventoryRepo.togglePackageOpened(pkg) }
    }

    fun deleteProduct(productId: String, onDeleted: () -> Unit = {}) {
        val s = _state.value
        val summary = s.summaryFor(productId) ?: return
        viewModelScope.launch {
            val r = inventoryRepo.deleteProduct(summary.product, summary.packages, summary.batches)
            r.onSuccess {
                showMessage(if (s.isArabic) "تم حذف المنتج" else "Product deleted")
                onDeleted()
            }.onFailure { e -> showMessage(e.localizedMessage ?: "Delete failed") }
        }
    }

    // --- AI BULK INVENTORY EXTRACTION & REVIEW TABLE ---

    fun extractBulkInventory(text: String) {
        val s = _state.value
        if (text.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(bulkAiState = AiTaskState.Loading, bulkVisionNote = null) }
            if (!isOnlineCheck()) {
                val localItems = LocalOfflineEngine.parseBulkTextOffline(text, s.customUnits)
                if (localItems.isEmpty()) {
                    _state.update {
                        it.copy(
                            bulkAiState = AiTaskState.Error(
                                if (s.isArabic) "اكتب المنتجات مفصولة بفاصلة أو سطر جديد، مثل: 5 كيلو أرز، 2 لتر زيت"
                                else "Write items separated by commas or new lines, e.g. 5 kg rice, 2 L oil"
                            )
                        )
                    }
                } else {
                    _state.update { it.copy(bulkAiState = AiTaskState.Idle, bulkDrafts = localItems) }
                    showMessage(
                        if (s.isArabic) "تم التحليل محلياً بدون إنترنت (${localItems.size} صنف) — راجعها ثم احفظ"
                        else "Parsed locally offline (${localItems.size} items) — review & save"
                    )
                }
                return@launch
            }
            val result = aiService.extractBulkInventoryFromText(text, s.allCategories, s.customUnits, s.allLocations)
            result.onSuccess { items ->
                if (items.isEmpty()) {
                    val fallback = LocalOfflineEngine.parseBulkTextOffline(text, s.customUnits)
                    if (fallback.isNotEmpty()) {
                        _state.update { it.copy(bulkAiState = AiTaskState.Idle, bulkDrafts = fallback) }
                    } else {
                        _state.update {
                            it.copy(
                                bulkAiState = AiTaskState.Error(
                                    if (s.isArabic) "لم يتم التعرف على منتجات. حاول كتابة الأسماء والكميات بوضوح."
                                    else "No products detected. Please describe product names and quantities clearly."
                                )
                            )
                        }
                    }
                } else {
                    _state.update { it.copy(bulkAiState = AiTaskState.Idle, bulkDrafts = items) }
                }
            }.onFailure { e ->
                val localItems = LocalOfflineEngine.parseBulkTextOffline(text, s.customUnits)
                if (localItems.isNotEmpty()) {
                    _state.update { it.copy(bulkAiState = AiTaskState.Idle, bulkDrafts = localItems) }
                    showMessage(
                        if (s.isArabic) "تم التحليل محلياً على جهازك (${localItems.size} صنف) — راجعها ثم احفظ"
                        else "Parsed locally on device (${localItems.size} items) — review & save"
                    )
                } else {
                    val msg = when (e) {
                        is TimeoutCancellationException ->
                            if (s.isArabic) "انتهت مهلة التحليل، حاول كتابة كل منتج في سطر مثل: 5 كيلو أرز" else "Timed out. Try one item per line."
                        else -> if (s.isArabic) "لا يوجد اتصال بالإنترنت — اكتب المنتجات مثل: 5 كيلو أرز، 2 لتر زيت" else "Offline — format items like: 5 kg rice, 2 L oil"
                    }
                    _state.update { it.copy(bulkAiState = AiTaskState.Error(msg)) }
                }
            }
        }
    }

    fun analyzeCameraPhoto(bitmap: Bitmap, mode: CameraAnalysisMode) {
        val s = _state.value
        if (!isOnlineCheck()) {
            _state.update {
                it.copy(
                    bulkAiState = AiTaskState.Error(
                        if (s.isArabic) "تحليل الصور الذكي يحتاج اتصالاً بالإنترنت. يمكنك إضافة المنتج يدوياً أو كتابة القائمة الآن بدون إنترنت!"
                        else "Smart photo recognition needs internet. You can add items manually or by text right now offline!"
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(bulkAiState = AiTaskState.Loading, bulkVisionNote = null, detectedBarcode = null) }
            val result = aiService.analyzeProductImage(bitmap, mode, s.allCategories, s.customUnits, s.allLocations)
            result.onSuccess { vision ->
                _state.update {
                    it.copy(
                        bulkAiState = AiTaskState.Idle,
                        bulkDrafts = if (vision.items.isNotEmpty()) vision.items else it.bulkDrafts,
                        bulkVisionNote = vision.summaryNote,
                        detectedBarcode = vision.detectedBarcode,
                    )
                }
                if (vision.detectedBarcode != null && mode == CameraAnalysisMode.BARCODE_AND_LABEL) {
                    lookupBarcode(vision.detectedBarcode)
                } else if (vision.items.isEmpty() && vision.summaryNote == null) {
                    showMessage(if (s.isArabic) "لم تظهر منتجات واضحة في الصورة" else "No clear product labels found in photo")
                }
            }.onFailure { e ->
                val msg = when (e) {
                    is TimeoutCancellationException ->
                        if (s.isArabic) "انتهت مهلة تحليل الصورة، يرجى المحاولة مرة أخرى." else "Image analysis timed out. Please retry."
                    else -> if (s.isArabic) "تعذر تحليل الصورة حالياً (تأكد من الاتصال أو أضف المنتج يدوياً)." else (e.localizedMessage ?: "Image analysis failed.")
                }
                _state.update { it.copy(bulkAiState = AiTaskState.Error(msg)) }
            }
        }
    }

    fun updateBulkDraft(updated: DraftInventoryItem) {
        _state.update { s ->
            s.copy(bulkDrafts = s.bulkDrafts.map { if (it.draftId == updated.draftId) updated else it })
        }
    }

    fun removeBulkDraft(draftId: String) {
        _state.update { s -> s.copy(bulkDrafts = s.bulkDrafts.filterNot { it.draftId == draftId }) }
    }

    fun addEmptyBulkDraft() {
        _state.update { s -> s.copy(bulkDrafts = s.bulkDrafts + DraftInventoryItem()) }
    }

    fun clearBulkDrafts() {
        _state.update { it.copy(bulkDrafts = emptyList(), bulkVisionNote = null, bulkAiState = AiTaskState.Idle) }
    }

    fun confirmAllBulkDrafts(onComplete: () -> Unit = {}) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        val valid = s.bulkDrafts.filter { (it.nameAr.isNotBlank() || it.nameEn.isNotBlank()) && it.totalQuantity >= 0.0 }
        if (valid.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = inventoryRepo.addBulkProducts(
                householdId = hhId,
                memberUids = s.currentMemberUids,
                drafts = valid,
                currency = s.activeCurrency,
                defaultSafetyDays = s.prefs.defaultSafetyDays,
                customUnits = s.customUnits,
            )
            _state.update { it.copy(isBusy = false) }
            r.onSuccess { count ->
                _state.update { it.copy(bulkDrafts = emptyList(), bulkVisionNote = null) }
                showMessage(
                    if (s.isArabic) "تمت إضافة $count منتجاً إلى مخزون بيتك بنجاح"
                    else "Added $count products to your household inventory"
                )
                onComplete()
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: "Failed to save bulk inventory")
            }
        }
    }

    // --- AI BATCH CONSUMPTION / MULTI-ACTION EXTRACTION ---

    fun extractBatchActions(text: String) {
        val s = _state.value
        if (text.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(actionsAiState = AiTaskState.Loading) }
            if (!isOnlineCheck()) {
                val localActions = LocalOfflineEngine.parseConsumptionOffline(text, s.summaries, s.customUnits)
                if (localActions.isEmpty()) {
                    _state.update {
                        it.copy(
                            actionsAiState = AiTaskState.Error(
                                if (s.isArabic) "اكتب مثل: استهلكت 2 كيلو أرز، خلص السكر"
                                else "Try: used 2 kg rice, sugar ran out"
                            )
                        )
                    }
                } else {
                    _state.update { it.copy(actionsAiState = AiTaskState.Idle, actionDrafts = localActions) }
                }
                return@launch
            }
            val r = aiService.extractBatchActionsFromText(text, s.summaries, s.customUnits, s.allLocations)
            r.onSuccess { actions ->
                if (actions.isEmpty()) {
                    val fallback = LocalOfflineEngine.parseConsumptionOffline(text, s.summaries, s.customUnits)
                    if (fallback.isNotEmpty()) {
                        _state.update { it.copy(actionsAiState = AiTaskState.Idle, actionDrafts = fallback) }
                    } else {
                        _state.update {
                            it.copy(
                                actionsAiState = AiTaskState.Error(
                                    if (s.isArabic) "لم يتم العثور على عمليات استهلاك أو تعديل."
                                    else "No consumption or inventory actions detected."
                                )
                            )
                        }
                    }
                } else {
                    _state.update { it.copy(actionsAiState = AiTaskState.Idle, actionDrafts = actions) }
                }
            }.onFailure {
                val fallback = LocalOfflineEngine.parseConsumptionOffline(text, s.summaries, s.customUnits)
                if (fallback.isNotEmpty()) {
                    _state.update { it.copy(actionsAiState = AiTaskState.Idle, actionDrafts = fallback) }
                } else {
                    _state.update {
                        it.copy(
                            actionsAiState = AiTaskState.Error(
                                if (s.isArabic) "وضع بدون إنترنت — اكتب مثل: استهلكت 1 كيلو أرز"
                                else "Offline — write e.g.: used 1 kg rice"
                            )
                        )
                    }
                }
            }
        }
    }

    fun updateActionDraft(updated: DraftConsumptionItem) {
        _state.update { s -> s.copy(actionDrafts = s.actionDrafts.map { if (it.draftId == updated.draftId) updated else it }) }
    }

    fun removeActionDraft(draftId: String) {
        _state.update { s -> s.copy(actionDrafts = s.actionDrafts.filterNot { it.draftId == draftId }) }
    }

    fun confirmAllActionDrafts(onComplete: () -> Unit = {}) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        val drafts = s.actionDrafts
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            var applied = 0
            for (d in drafts) {
                val summary = d.matchedProductId?.let { s.summaryFor(it) }
                    ?: s.summaries.firstOrNull {
                        it.product.nameAr.contains(d.spokenName, ignoreCase = true) ||
                            it.product.nameEn.contains(d.spokenName, ignoreCase = true) ||
                            d.spokenName.contains(it.product.nameAr, ignoreCase = true)
                    }
                when (d.actionType) {
                    "CONSUME" -> if (summary != null && d.quantity > 0.0) {
                        val res = inventoryRepo.recordConsumption(
                            product = summary.product, memberUids = s.currentMemberUids,
                            consumedQty = d.quantity, consumedUnitCode = d.unitCode,
                            packages = summary.packages, batches = summary.batches,
                            customUnits = s.customUnits, note = d.note,
                        )
                        if (res.isSuccess) applied++
                    }
                    "EMPTY" -> if (summary != null && summary.product.currentQuantity > 0.0) {
                        val res = inventoryRepo.recordConsumption(
                            product = summary.product, memberUids = s.currentMemberUids,
                            consumedQty = summary.product.currentQuantity, consumedUnitCode = summary.product.unitCode,
                            packages = summary.packages, batches = summary.batches,
                            customUnits = s.customUnits, note = d.note ?: "Marked empty",
                        )
                        if (res.isSuccess) applied++
                    }
                    "ADD" -> if (summary != null && d.quantity > 0.0) {
                        val res = inventoryRepo.addStockToProduct(
                            product = summary.product, memberUids = s.currentMemberUids,
                            addedQty = d.quantity, addedUnitCode = d.unitCode,
                            customUnits = s.customUnits, note = d.note,
                        )
                        if (res.isSuccess) applied++
                    } else if (d.spokenName.isNotBlank() && d.quantity > 0.0) {
                        val res = inventoryRepo.addProductWithPackagesAndBatch(
                            householdId = hhId, memberUids = s.currentMemberUids,
                            draft = DraftInventoryItem(
                                nameAr = d.spokenName, nameEn = d.spokenName,
                                packageCount = 1, packageSize = d.quantity,
                                totalQuantity = d.quantity, unitCode = d.unitCode,
                            ),
                            currency = s.activeCurrency,
                            defaultSafetyDays = s.prefs.defaultSafetyDays,
                            customUnits = s.customUnits,
                        )
                        if (res.isSuccess) applied++
                    }
                    "MOVE" -> if (summary != null && !d.targetLocationId.isNullOrBlank()) {
                        val qty = if (d.quantity > 0.0) d.quantity else summary.product.currentQuantity
                        val res = inventoryRepo.moveProductLocation(
                            product = summary.product, memberUids = s.currentMemberUids,
                            fromLocationId = summary.product.defaultLocationId,
                            toLocationId = d.targetLocationId,
                            moveQty = qty, packages = summary.packages, batches = summary.batches,
                        )
                        if (res.isSuccess) applied++
                    }
                }
            }
            _state.update { it.copy(isBusy = false, actionDrafts = emptyList()) }
            showMessage(
                if (s.isArabic) "تم تنفيذ $applied عملية وتحديث التوقعات بنجاح"
                else "Applied $applied operations and recalculated predictions"
            )
            onComplete()
        }
    }

    // --- BARCODE LOOKUP ---

    fun lookupBarcode(code: String) {
        if (code.isBlank()) return
        val isAr = _state.value.isArabic
        if (!isOnlineCheck()) {
            showMessage(
                if (isAr) "البحث عن الباركود عبر الإنترنت غير متاح حالياً — أضف المنتج يدوياً وسيُحفظ الباركود محلياً"
                else "Online barcode lookup requires internet — add the item manually and the barcode will be saved locally"
            )
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(barcodeLoading = true, barcodeResult = null) }
            val res = barcodeRepo.lookup(code)
            _state.update { it.copy(barcodeLoading = false, barcodeResult = res) }
        }
    }

    fun clearBarcodeResult() = _state.update { it.copy(barcodeResult = null, detectedBarcode = null) }

    fun pushDraftToBulkReview(item: DraftInventoryItem) {
        _state.update { s -> s.copy(bulkDrafts = s.bulkDrafts + item, barcodeResult = null) }
    }

    // --- SMART CONVERSATIONAL ASSISTANT (Online Gemini + Instant Offline Local Room Q&A) ---

    fun sendAssistantMessage(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            inventoryRepo.saveAssistantMessage(hhId, s.currentMemberUids, fromUser = true, text = clean)

            val currencySym = CatalogDefaults.findCurrency(s.activeCurrency).symbol(s.isArabic)
            fun buildLocalReply(): String = LocalOfflineEngine.answerFromLocalInventory(
                question = clean,
                isArabic = s.isArabic,
                currencySymbol = currencySym,
                summaries = s.summaries,
                shoppingItems = s.shoppingItems,
                suggestions = s.shoppingSuggestions,
                locations = s.allLocations,
                customUnits = s.customUnits,
                monthlyReport = s.periodReport(ReportPeriod.MONTHLY),
            )

            if (!isOnlineCheck()) {
                val localAnswer = buildLocalReply()
                inventoryRepo.saveAssistantMessage(hhId, s.currentMemberUids, fromUser = false, text = localAnswer)
                _state.update { it.copy(assistantState = AiTaskState.Idle) }
                return@launch
            }

            _state.update { it.copy(assistantState = AiTaskState.Loading) }
            val snapshot = InventoryAnalytics.buildLiveAssistantSnapshot(
                householdName = s.activeHousehold.name,
                currency = s.activeCurrency,
                summaries = s.summaries,
                transactions = s.transactions,
                shoppingItems = s.shoppingItems,
                suggestions = s.shoppingSuggestions,
                locations = s.allLocations,
                customUnits = s.customUnits,
            )
            val reply = aiService.streamAssistantReply(
                userMessage = clean,
                recentHistory = s.messages,
                liveDatabaseContext = snapshot,
                isArabic = s.isArabic,
                onStreamingText = { partial ->
                    _state.update { it.copy(assistantState = AiTaskState.Streaming(partial)) }
                },
            )
            reply.onSuccess { fullText ->
                inventoryRepo.saveAssistantMessage(hhId, s.currentMemberUids, fromUser = false, text = fullText)
                _state.update { it.copy(assistantState = AiTaskState.Idle) }
            }.onFailure {
                // Seamless grounded local fallback straight from Room database
                val localAnswer = buildLocalReply()
                inventoryRepo.saveAssistantMessage(hhId, s.currentMemberUids, fromUser = false, text = localAnswer)
                _state.update { it.copy(assistantState = AiTaskState.Idle) }
            }
        }
    }

    // --- SHOPPING LIST ---

    fun addShoppingItem(
        nameAr: String,
        nameEn: String,
        quantity: Double,
        unitCode: String,
        productId: String? = null,
        estimatedPrice: Double = 0.0,
        autoSuggested: Boolean = false,
        reasonAr: String? = null,
        reasonEn: String? = null,
    ) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            val r = inventoryRepo.addShoppingItem(
                householdId = hhId, memberUids = s.currentMemberUids,
                existingPending = s.shoppingItems, productId = productId,
                nameAr = nameAr, nameEn = nameEn, quantity = quantity,
                unitCode = unitCode, estimatedPrice = estimatedPrice,
                autoSuggested = autoSuggested, reasonAr = reasonAr, reasonEn = reasonEn,
            )
            r.onSuccess { added ->
                showMessage(
                    if (added) {
                        if (s.isArabic) "تمت الإضافة لقائمة المشتريات" else "Added to shopping list"
                    } else {
                        if (s.isArabic) "المنتج موجود مسبقاً في قائمة المشتريات" else "Item is already on the shopping list"
                    }
                )
            }.onFailure { e -> showMessage(e.localizedMessage ?: "Failed to add shopping item") }
        }
    }

    fun addAllSuggestionsToShopping() {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            var count = 0
            for (sug in s.shoppingSuggestions) {
                val r = inventoryRepo.addShoppingItem(
                    householdId = hhId, memberUids = s.currentMemberUids,
                    existingPending = s.shoppingItems, productId = sug.productId,
                    nameAr = sug.nameAr, nameEn = sug.nameEn, quantity = sug.suggestedQuantity,
                    unitCode = sug.unitCode, estimatedPrice = sug.estimatedPrice,
                    autoSuggested = true, reasonAr = sug.reasonAr, reasonEn = sug.reasonEn,
                )
                if (r.getOrNull() == true) count++
            }
            showMessage(
                if (s.isArabic) "تمت إضافة $count منتجاً مقترحاً للقائمة"
                else "Added $count suggested items to shopping list"
            )
        }
    }

    fun markShoppingPurchased(
        item: ShoppingItem,
        actualQty: Double,
        packageSize: Double,
        actualPrice: Double,
        expirationEpochMs: Long?,
    ) {
        val s = _state.value
        val existingProd = item.productId?.let { s.summaryFor(it)?.product }
            ?: s.summaries.firstOrNull {
                it.product.nameAr.equals(item.nameAr, ignoreCase = true) ||
                    it.product.nameEn.equals(item.nameEn, ignoreCase = true)
            }?.product
        viewModelScope.launch {
            val r = inventoryRepo.completeShoppingPurchase(
                item = item, memberUids = s.currentMemberUids,
                actualQuantity = actualQty, packageSize = packageSize,
                actualPrice = actualPrice, expirationEpochMs = expirationEpochMs,
                existingProduct = existingProd, currency = s.activeCurrency,
                defaultSafetyDays = s.prefs.defaultSafetyDays, customUnits = s.customUnits,
            )
            r.onSuccess {
                showMessage(
                    if (s.isArabic) "تم تسجيل الشراء وإضافته إلى المخزون والميزانية"
                    else "Purchase recorded and added to inventory & budget"
                )
            }.onFailure { e -> showMessage(e.localizedMessage ?: "Purchase update failed") }
        }
    }

    fun deleteShoppingItem(item: ShoppingItem) {
        viewModelScope.launch { inventoryRepo.deleteShoppingItem(item) }
    }

    // --- CUSTOM METADATA (CATEGORIES, UNITS, LOCATIONS) ---

    fun addCustomCategory(nameAr: String, nameEn: String) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            inventoryRepo.addCustomMeta(hhId, s.currentMemberUids, "CATEGORY", nameAr, nameEn, iconKey = "inventory")
                .onSuccess { showMessage(if (s.isArabic) "تمت إضافة الفئة" else "Category added") }
                .onFailure { showMessage(it.localizedMessage ?: "Error") }
        }
    }

    fun addCustomLocation(nameAr: String, nameEn: String) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            inventoryRepo.addCustomMeta(hhId, s.currentMemberUids, "LOCATION", nameAr, nameEn, iconKey = "warehouse")
                .onSuccess { showMessage(if (s.isArabic) "تمت إضافة مكان التخزين" else "Location added") }
                .onFailure { showMessage(it.localizedMessage ?: "Error") }
        }
    }

    fun addCustomUnit(nameAr: String, nameEn: String, symbolAr: String, symbolEn: String, dimension: UnitDimension) {
        val s = _state.value
        val hhId = s.activeHousehold?.id ?: return
        viewModelScope.launch {
            inventoryRepo.addCustomMeta(
                hhId, s.currentMemberUids, "UNIT", nameAr, nameEn,
                symbolAr = symbolAr.ifBlank { nameAr },
                symbolEn = symbolEn.ifBlank { nameEn },
                dimension = dimension,
                toBaseFactor = 1.0,
            )
                .onSuccess { showMessage(if (s.isArabic) "تمت إضافة وحدة القياس" else "Unit added") }
                .onFailure { showMessage(it.localizedMessage ?: "Error") }
        }
    }

    // --- FAMILY HOUSEHOLD SHARING ---

    fun switchHousehold(householdId: String) {
        viewModelScope.launch {
            settingsStore.setActiveHouseholdId(householdId)
            val hh = _state.value.households.firstOrNull { it.id == householdId }
            _state.update { it.copy(activeHousehold = hh) }
            attachHouseholdStreams(householdId)
            val s = _state.value
            householdRepo.updateUserPreferencesInCloud(s.prefs.language, s.prefs.themeMode.name, s.prefs.currency, s.prefs.defaultSafetyDays, householdId)
        }
    }

    fun createHousehold(name: String) {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = householdRepo.createHousehold(name, s.activeCurrency)
            _state.update { it.copy(isBusy = false) }
            r.onSuccess { hh ->
                settingsStore.setActiveHouseholdId(hh.id)
                attachHouseholdStreams(hh.id)
                showMessage(if (s.isArabic) "تم إنشاء المنزل المشترك: ${hh.name}" else "Created household: ${hh.name}")
            }.onFailure { showMessage(it.localizedMessage ?: "Failed to create household") }
        }
    }

    fun renameActiveHousehold(newName: String) {
        val hh = _state.value.activeHousehold ?: return
        val isAr = _state.value.isArabic
        viewModelScope.launch {
            householdRepo.renameHousehold(hh, newName)
                .onSuccess { showMessage(if (isAr) "تم تحديث اسم المنزل" else "Household renamed") }
                .onFailure { showMessage(it.localizedMessage ?: "Rename failed") }
        }
    }

    fun joinHousehold(code: String) {
        val isAr = _state.value.isArabic
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = householdRepo.joinHouseholdByCode(code)
            _state.update { it.copy(isBusy = false) }
            r.onSuccess { hhId ->
                settingsStore.setActiveHouseholdId(hhId)
                attachHouseholdStreams(hhId)
                showMessage(if (isAr) "تم الانضمام للمنزل بنجاح!" else "Joined household successfully!")
            }.onFailure { e ->
                showMessage(e.localizedMessage ?: if (isAr) "رمز الدعوة غير صالح" else "Invalid invite code")
            }
        }
    }

    fun syncMemberAccess() {
        val hh = _state.value.activeHousehold ?: return
        val isAr = _state.value.isArabic
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = householdRepo.syncMemberAccessAcrossHousehold(hh)
            _state.update { it.copy(isBusy = false) }
            r.onSuccess { count ->
                showMessage(if (isAr) "تمت مزامنة صلاحيات الأعضاء على $count سجل" else "Synced member access across $count records")
            }.onFailure { showMessage(it.localizedMessage ?: "Access sync failed") }
        }
    }

    fun updateMemberRole(memberUid: String, role: HouseholdRole) {
        val hh = _state.value.activeHousehold ?: return
        val isAr = _state.value.isArabic
        viewModelScope.launch {
            householdRepo.updateMemberRole(hh, memberUid, role)
                .onSuccess { showMessage(if (isAr) "تم تحديث الدور" else "Role updated") }
                .onFailure { showMessage(it.localizedMessage ?: "Update failed") }
        }
    }

    fun deleteActiveHousehold() {
        val s = _state.value
        val hh = s.activeHousehold ?: return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = householdRepo.deleteHousehold(hh)
            _state.update { it.copy(isBusy = false) }
            r.onSuccess {
                showMessage(if (s.isArabic) "تم حذف المنزل" else "Household deleted")
                bootstrapSession()
            }.onFailure { showMessage(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun deleteAccount(onComplete: () -> Unit) {
        val s = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true) }
            val r = householdRepo.deleteUserProfileAndData(s.households)
            _state.update { it.copy(isBusy = false) }
            r.onSuccess {
                if (isLocalOfflineMode) {
                    observedHouseholdId = null
                    bootstrapSession()
                }
                onComplete()
            }.onFailure { showMessage(it.localizedMessage ?: "Account deletion failed (try re-signing in)") }
        }
    }
}
