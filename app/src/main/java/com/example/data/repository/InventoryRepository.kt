package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.AssistantMessageFs
import com.example.data.firebase.BatchFs
import com.example.data.firebase.HouseholdMetaFs
import com.example.data.firebase.OperationType
import com.example.data.firebase.PackageFs
import com.example.data.firebase.ProductFs
import com.example.data.firebase.ShoppingItemFs
import com.example.data.firebase.TransactionFs
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.toCategoryOrNull
import com.example.data.firebase.toDomain
import com.example.data.firebase.toLocationOrNull
import com.example.data.firebase.toUnitOrNull
import com.example.data.firebase.unwrapFirestoreException
import com.example.data.local.AssistantMessageEntity
import com.example.data.local.BatchEntity
import com.example.data.local.BaytiDatabase
import com.example.data.local.HouseholdMetaEntity
import com.example.data.local.PackageEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.TransactionEntity
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.MeasurementUnitDef
import com.example.domain.engine.UnitDimension
import com.example.domain.model.AssistantMessage
import com.example.domain.model.BatchStatus
import com.example.domain.model.CategoryDef
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.DraftInventoryItem
import com.example.domain.model.InventoryTransaction
import com.example.domain.model.LocationDef
import com.example.domain.model.PackageState
import com.example.domain.model.Product
import com.example.domain.model.ProductBatch
import com.example.domain.model.ProductPackage
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingStatus
import com.example.domain.model.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.example.util.LOCAL_USER_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * True offline-first repository: EVERY read and write operates immediately on local Room SQLite
 * with zero internet or sign-in required. When the user optionally signs in with Google,
 * changes are also mirrored to Cloud Firestore (named database from R.string.firestore_database_id).
 */
class InventoryRepository(
    private val db: FirebaseFirestore?,
    private val localDb: BaytiDatabase,
    private val auth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull(),
) {
    constructor(context: Context, localDb: BaytiDatabase) : this(
        db = runCatching {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }.getOrNull(),
        localDb = localDb,
        auth = runCatching { Firebase.auth }.getOrNull(),
    )

    private val dao = localDb.dao()

    private fun cloudDbIfSignedIn(): FirebaseFirestore? =
        if (auth?.currentUser != null) db else null

    private fun requireUserId(): String =
        auth?.currentUser?.uid ?: LOCAL_USER_ID

    private fun actorName(): String =
        auth?.currentUser?.displayName?.takeIf { it.isNotBlank() }?.take(100)
            ?: auth?.currentUser?.email?.substringBefore("@")?.take(100)
            ?: "محلي"

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun hhDoc(cloudDb: FirebaseFirestore, householdId: String) =
        cloudDb.collection("households").document(householdId)

    private fun safeMembers(memberUids: List<String>, uid: String): List<String> =
        (memberUids + uid).distinct().take(25)

    private suspend inline fun pushToCloudSafely(
        op: OperationType,
        path: String,
        crossinline block: suspend (FirebaseFirestore) -> Unit,
    ) {
        val cloudDb = cloudDbIfSignedIn() ?: return
        try {
            withTimeoutOrNull(4_000L) { block(cloudDb) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Room write already succeeded; log and allow offline operation to continue seamlessly
            handleFirestoreError(e, op, path)
        }
    }

    // --- LOCAL REACTIVE FLOWS (Instant offline-first reads) ---
    fun observeLocalProducts(hhId: String): Flow<List<Product>> =
        dao.observeProducts(hhId).map { it.map { e -> e.toDomain() } }

    fun observeLocalPackages(hhId: String): Flow<List<ProductPackage>> =
        dao.observePackages(hhId).map { it.map { e -> e.toDomain() } }

    fun observeLocalBatches(hhId: String): Flow<List<ProductBatch>> =
        dao.observeBatches(hhId).map { it.map { e -> e.toDomain() } }

    fun observeLocalTransactions(hhId: String): Flow<List<InventoryTransaction>> =
        dao.observeTransactions(hhId).map { it.map { e -> e.toDomain() } }

    fun observeLocalShopping(hhId: String): Flow<List<ShoppingItem>> =
        dao.observeShoppingItems(hhId).map { it.map { e -> e.toDomain() } }

    fun observeLocalCustomCategories(hhId: String): Flow<List<CategoryDef>> =
        dao.observeMeta(hhId).map { list -> list.mapNotNull { it.toCategoryOrNull() } }

    fun observeLocalCustomLocations(hhId: String): Flow<List<LocationDef>> =
        dao.observeMeta(hhId).map { list -> list.mapNotNull { it.toLocationOrNull() } }

    fun observeLocalCustomUnits(hhId: String): Flow<List<MeasurementUnitDef>> =
        dao.observeMeta(hhId).map { list -> list.mapNotNull { it.toUnitOrNull() } }

    fun observeLocalMessages(hhId: String): Flow<List<AssistantMessage>> =
        dao.observeMessages(hhId).map { list -> list.map { it.toDomain() } }

    // --- CLOUD REAL-TIME SYNC FLOWS (Mirrors snapshots directly into Room when signed in) ---
    fun syncProducts(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/products"
        return hhDoc(cloudDb, hhId).collection("products")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(ProductFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val entities = list.map { it.toEntity() }
                if (entities.isEmpty() && !snap.metadata.isFromCache) {
                    dao.clearProducts(hhId)
                } else if (entities.isNotEmpty()) {
                    dao.upsertProducts(entities)
                    if (!snap.metadata.isFromCache) {
                        dao.pruneProducts(hhId, entities.map { it.id })
                    }
                }
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    fun syncPackages(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/packages"
        return hhDoc(cloudDb, hhId).collection("packages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(PackageFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (!snap.metadata.isFromCache) dao.clearPackages(hhId)
                if (list.isNotEmpty()) dao.upsertPackages(list.map { it.toEntity() })
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    fun syncBatches(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/batches"
        return hhDoc(cloudDb, hhId).collection("batches")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(BatchFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (!snap.metadata.isFromCache) dao.clearBatches(hhId)
                if (list.isNotEmpty()) dao.upsertBatches(list.map { it.toEntity() })
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    fun syncTransactions(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/transactions"
        return hhDoc(cloudDb, hhId).collection("transactions")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(TransactionFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (list.isNotEmpty()) dao.upsertTransactions(list.map { it.toEntity() })
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    fun syncShopping(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/shopping"
        return hhDoc(cloudDb, hhId).collection("shopping")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(ShoppingItemFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (!snap.metadata.isFromCache) dao.clearShoppingItems(hhId)
                if (list.isNotEmpty()) dao.upsertShoppingItems(list.map { it.toEntity() })
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    fun syncMeta(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/meta"
        return hhDoc(cloudDb, hhId).collection("meta")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(HouseholdMetaFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (!snap.metadata.isFromCache) dao.clearMeta(hhId)
                if (list.isNotEmpty()) dao.upsertMetaList(list.map { it.toEntity() })
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    fun syncMessages(hhId: String, uid: String): Flow<Unit> {
        val cloudDb = cloudDbIfSignedIn() ?: return emptyFlow()
        val path = "households/$hhId/messages"
        return hhDoc(cloudDb, hhId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .onEach { snap ->
                val list = snap.toObjects(AssistantMessageFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (list.isNotEmpty()) dao.upsertMessages(list.map { it.toEntity() })
            }
            .map { }
            .catch { handleStreamError(it, uid, path) }
    }

    private fun handleStreamError(error: Throwable, uid: String, path: String): Nothing {
        val fsErr = error.unwrapFirestoreException()
        if (fsErr == null && error is CancellationException) throw error
        if (auth?.currentUser?.uid == uid) {
            handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
        }
        throw error
    }

    // --- PRODUCT & BULK INVENTORY CREATION ---

    suspend fun addProductWithPackagesAndBatch(
        householdId: String,
        memberUids: List<String>,
        draft: DraftInventoryItem,
        currency: String,
        defaultSafetyDays: Int,
        customUnits: List<MeasurementUnitDef>,
    ): Result<String> {
        val nameAr = draft.nameAr.trim().take(160)
        val nameEn = draft.nameEn.trim().take(160)
        if (nameAr.isBlank() && nameEn.isBlank()) {
            return Result.failure(IllegalArgumentException("Product name is required."))
        }
        val prodId = newId("prod")
        val path = "households/$householdId/products/$prodId"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val unitCode = MeasurementEngine.normalizeCode(draft.unitCode, customUnits)
            val pkgCount = draft.packageCount.coerceIn(1, 500)
            val totalQty = MeasurementEngine.roundSafe(draft.totalQuantity.coerceAtLeast(0.0), 4)
            val pkgSize = if (draft.packageSize > 0.0 && draft.packageSize.isFinite()) {
                MeasurementEngine.roundSafe(draft.packageSize, 4)
            } else if (pkgCount > 0 && totalQty > 0.0) {
                MeasurementEngine.roundSafe(totalQty / pkgCount, 4)
            } else 1.0
            val price = MeasurementEngine.roundSafe(draft.purchasePrice.coerceAtLeast(0.0), 2)
            val safety = defaultSafetyDays.coerceIn(0, 365)
            val estRate = MeasurementEngine.roundSafe(draft.estimatedDailyRate.coerceAtLeast(0.0), 4)
            val mode = if (estRate > 0.0) ConsumptionMode.ESTIMATED else ConsumptionMode.AUTO_HISTORY
            val locId = draft.locationId.ifBlank { "KITCHEN" }.take(80)
            val catId = draft.categoryId.ifBlank { "OTHER" }.take(80)

            val prodEntity = ProductEntity(
                id = prodId,
                householdId = householdId,
                nameAr = nameAr.ifBlank { nameEn },
                nameEn = nameEn.ifBlank { nameAr },
                categoryId = catId,
                unitCode = unitCode,
                currentQuantity = totalQty,
                defaultLocationId = locId,
                packageCount = pkgCount,
                defaultPackageSize = pkgSize,
                estimatedDailyRate = estRate,
                safetyMarginDays = safety,
                consumptionMode = mode.name,
                historyPeriodDays = 30,
                avgPurchasePrice = price,
                lastPurchasePrice = price,
                currency = currency.ifBlank { "SAR" }.take(8),
                barcode = draft.barcode?.trim()?.take(64)?.takeIf { it.isNotBlank() },
                brand = draft.brand?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                notes = draft.notes?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                nearestExpirationMs = draft.expirationEpochMs,
                lastUsedEpochMs = now,
                createdEpochMs = now,
                updatedEpochMs = now,
            )

            // Create up to 20 individual package records (if user adds 30 eggs, keep 1 container package of 30)
            val createIndividualPackages = pkgCount in 1..20 && totalQty > 0.0 &&
                !(pkgCount == 30 && unitCode == "piece")
            val pkgEntities = mutableListOf<PackageEntity>()
            if (createIndividualPackages) {
                for (i in 1..pkgCount) {
                    val sizeForPkg = if (i == pkgCount) {
                        val allocated = pkgSize * (pkgCount - 1)
                        val rem = MeasurementEngine.roundSafe(totalQty - allocated, 4)
                        if (rem > 0.0) rem else pkgSize
                    } else pkgSize
                    pkgEntities.add(
                        PackageEntity(
                            id = newId("pkg"),
                            householdId = householdId,
                            productId = prodId,
                            label = "#$i",
                            totalQuantity = sizeForPkg.coerceAtLeast(0.001),
                            remainingQuantity = sizeForPkg.coerceAtLeast(0.0),
                            unitCode = unitCode,
                            locationId = locId,
                            state = PackageState.UNOPENED.name,
                            expirationEpochMs = draft.expirationEpochMs,
                            openedEpochMs = null,
                            createdEpochMs = now,
                            updatedEpochMs = now,
                        )
                    )
                }
            } else if (totalQty > 0.0) {
                pkgEntities.add(
                    PackageEntity(
                        id = newId("pkg"),
                        householdId = householdId,
                        productId = prodId,
                        label = "#1",
                        totalQuantity = totalQty,
                        remainingQuantity = totalQty,
                        unitCode = unitCode,
                        locationId = locId,
                        state = PackageState.UNOPENED.name,
                        expirationEpochMs = draft.expirationEpochMs,
                        openedEpochMs = null,
                        createdEpochMs = now,
                        updatedEpochMs = now,
                    )
                )
            }

            val batchEntity = BatchEntity(
                id = newId("bat"),
                householdId = householdId,
                productId = prodId,
                initialQuantity = totalQty,
                remainingQuantity = totalQty,
                unitCode = unitCode,
                locationId = locId,
                purchaseEpochMs = now,
                expirationEpochMs = draft.expirationEpochMs,
                purchasePrice = price,
                status = if (totalQty > 0.0) BatchStatus.ACTIVE.name else BatchStatus.EMPTY.name,
                createdEpochMs = now,
                updatedEpochMs = now,
            )

            val txType = if (price > 0.0) TransactionType.PURCHASE else TransactionType.ADD
            val txEntity = TransactionEntity(
                id = newId("tx"),
                householdId = householdId,
                productId = prodId,
                productNameAr = prodEntity.nameAr,
                productNameEn = prodEntity.nameEn,
                type = txType.name,
                quantity = totalQty,
                unitCode = unitCode,
                price = price,
                fromLocationId = null,
                toLocationId = locId,
                actorUid = uid,
                actorName = actorName(),
                note = draft.notes?.take(300),
                timestampEpochMs = now,
            )

            // 1. Write immediately to local Room DB (offline-first instant UI!)
            dao.upsertProduct(prodEntity)
            if (pkgEntities.isNotEmpty()) dao.upsertPackages(pkgEntities)
            dao.upsertBatch(batchEntity)
            dao.upsertTransaction(txEntity)

            // 2. Optionally mirror to Firestore when signed in with Google
            pushToCloudSafely(OperationType.CREATE, path) { cloudDb ->
                val wb = cloudDb.batch()
                wb.set(
                    hhDoc(cloudDb, householdId).collection("products").document(prodId),
                    productCreateMap(prodEntity, members)
                )
                pkgEntities.forEach { pkg ->
                    wb.set(
                        hhDoc(cloudDb, householdId).collection("packages").document(pkg.id),
                        packageCreateMap(pkg, members)
                    )
                }
                wb.set(
                    hhDoc(cloudDb, householdId).collection("batches").document(batchEntity.id),
                    batchCreateMap(batchEntity, members)
                )
                wb.set(
                    hhDoc(cloudDb, householdId).collection("transactions").document(txEntity.id),
                    txCreateMap(txEntity, members)
                )
                wb.commit().await()
            }
            Result.success(prodId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBulkProducts(
        householdId: String,
        memberUids: List<String>,
        drafts: List<DraftInventoryItem>,
        currency: String,
        defaultSafetyDays: Int,
        customUnits: List<MeasurementUnitDef>,
    ): Result<Int> {
        var added = 0
        for (draft in drafts) {
            if (draft.nameAr.isBlank() && draft.nameEn.isBlank()) continue
            val r = addProductWithPackagesAndBatch(householdId, memberUids, draft, currency, defaultSafetyDays, customUnits)
            if (r.isSuccess) added++ else return Result.failure(r.exceptionOrNull() ?: Exception("Bulk insert failed"))
        }
        return Result.success(added)
    }

    // --- RECORD CONSUMPTION (with unit conversion + FIFO package/batch deduction) ---

    suspend fun recordConsumption(
        product: Product,
        memberUids: List<String>,
        consumedQty: Double,
        consumedUnitCode: String,
        packages: List<ProductPackage>,
        batches: List<ProductBatch>,
        customUnits: List<MeasurementUnitDef>,
        note: String? = null,
        asWaste: Boolean = false,
        targetPackageId: String? = null,
    ): Result<Double> {
        if (!consumedQty.isFinite() || consumedQty <= 0.0) {
            return Result.failure(IllegalArgumentException("Quantity must be greater than zero."))
        }
        val path = "households/${product.householdId}/products/${product.id}"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val consumedInProductUnit = MeasurementEngine.convert(consumedQty, consumedUnitCode, product.unitCode, customUnits)
            val newQty = MeasurementEngine.subtract(product.currentQuantity, product.unitCode, consumedQty, consumedUnitCode, customUnits)

            // Deduct across packages (prefer targeted package, then OPENED, then UNOPENED oldest first)
            var leftToDeductPkg = consumedInProductUnit
            val orderedPkgs = packages
                .filter { it.state != PackageState.EMPTY && it.remainingQuantity > 0.0 }
                .sortedWith(
                    compareByDescending<ProductPackage> { it.id == targetPackageId }
                        .thenByDescending { it.state == PackageState.OPENED }
                        .thenBy { it.expirationEpochMs ?: Long.MAX_VALUE }
                        .thenBy { it.createdEpochMs }
                )
            val updatedPkgs = mutableListOf<PackageEntity>()
            for (pkg in orderedPkgs) {
                if (leftToDeductPkg <= 1e-6) break
                val take = minOf(pkg.remainingQuantity, leftToDeductPkg)
                val rem = MeasurementEngine.roundSafe(pkg.remainingQuantity - take, 4)
                val newState = when {
                    rem <= 1e-6 -> PackageState.EMPTY
                    else -> PackageState.OPENED
                }
                updatedPkgs.add(
                    PackageEntity(
                        id = pkg.id,
                        householdId = pkg.householdId,
                        productId = pkg.productId,
                        label = pkg.label,
                        totalQuantity = pkg.totalQuantity,
                        remainingQuantity = rem,
                        unitCode = pkg.unitCode,
                        locationId = pkg.locationId,
                        state = newState.name,
                        expirationEpochMs = pkg.expirationEpochMs,
                        openedEpochMs = pkg.openedEpochMs ?: now,
                        createdEpochMs = pkg.createdEpochMs,
                        updatedEpochMs = now,
                    )
                )
                leftToDeductPkg = MeasurementEngine.roundSafe(leftToDeductPkg - take, 4)
            }

            // Deduct across active batches (FEFO — earliest expiration first)
            var leftToDeductBatch = consumedInProductUnit
            val orderedBatches = batches
                .filter { it.status == BatchStatus.ACTIVE && it.remainingQuantity > 0.0 }
                .sortedWith(compareBy<ProductBatch> { it.expirationEpochMs ?: Long.MAX_VALUE }.thenBy { it.purchaseEpochMs })
            val updatedBatches = mutableListOf<BatchEntity>()
            for (bat in orderedBatches) {
                if (leftToDeductBatch <= 1e-6) break
                val take = minOf(bat.remainingQuantity, leftToDeductBatch)
                val rem = MeasurementEngine.roundSafe(bat.remainingQuantity - take, 4)
                val newStatus = when {
                    rem <= 1e-6 && asWaste -> BatchStatus.WASTED
                    rem <= 1e-6 -> BatchStatus.EMPTY
                    else -> BatchStatus.ACTIVE
                }
                updatedBatches.add(
                    BatchEntity(
                        id = bat.id,
                        householdId = bat.householdId,
                        productId = bat.productId,
                        initialQuantity = bat.initialQuantity,
                        remainingQuantity = rem,
                        unitCode = bat.unitCode,
                        locationId = bat.locationId,
                        purchaseEpochMs = bat.purchaseEpochMs,
                        expirationEpochMs = bat.expirationEpochMs,
                        purchasePrice = bat.purchasePrice,
                        status = newStatus.name,
                        createdEpochMs = bat.createdEpochMs,
                        updatedEpochMs = now,
                    )
                )
                leftToDeductBatch = MeasurementEngine.roundSafe(leftToDeductBatch - take, 4)
            }

            // Recompute active package count & nearest expiration
            val updatedPkgMap = updatedPkgs.associateBy { it.id }
            val activePkgCount = packages.count { p ->
                val state = updatedPkgMap[p.id]?.state ?: p.state.name
                state != PackageState.EMPTY.name
            }
            val updatedBatMap = updatedBatches.associateBy { it.id }
            val nearestExp = batches
                .filter { b -> (updatedBatMap[b.id]?.status ?: b.status.name) == BatchStatus.ACTIVE.name }
                .mapNotNull { it.expirationEpochMs }
                .minOrNull()

            val estWasteCost = if (asWaste && product.avgPurchasePrice > 0.0 && product.defaultPackageSize > 0.0) {
                MeasurementEngine.roundSafe((consumedInProductUnit / product.defaultPackageSize) * product.avgPurchasePrice, 2)
            } else 0.0

            val txEntity = TransactionEntity(
                id = newId("tx"),
                householdId = product.householdId,
                productId = product.id,
                productNameAr = product.nameAr,
                productNameEn = product.nameEn,
                type = if (asWaste) TransactionType.WASTE.name else TransactionType.CONSUME.name,
                quantity = MeasurementEngine.roundSafe(consumedQty, 4),
                unitCode = MeasurementEngine.normalizeCode(consumedUnitCode, customUnits),
                price = estWasteCost,
                fromLocationId = product.defaultLocationId,
                toLocationId = null,
                actorUid = uid,
                actorName = actorName(),
                note = note?.trim()?.take(400)?.takeIf { it.isNotBlank() },
                timestampEpochMs = now,
            )

            // Update local Room immediately
            dao.upsertProduct(
                ProductEntity(
                    id = product.id,
                    householdId = product.householdId,
                    nameAr = product.nameAr,
                    nameEn = product.nameEn,
                    categoryId = product.categoryId,
                    unitCode = product.unitCode,
                    currentQuantity = newQty,
                    defaultLocationId = product.defaultLocationId,
                    packageCount = activePkgCount,
                    defaultPackageSize = product.defaultPackageSize,
                    estimatedDailyRate = product.estimatedDailyRate,
                    safetyMarginDays = product.safetyMarginDays,
                    consumptionMode = product.consumptionMode.name,
                    historyPeriodDays = product.historyPeriodDays,
                    avgPurchasePrice = product.avgPurchasePrice,
                    lastPurchasePrice = product.lastPurchasePrice,
                    currency = product.currency,
                    barcode = product.barcode,
                    brand = product.brand,
                    notes = product.notes,
                    nearestExpirationMs = nearestExp,
                    lastUsedEpochMs = now,
                    createdEpochMs = product.createdEpochMs,
                    updatedEpochMs = now,
                )
            )
            if (updatedPkgs.isNotEmpty()) dao.upsertPackages(updatedPkgs)
            if (updatedBatches.isNotEmpty()) dao.upsertBatches(updatedBatches)
            dao.upsertTransaction(txEntity)

            // Firestore atomic WriteBatch when signed in with Google (partial updates preserving createdAt!)
            pushToCloudSafely(OperationType.UPDATE, path) { cloudDb ->
                val wb = cloudDb.batch()
                val prodUpdate = mutableMapOf<String, Any?>(
                    "currentQuantity" to newQty,
                    "packageCount" to activePkgCount.toLong(),
                    "nearestExpirationMs" to nearestExp,
                    "lastUsedEpochMs" to now,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                wb.update(hhDoc(cloudDb, product.householdId).collection("products").document(product.id), prodUpdate)
                updatedPkgs.forEach { pkg ->
                    wb.update(
                        hhDoc(cloudDb, product.householdId).collection("packages").document(pkg.id),
                        mapOf(
                            "remainingQuantity" to pkg.remainingQuantity,
                            "state" to pkg.state,
                            "openedEpochMs" to (pkg.openedEpochMs ?: now),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                updatedBatches.forEach { bat ->
                    wb.update(
                        hhDoc(cloudDb, product.householdId).collection("batches").document(bat.id),
                        mapOf(
                            "remainingQuantity" to bat.remainingQuantity,
                            "status" to bat.status,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                wb.set(hhDoc(cloudDb, product.householdId).collection("transactions").document(txEntity.id), txCreateMap(txEntity, members))
                wb.commit().await()
            }
            Result.success(newQty)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADD QUANTITY / ADD PACKAGE / RESTOCK ---

    suspend fun addStockToProduct(
        product: Product,
        memberUids: List<String>,
        addedQty: Double,
        addedUnitCode: String,
        packageCountToAdd: Int = 1,
        locationId: String = product.defaultLocationId,
        expirationEpochMs: Long? = null,
        purchasePrice: Double = 0.0,
        customUnits: List<MeasurementUnitDef>,
        note: String? = null,
    ): Result<Double> {
        if (!addedQty.isFinite() || addedQty <= 0.0) {
            return Result.failure(IllegalArgumentException("Added quantity must be positive."))
        }
        val path = "households/${product.householdId}/products/${product.id}"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val addedInProdUnit = MeasurementEngine.convert(addedQty, addedUnitCode, product.unitCode, customUnits)
            val newQty = MeasurementEngine.roundSafe(product.currentQuantity + addedInProdUnit, 4)
            val safePkgAdd = packageCountToAdd.coerceIn(1, 50)
            val perPkgSize = MeasurementEngine.roundSafe(addedInProdUnit / safePkgAdd, 4)
            val price = MeasurementEngine.roundSafe(purchasePrice.coerceAtLeast(0.0), 2)
            val newAvgPrice = when {
                price <= 0.0 -> product.avgPurchasePrice
                product.avgPurchasePrice <= 0.0 -> price
                else -> MeasurementEngine.roundSafe((product.avgPurchasePrice + price) / 2.0, 2)
            }
            val newNearestExp = listOfNotNull(product.nearestExpirationMs, expirationEpochMs).minOrNull()
            val newPkgCount = product.packageCount + safePkgAdd

            val newPkgs = (1..minOf(safePkgAdd, 12)).map { idx ->
                PackageEntity(
                    id = newId("pkg"),
                    householdId = product.householdId,
                    productId = product.id,
                    label = "#${product.packageCount + idx}",
                    totalQuantity = perPkgSize.coerceAtLeast(0.001),
                    remainingQuantity = perPkgSize,
                    unitCode = product.unitCode,
                    locationId = locationId.ifBlank { product.defaultLocationId },
                    state = PackageState.UNOPENED.name,
                    expirationEpochMs = expirationEpochMs,
                    openedEpochMs = null,
                    createdEpochMs = now,
                    updatedEpochMs = now,
                )
            }
            val newBatch = BatchEntity(
                id = newId("bat"),
                householdId = product.householdId,
                productId = product.id,
                initialQuantity = addedInProdUnit,
                remainingQuantity = addedInProdUnit,
                unitCode = product.unitCode,
                locationId = locationId.ifBlank { product.defaultLocationId },
                purchaseEpochMs = now,
                expirationEpochMs = expirationEpochMs,
                purchasePrice = price,
                status = BatchStatus.ACTIVE.name,
                createdEpochMs = now,
                updatedEpochMs = now,
            )
            val tx = TransactionEntity(
                id = newId("tx"),
                householdId = product.householdId,
                productId = product.id,
                productNameAr = product.nameAr,
                productNameEn = product.nameEn,
                type = if (price > 0.0) TransactionType.PURCHASE.name else TransactionType.ADD.name,
                quantity = MeasurementEngine.roundSafe(addedQty, 4),
                unitCode = MeasurementEngine.normalizeCode(addedUnitCode, customUnits),
                price = price,
                fromLocationId = null,
                toLocationId = locationId,
                actorUid = uid,
                actorName = actorName(),
                note = note?.trim()?.take(400)?.takeIf { it.isNotBlank() },
                timestampEpochMs = now,
            )

            dao.upsertProduct(
                ProductEntity(
                    id = product.id,
                    householdId = product.householdId,
                    nameAr = product.nameAr,
                    nameEn = product.nameEn,
                    categoryId = product.categoryId,
                    unitCode = product.unitCode,
                    currentQuantity = newQty,
                    defaultLocationId = product.defaultLocationId,
                    packageCount = newPkgCount,
                    defaultPackageSize = product.defaultPackageSize,
                    estimatedDailyRate = product.estimatedDailyRate,
                    safetyMarginDays = product.safetyMarginDays,
                    consumptionMode = product.consumptionMode.name,
                    historyPeriodDays = product.historyPeriodDays,
                    avgPurchasePrice = newAvgPrice,
                    lastPurchasePrice = if (price > 0.0) price else product.lastPurchasePrice,
                    currency = product.currency,
                    barcode = product.barcode,
                    brand = product.brand,
                    notes = product.notes,
                    nearestExpirationMs = newNearestExp,
                    lastUsedEpochMs = now,
                    createdEpochMs = product.createdEpochMs,
                    updatedEpochMs = now,
                )
            )
            dao.upsertPackages(newPkgs)
            dao.upsertBatch(newBatch)
            dao.upsertTransaction(tx)

            pushToCloudSafely(OperationType.UPDATE, path) { cloudDb ->
                val wb = cloudDb.batch()
                val updateMap = mutableMapOf<String, Any?>(
                    "currentQuantity" to newQty,
                    "packageCount" to newPkgCount.toLong(),
                    "avgPurchasePrice" to newAvgPrice,
                    "lastPurchasePrice" to (if (price > 0.0) price else product.lastPurchasePrice),
                    "nearestExpirationMs" to newNearestExp,
                    "lastUsedEpochMs" to now,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                wb.update(hhDoc(cloudDb, product.householdId).collection("products").document(product.id), updateMap)
                newPkgs.forEach { wb.set(hhDoc(cloudDb, product.householdId).collection("packages").document(it.id), packageCreateMap(it, members)) }
                wb.set(hhDoc(cloudDb, product.householdId).collection("batches").document(newBatch.id), batchCreateMap(newBatch, members))
                wb.set(hhDoc(cloudDb, product.householdId).collection("transactions").document(tx.id), txCreateMap(tx, members))
                wb.commit().await()
            }
            Result.success(newQty)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Moves a quantity or package between storage locations WITHOUT altering household total quantity!
     */
    suspend fun moveProductLocation(
        product: Product,
        memberUids: List<String>,
        fromLocationId: String,
        toLocationId: String,
        moveQty: Double,
        packages: List<ProductPackage>,
        batches: List<ProductBatch>,
    ): Result<Unit> {
        if (fromLocationId == toLocationId) return Result.success(Unit)
        val path = "households/${product.householdId}/products/${product.id}"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val safeMove = moveQty.coerceIn(0.0, product.currentQuantity)

            // Update batch location split preserving exact sum (Room first, cloud optional)
            val movedWholeBatches = mutableListOf<String>()
            val splitBatches = mutableListOf<Pair<String, Double>>()
            val createdBatches = mutableListOf<BatchEntity>()
            val movedPkgIds = mutableListOf<String>()
            var updatedProductDefaultLoc = false

            val activeFromBatches = batches.filter {
                it.status == BatchStatus.ACTIVE && it.remainingQuantity > 0.0 && it.locationId == fromLocationId
            }
            var remainingToMove = safeMove
            for (bat in activeFromBatches) {
                if (remainingToMove <= 1e-6) break
                if (bat.remainingQuantity <= remainingToMove + 1e-6) {
                    val updated = BatchEntity(
                        id = bat.id, householdId = bat.householdId, productId = bat.productId,
                        initialQuantity = bat.initialQuantity, remainingQuantity = bat.remainingQuantity,
                        unitCode = bat.unitCode, locationId = toLocationId,
                        purchaseEpochMs = bat.purchaseEpochMs, expirationEpochMs = bat.expirationEpochMs,
                        purchasePrice = bat.purchasePrice, status = bat.status.name,
                        createdEpochMs = bat.createdEpochMs, updatedEpochMs = now,
                    )
                    dao.upsertBatch(updated)
                    movedWholeBatches += bat.id
                    remainingToMove = MeasurementEngine.roundSafe(remainingToMove - bat.remainingQuantity, 4)
                } else {
                    val stayQty = MeasurementEngine.roundSafe(bat.remainingQuantity - remainingToMove, 4)
                    val stayEntity = BatchEntity(
                        id = bat.id, householdId = bat.householdId, productId = bat.productId,
                        initialQuantity = bat.initialQuantity, remainingQuantity = stayQty,
                        unitCode = bat.unitCode, locationId = fromLocationId,
                        purchaseEpochMs = bat.purchaseEpochMs, expirationEpochMs = bat.expirationEpochMs,
                        purchasePrice = bat.purchasePrice, status = BatchStatus.ACTIVE.name,
                        createdEpochMs = bat.createdEpochMs, updatedEpochMs = now,
                    )
                    val destEntity = BatchEntity(
                        id = newId("bat"), householdId = bat.householdId, productId = bat.productId,
                        initialQuantity = remainingToMove, remainingQuantity = remainingToMove,
                        unitCode = bat.unitCode, locationId = toLocationId,
                        purchaseEpochMs = bat.purchaseEpochMs, expirationEpochMs = bat.expirationEpochMs,
                        purchasePrice = 0.0, status = BatchStatus.ACTIVE.name,
                        createdEpochMs = now, updatedEpochMs = now,
                    )
                    dao.upsertBatch(stayEntity)
                    dao.upsertBatch(destEntity)
                    splitBatches += bat.id to stayQty
                    createdBatches += destEntity
                    remainingToMove = 0.0
                }
            }

            if (safeMove >= product.currentQuantity - 1e-4) {
                packages.filter { it.state != PackageState.EMPTY && it.locationId == fromLocationId }.forEach { pkg ->
                    val movedPkg = PackageEntity(
                        id = pkg.id, householdId = pkg.householdId, productId = pkg.productId,
                        label = pkg.label, totalQuantity = pkg.totalQuantity, remainingQuantity = pkg.remainingQuantity,
                        unitCode = pkg.unitCode, locationId = toLocationId, state = pkg.state.name,
                        expirationEpochMs = pkg.expirationEpochMs, openedEpochMs = pkg.openedEpochMs,
                        createdEpochMs = pkg.createdEpochMs, updatedEpochMs = now,
                    )
                    dao.upsertPackage(movedPkg)
                    movedPkgIds += pkg.id
                }
                dao.upsertProduct(
                    ProductEntity(
                        id = product.id, householdId = product.householdId, nameAr = product.nameAr, nameEn = product.nameEn,
                        categoryId = product.categoryId, unitCode = product.unitCode, currentQuantity = product.currentQuantity,
                        defaultLocationId = toLocationId, packageCount = product.packageCount,
                        defaultPackageSize = product.defaultPackageSize, estimatedDailyRate = product.estimatedDailyRate,
                        safetyMarginDays = product.safetyMarginDays, consumptionMode = product.consumptionMode.name,
                        historyPeriodDays = product.historyPeriodDays, avgPurchasePrice = product.avgPurchasePrice,
                        lastPurchasePrice = product.lastPurchasePrice, currency = product.currency,
                        barcode = product.barcode, brand = product.brand, notes = product.notes,
                        nearestExpirationMs = product.nearestExpirationMs, lastUsedEpochMs = now,
                        createdEpochMs = product.createdEpochMs, updatedEpochMs = now,
                    )
                )
                updatedProductDefaultLoc = true
            }

            val tx = TransactionEntity(
                id = newId("tx"), householdId = product.householdId, productId = product.id,
                productNameAr = product.nameAr, productNameEn = product.nameEn,
                type = TransactionType.MOVE.name, quantity = safeMove, unitCode = product.unitCode,
                price = 0.0, fromLocationId = fromLocationId, toLocationId = toLocationId,
                actorUid = uid, actorName = actorName(), note = null, timestampEpochMs = now,
            )
            dao.upsertTransaction(tx)

            pushToCloudSafely(OperationType.UPDATE, path) { cloudDb ->
                val wb = cloudDb.batch()
                movedWholeBatches.forEach { batId ->
                    wb.update(
                        hhDoc(cloudDb, product.householdId).collection("batches").document(batId),
                        mapOf("locationId" to toLocationId, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                splitBatches.forEach { (batId, stayQty) ->
                    wb.update(
                        hhDoc(cloudDb, product.householdId).collection("batches").document(batId),
                        mapOf("remainingQuantity" to stayQty, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                createdBatches.forEach { destEntity ->
                    wb.set(
                        hhDoc(cloudDb, product.householdId).collection("batches").document(destEntity.id),
                        batchCreateMap(destEntity, members)
                    )
                }
                movedPkgIds.forEach { pkgId ->
                    wb.update(
                        hhDoc(cloudDb, product.householdId).collection("packages").document(pkgId),
                        mapOf("locationId" to toLocationId, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                if (updatedProductDefaultLoc) {
                    wb.update(
                        hhDoc(cloudDb, product.householdId).collection("products").document(product.id),
                        mapOf("defaultLocationId" to toLocationId, "lastUsedEpochMs" to now, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                wb.set(hhDoc(cloudDb, product.householdId).collection("transactions").document(tx.id), txCreateMap(tx, members))
                wb.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductMetadata(
        product: Product,
        nameAr: String,
        nameEn: String,
        categoryId: String,
        defaultLocationId: String,
        estimatedDailyRate: Double,
        safetyMarginDays: Int,
        consumptionMode: ConsumptionMode,
        historyPeriodDays: Int,
        notes: String?,
        nearestExpirationMs: Long?,
        brand: String?,
        barcode: String?,
    ): Result<Unit> {
        val cleanAr = nameAr.trim().take(160)
        val cleanEn = nameEn.trim().take(160)
        if (cleanAr.isBlank() && cleanEn.isBlank()) return Result.failure(IllegalArgumentException("Name is required."))
        val safePeriod = when (historyPeriodDays) { 7, 30, 90 -> historyPeriodDays; else -> 30 }
        val safeRate = MeasurementEngine.roundSafe(estimatedDailyRate.coerceAtLeast(0.0), 4)
        val safeSafety = safetyMarginDays.coerceIn(0, 365)
        val now = System.currentTimeMillis()
        val path = "households/${product.householdId}/products/${product.id}"
        return try {
            requireUserId()
            dao.upsertProduct(
                ProductEntity(
                    id = product.id, householdId = product.householdId,
                    nameAr = cleanAr.ifBlank { cleanEn }, nameEn = cleanEn.ifBlank { cleanAr },
                    categoryId = categoryId, unitCode = product.unitCode, currentQuantity = product.currentQuantity,
                    defaultLocationId = defaultLocationId, packageCount = product.packageCount,
                    defaultPackageSize = product.defaultPackageSize, estimatedDailyRate = safeRate,
                    safetyMarginDays = safeSafety, consumptionMode = consumptionMode.name,
                    historyPeriodDays = safePeriod, avgPurchasePrice = product.avgPurchasePrice,
                    lastPurchasePrice = product.lastPurchasePrice, currency = product.currency,
                    barcode = barcode?.trim()?.take(64)?.takeIf { it.isNotBlank() },
                    brand = brand?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                    notes = notes?.trim()?.take(500)?.takeIf { it.isNotBlank() },
                    nearestExpirationMs = nearestExpirationMs,
                    lastUsedEpochMs = product.lastUsedEpochMs,
                    createdEpochMs = product.createdEpochMs, updatedEpochMs = now,
                )
            )
            val updateMap = mutableMapOf<String, Any?>(
                "nameAr" to cleanAr.ifBlank { cleanEn },
                "nameEn" to cleanEn.ifBlank { cleanAr },
                "categoryId" to categoryId,
                "defaultLocationId" to defaultLocationId,
                "estimatedDailyRate" to safeRate,
                "safetyMarginDays" to safeSafety.toLong(),
                "consumptionMode" to consumptionMode.name,
                "historyPeriodDays" to safePeriod.toLong(),
                "barcode" to (barcode?.trim()?.take(64)?.takeIf { it.isNotBlank() }),
                "brand" to (brand?.trim()?.take(120)?.takeIf { it.isNotBlank() }),
                "notes" to (notes?.trim()?.take(500)?.takeIf { it.isNotBlank() }),
                "nearestExpirationMs" to nearestExpirationMs,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            pushToCloudSafely(OperationType.UPDATE, path) { cloudDb ->
                hhDoc(cloudDb, product.householdId).collection("products").document(product.id).update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePackageOpened(pkg: ProductPackage): Result<Unit> {
        val next = when (pkg.state) {
            PackageState.UNOPENED -> PackageState.OPENED
            PackageState.OPENED -> PackageState.UNOPENED
            PackageState.EMPTY -> return Result.success(Unit)
        }
        val now = System.currentTimeMillis()
        val path = "households/${pkg.householdId}/packages/${pkg.id}"
        return try {
            requireUserId()
            dao.upsertPackage(
                PackageEntity(
                    id = pkg.id, householdId = pkg.householdId, productId = pkg.productId, label = pkg.label,
                    totalQuantity = pkg.totalQuantity, remainingQuantity = pkg.remainingQuantity,
                    unitCode = pkg.unitCode, locationId = pkg.locationId, state = next.name,
                    expirationEpochMs = pkg.expirationEpochMs,
                    openedEpochMs = if (next == PackageState.OPENED) now else pkg.openedEpochMs,
                    createdEpochMs = pkg.createdEpochMs, updatedEpochMs = now,
                )
            )
            pushToCloudSafely(OperationType.UPDATE, path) { cloudDb ->
                hhDoc(cloudDb, pkg.householdId).collection("packages").document(pkg.id).update(
                    mapOf(
                        "state" to next.name,
                        "openedEpochMs" to (if (next == PackageState.OPENED) now else (pkg.openedEpochMs ?: now)),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(product: Product, packages: List<ProductPackage>, batches: List<ProductBatch>): Result<Unit> {
        val path = "households/${product.householdId}/products/${product.id}"
        return try {
            requireUserId()
            dao.deletePackagesForProduct(product.id)
            dao.deleteBatchesForProduct(product.id)
            dao.deleteProduct(product.id)
            pushToCloudSafely(OperationType.DELETE, path) { cloudDb ->
                val wb = cloudDb.batch()
                packages.forEach { wb.delete(hhDoc(cloudDb, product.householdId).collection("packages").document(it.id)) }
                batches.forEach { wb.delete(hhDoc(cloudDb, product.householdId).collection("batches").document(it.id)) }
                wb.delete(hhDoc(cloudDb, product.householdId).collection("products").document(product.id))
                wb.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SHOPPING LIST ---

    suspend fun addShoppingItem(
        householdId: String,
        memberUids: List<String>,
        existingPending: List<ShoppingItem>,
        productId: String?,
        nameAr: String,
        nameEn: String,
        quantity: Double,
        unitCode: String,
        packageSize: Double = 1.0,
        estimatedPrice: Double = 0.0,
        autoSuggested: Boolean = false,
        reasonAr: String? = null,
        reasonEn: String? = null,
    ): Result<Boolean> {
        val cleanAr = nameAr.trim().take(160)
        val cleanEn = nameEn.trim().take(160)
        if (cleanAr.isBlank() && cleanEn.isBlank()) return Result.failure(IllegalArgumentException("Item name required."))
        // Duplicate prevention
        val duplicate = existingPending.any { item ->
            item.status == ShoppingStatus.PENDING && (
                (productId != null && item.productId == productId) ||
                    (cleanAr.isNotBlank() && item.nameAr.equals(cleanAr, ignoreCase = true)) ||
                    (cleanEn.isNotBlank() && item.nameEn.equals(cleanEn, ignoreCase = true))
                )
        }
        if (duplicate) return Result.success(false)

        val id = newId("shop")
        val path = "households/$householdId/shopping/$id"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val entity = ShoppingItemEntity(
                id = id, householdId = householdId, productId = productId,
                nameAr = cleanAr.ifBlank { cleanEn }, nameEn = cleanEn.ifBlank { cleanAr },
                quantity = MeasurementEngine.roundSafe(quantity.coerceAtLeast(0.01), 3),
                unitCode = unitCode.ifBlank { "piece" },
                packageSize = MeasurementEngine.roundSafe(packageSize.coerceAtLeast(0.0), 3),
                estimatedPrice = MeasurementEngine.roundSafe(estimatedPrice.coerceAtLeast(0.0), 2),
                actualPrice = 0.0,
                status = ShoppingStatus.PENDING.name,
                autoSuggested = autoSuggested,
                reasonAr = reasonAr?.take(240), reasonEn = reasonEn?.take(240),
                purchasedEpochMs = null, createdEpochMs = now, updatedEpochMs = now,
            )
            dao.upsertShoppingItem(entity)
            val payload = mapOf(
                "householdId" to householdId,
                "productId" to productId,
                "nameAr" to entity.nameAr,
                "nameEn" to entity.nameEn,
                "quantity" to entity.quantity,
                "unitCode" to entity.unitCode,
                "packageSize" to entity.packageSize,
                "estimatedPrice" to entity.estimatedPrice,
                "actualPrice" to 0.0,
                "status" to ShoppingStatus.PENDING.name,
                "autoSuggested" to autoSuggested,
                "reasonAr" to entity.reasonAr,
                "reasonEn" to entity.reasonEn,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            pushToCloudSafely(OperationType.CREATE, path) { cloudDb ->
                hhDoc(cloudDb, householdId).collection("shopping").document(id).set(payload).await()
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeShoppingPurchase(
        item: ShoppingItem,
        memberUids: List<String>,
        actualQuantity: Double,
        packageSize: Double,
        actualPrice: Double,
        expirationEpochMs: Long?,
        existingProduct: Product?,
        currency: String,
        defaultSafetyDays: Int,
        customUnits: List<MeasurementUnitDef>,
    ): Result<Unit> {
        val path = "households/${item.householdId}/shopping/${item.id}"
        return try {
            requireUserId()
            val now = System.currentTimeMillis()
            val safeQty = MeasurementEngine.roundSafe(actualQuantity.coerceAtLeast(0.01), 3)
            val safePkgSize = MeasurementEngine.roundSafe(packageSize.coerceAtLeast(0.01), 3)
            val safePrice = MeasurementEngine.roundSafe(actualPrice.coerceAtLeast(0.0), 2)
            val pkgCount = if (safePkgSize > 0.0 && safeQty >= safePkgSize) {
                (safeQty / safePkgSize).toInt().coerceIn(1, 50)
            } else 1

            val linkedProductId = if (existingProduct != null) {
                addStockToProduct(
                    product = existingProduct,
                    memberUids = memberUids,
                    addedQty = safeQty,
                    addedUnitCode = item.unitCode,
                    packageCountToAdd = pkgCount,
                    expirationEpochMs = expirationEpochMs,
                    purchasePrice = safePrice,
                    customUnits = customUnits,
                    note = "Purchased from shopping list",
                )
                existingProduct.id
            } else {
                addProductWithPackagesAndBatch(
                    householdId = item.householdId,
                    memberUids = memberUids,
                    draft = DraftInventoryItem(
                        nameAr = item.nameAr,
                        nameEn = item.nameEn,
                        packageCount = pkgCount,
                        packageSize = safePkgSize,
                        totalQuantity = safeQty,
                        unitCode = item.unitCode,
                        purchasePrice = safePrice,
                        expirationEpochMs = expirationEpochMs,
                    ),
                    currency = currency,
                    defaultSafetyDays = defaultSafetyDays,
                    customUnits = customUnits,
                ).getOrNull()
            }

            dao.upsertShoppingItem(
                ShoppingItemEntity(
                    id = item.id, householdId = item.householdId, productId = linkedProductId,
                    nameAr = item.nameAr, nameEn = item.nameEn, quantity = safeQty, unitCode = item.unitCode,
                    packageSize = safePkgSize, estimatedPrice = item.estimatedPrice, actualPrice = safePrice,
                    status = ShoppingStatus.PURCHASED.name, autoSuggested = item.autoSuggested,
                    reasonAr = item.reasonAr, reasonEn = item.reasonEn,
                    purchasedEpochMs = now, createdEpochMs = item.createdEpochMs, updatedEpochMs = now,
                )
            )
            val updateMap = mapOf(
                "quantity" to safeQty,
                "packageSize" to safePkgSize,
                "actualPrice" to safePrice,
                "status" to ShoppingStatus.PURCHASED.name,
                "purchasedEpochMs" to now,
                "productId" to linkedProductId,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            pushToCloudSafely(OperationType.UPDATE, path) { cloudDb ->
                hhDoc(cloudDb, item.householdId).collection("shopping").document(item.id).update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteShoppingItem(item: ShoppingItem): Result<Unit> {
        val path = "households/${item.householdId}/shopping/${item.id}"
        return try {
            requireUserId()
            dao.deleteShoppingItem(item.id)
            pushToCloudSafely(OperationType.DELETE, path) { cloudDb ->
                hhDoc(cloudDb, item.householdId).collection("shopping").document(item.id).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOM METADATA (CATEGORIES, UNITS, LOCATIONS) ---

    suspend fun addCustomMeta(
        householdId: String,
        memberUids: List<String>,
        kind: String, // CATEGORY, UNIT, LOCATION
        nameAr: String,
        nameEn: String,
        symbolAr: String? = null,
        symbolEn: String? = null,
        dimension: UnitDimension? = null,
        toBaseFactor: Double? = null,
        iconKey: String? = null,
    ): Result<String> {
        val cleanAr = nameAr.trim().take(100)
        val cleanEn = nameEn.trim().take(100)
        if (cleanAr.isBlank() && cleanEn.isBlank()) return Result.failure(IllegalArgumentException("Name is required."))
        val codeBase = (cleanEn.ifBlank { cleanAr }).uppercase().replace(Regex("[^A-Z0-9_]"), "_").take(24)
        val id = newId("meta")
        val code = if (codeBase.length >= 2) "${kind.take(1)}_${codeBase}_${id.takeLast(4)}" else id
        val path = "households/$householdId/meta/$id"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val entity = HouseholdMetaEntity(
                id = id, householdId = householdId, kind = kind, code = code,
                nameAr = cleanAr.ifBlank { cleanEn }, nameEn = cleanEn.ifBlank { cleanAr },
                symbolAr = symbolAr?.take(24), symbolEn = symbolEn?.take(24),
                dimension = dimension?.name, toBaseFactor = toBaseFactor, iconKey = iconKey?.take(40),
                createdEpochMs = now,
            )
            dao.upsertMeta(entity)
            val payload = mapOf(
                "householdId" to householdId,
                "kind" to kind,
                "code" to code,
                "nameAr" to entity.nameAr,
                "nameEn" to entity.nameEn,
                "symbolAr" to entity.symbolAr,
                "symbolEn" to entity.symbolEn,
                "dimension" to entity.dimension,
                "toBaseFactor" to entity.toBaseFactor,
                "iconKey" to entity.iconKey,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            pushToCloudSafely(OperationType.CREATE, path) { cloudDb ->
                hhDoc(cloudDb, householdId).collection("meta").document(id).set(payload).await()
            }
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ASSISTANT CONVERSATION MESSAGES ---

    suspend fun saveAssistantMessage(
        householdId: String,
        memberUids: List<String>,
        fromUser: Boolean,
        text: String,
    ): Result<Unit> {
        val clean = text.trim().take(8000)
        if (clean.isBlank()) return Result.success(Unit)
        val id = newId("msg")
        val path = "households/$householdId/messages/$id"
        return try {
            val uid = requireUserId()
            val members = safeMembers(memberUids, uid)
            val now = System.currentTimeMillis()
            val entity = AssistantMessageEntity(
                id = id, householdId = householdId, userId = uid,
                fromUser = fromUser, text = clean, timestampEpochMs = now,
            )
            dao.upsertMessage(entity)
            val payload = mapOf(
                "householdId" to householdId,
                "userId" to uid,
                "fromUser" to fromUser,
                "text" to clean,
                "timestampEpochMs" to now,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            pushToCloudSafely(OperationType.CREATE, path) { cloudDb ->
                hhDoc(cloudDb, householdId).collection("messages").document(id).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SERIALIZATION HELPERS (Zero @DocumentId "id" key, null optional keys stripped!) ---

    private fun productCreateMap(e: ProductEntity, members: List<String>): Map<String, Any> =
        mapOf(
            "householdId" to e.householdId,
            "nameAr" to e.nameAr,
            "nameEn" to e.nameEn,
            "categoryId" to e.categoryId,
            "unitCode" to e.unitCode,
            "currentQuantity" to e.currentQuantity,
            "defaultLocationId" to e.defaultLocationId,
            "packageCount" to e.packageCount.toLong(),
            "defaultPackageSize" to e.defaultPackageSize,
            "estimatedDailyRate" to e.estimatedDailyRate,
            "safetyMarginDays" to e.safetyMarginDays.toLong(),
            "consumptionMode" to e.consumptionMode,
            "historyPeriodDays" to e.historyPeriodDays.toLong(),
            "avgPurchasePrice" to e.avgPurchasePrice,
            "lastPurchasePrice" to e.lastPurchasePrice,
            "currency" to e.currency,
            "barcode" to e.barcode,
            "brand" to e.brand,
            "notes" to e.notes,
            "nearestExpirationMs" to e.nearestExpirationMs,
            "lastUsedEpochMs" to e.lastUsedEpochMs,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }

    private fun packageCreateMap(e: PackageEntity, members: List<String>): Map<String, Any> =
        mapOf(
            "householdId" to e.householdId,
            "productId" to e.productId,
            "label" to e.label,
            "totalQuantity" to e.totalQuantity,
            "remainingQuantity" to e.remainingQuantity,
            "unitCode" to e.unitCode,
            "locationId" to e.locationId,
            "state" to e.state,
            "expirationEpochMs" to e.expirationEpochMs,
            "openedEpochMs" to e.openedEpochMs,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }

    private fun batchCreateMap(e: BatchEntity, members: List<String>): Map<String, Any> =
        mapOf(
            "householdId" to e.householdId,
            "productId" to e.productId,
            "initialQuantity" to e.initialQuantity,
            "remainingQuantity" to e.remainingQuantity,
            "unitCode" to e.unitCode,
            "locationId" to e.locationId,
            "purchaseEpochMs" to e.purchaseEpochMs,
            "expirationEpochMs" to e.expirationEpochMs,
            "purchasePrice" to e.purchasePrice,
            "status" to e.status,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }

    private fun txCreateMap(e: TransactionEntity, members: List<String>): Map<String, Any> =
        mapOf(
            "householdId" to e.householdId,
            "productId" to e.productId,
            "productNameAr" to e.productNameAr,
            "productNameEn" to e.productNameEn,
            "type" to e.type,
            "quantity" to e.quantity,
            "unitCode" to e.unitCode,
            "price" to e.price,
            "fromLocationId" to e.fromLocationId,
            "toLocationId" to e.toLocationId,
            "actorUid" to e.actorUid,
            "actorName" to e.actorName,
            "note" to e.note,
            "timestampEpochMs" to e.timestampEpochMs,
            "memberUids" to members,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }
}
