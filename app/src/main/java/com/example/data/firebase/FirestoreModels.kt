package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.local.AssistantMessageEntity
import com.example.data.local.BatchEntity
import com.example.data.local.HouseholdEntity
import com.example.data.local.HouseholdMemberEntity
import com.example.data.local.HouseholdMetaEntity
import com.example.data.local.PackageEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.local.TransactionEntity
import com.example.domain.engine.MeasurementUnitDef
import com.example.domain.engine.UnitDimension
import com.example.domain.model.AssistantMessage
import com.example.domain.model.BatchStatus
import com.example.domain.model.CategoryDef
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.Household
import com.example.domain.model.HouseholdMember
import com.example.domain.model.HouseholdRole
import com.example.domain.model.InventoryTransaction
import com.example.domain.model.LocationDef
import com.example.domain.model.PackageState
import com.example.domain.model.Product
import com.example.domain.model.ProductBatch
import com.example.domain.model.ProductPackage
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingStatus
import com.example.domain.model.TransactionType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileFs(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val activeHouseholdId: String = "",
    val language: String = "ar",
    val themeMode: String = "SYSTEM",
    val currency: String = "SAR",
    val defaultSafetyDays: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HouseholdFs(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val currency: String = "SAR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): HouseholdEntity = HouseholdEntity(
        id = id,
        ownerId = ownerId,
        name = name,
        inviteCode = inviteCode,
        memberUidsCsv = memberUids.joinToString(","),
        currency = currency.ifBlank { "SAR" },
        createdEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedEpochMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class HouseholdMemberFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "MEMBER",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): HouseholdMemberEntity = HouseholdMemberEntity(
        id = "${householdId}_${userId.ifBlank { id }}",
        householdId = householdId,
        userId = userId.ifBlank { id },
        displayName = displayName,
        role = HouseholdRole.fromRaw(role).name,
        joinedEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class ProductFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val categoryId: String = "OTHER",
    val unitCode: String = "piece",
    val currentQuantity: Double = 0.0,
    val defaultLocationId: String = "KITCHEN",
    val packageCount: Long = 0L,
    val defaultPackageSize: Double = 1.0,
    val estimatedDailyRate: Double = 0.0,
    val safetyMarginDays: Long = 5L,
    val consumptionMode: String = "AUTO_HISTORY",
    val historyPeriodDays: Long = 30L,
    val avgPurchasePrice: Double = 0.0,
    val lastPurchasePrice: Double = 0.0,
    val currency: String = "SAR",
    val barcode: String? = null,
    val brand: String? = null,
    val notes: String? = null,
    val nearestExpirationMs: Long? = null,
    val lastUsedEpochMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): ProductEntity = ProductEntity(
        id = id,
        householdId = householdId,
        nameAr = nameAr,
        nameEn = nameEn,
        categoryId = categoryId.ifBlank { "OTHER" },
        unitCode = unitCode.ifBlank { "piece" },
        currentQuantity = currentQuantity.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        defaultLocationId = defaultLocationId.ifBlank { "KITCHEN" },
        packageCount = packageCount.toInt().coerceAtLeast(0),
        defaultPackageSize = defaultPackageSize.takeIf { it.isFinite() && it >= 0.0 } ?: 1.0,
        estimatedDailyRate = estimatedDailyRate.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        safetyMarginDays = safetyMarginDays.toInt().coerceIn(0, 365),
        consumptionMode = ConsumptionMode.fromRaw(consumptionMode).name,
        historyPeriodDays = when (historyPeriodDays.toInt()) { 7, 30, 90 -> historyPeriodDays.toInt(); else -> 30 },
        avgPurchasePrice = avgPurchasePrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        lastPurchasePrice = lastPurchasePrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        currency = currency.ifBlank { "SAR" },
        barcode = barcode,
        brand = brand,
        notes = notes,
        nearestExpirationMs = nearestExpirationMs,
        lastUsedEpochMs = lastUsedEpochMs.coerceAtLeast(0L),
        createdEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedEpochMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        dirty = false,
    )
}

@Keep
@IgnoreExtraProperties
data class PackageFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val productId: String = "",
    val label: String = "",
    val totalQuantity: Double = 1.0,
    val remainingQuantity: Double = 0.0,
    val unitCode: String = "piece",
    val locationId: String = "KITCHEN",
    val state: String = "UNOPENED",
    val expirationEpochMs: Long? = null,
    val openedEpochMs: Long? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): PackageEntity = PackageEntity(
        id = id,
        householdId = householdId,
        productId = productId,
        label = label,
        totalQuantity = totalQuantity.takeIf { it.isFinite() && it > 0.0 } ?: 1.0,
        remainingQuantity = remainingQuantity.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        unitCode = unitCode.ifBlank { "piece" },
        locationId = locationId.ifBlank { "KITCHEN" },
        state = PackageState.fromRaw(state).name,
        expirationEpochMs = expirationEpochMs,
        openedEpochMs = openedEpochMs,
        createdEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedEpochMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class BatchFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val productId: String = "",
    val initialQuantity: Double = 0.0,
    val remainingQuantity: Double = 0.0,
    val unitCode: String = "piece",
    val locationId: String = "KITCHEN",
    val purchaseEpochMs: Long = 0L,
    val expirationEpochMs: Long? = null,
    val purchasePrice: Double = 0.0,
    val status: String = "ACTIVE",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): BatchEntity = BatchEntity(
        id = id,
        householdId = householdId,
        productId = productId,
        initialQuantity = initialQuantity.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        remainingQuantity = remainingQuantity.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        unitCode = unitCode.ifBlank { "piece" },
        locationId = locationId.ifBlank { "KITCHEN" },
        purchaseEpochMs = purchaseEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
        expirationEpochMs = expirationEpochMs,
        purchasePrice = purchasePrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        status = BatchStatus.fromRaw(status).name,
        createdEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedEpochMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class TransactionFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val productId: String = "",
    val productNameAr: String = "",
    val productNameEn: String = "",
    val type: String = "ADD",
    val quantity: Double = 0.0,
    val unitCode: String = "piece",
    val price: Double = 0.0,
    val fromLocationId: String? = null,
    val toLocationId: String? = null,
    val actorUid: String = "",
    val actorName: String = "",
    val note: String? = null,
    val timestampEpochMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): TransactionEntity = TransactionEntity(
        id = id,
        householdId = householdId,
        productId = productId,
        productNameAr = productNameAr,
        productNameEn = productNameEn,
        type = TransactionType.fromRaw(type).name,
        quantity = quantity.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        unitCode = unitCode.ifBlank { "piece" },
        price = price.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        fromLocationId = fromLocationId,
        toLocationId = toLocationId,
        actorUid = actorUid,
        actorName = actorName,
        note = note,
        timestampEpochMs = timestampEpochMs.takeIf { it > 0L } ?: (createdAt?.toDate()?.time ?: System.currentTimeMillis()),
    )
}

@Keep
@IgnoreExtraProperties
data class ShoppingItemFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val productId: String? = null,
    val nameAr: String = "",
    val nameEn: String = "",
    val quantity: Double = 1.0,
    val unitCode: String = "piece",
    val packageSize: Double = 1.0,
    val estimatedPrice: Double = 0.0,
    val actualPrice: Double = 0.0,
    val status: String = "PENDING",
    val autoSuggested: Boolean = false,
    val reasonAr: String? = null,
    val reasonEn: String? = null,
    val purchasedEpochMs: Long? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): ShoppingItemEntity = ShoppingItemEntity(
        id = id,
        householdId = householdId,
        productId = productId,
        nameAr = nameAr,
        nameEn = nameEn,
        quantity = quantity.takeIf { it.isFinite() && it > 0.0 } ?: 1.0,
        unitCode = unitCode.ifBlank { "piece" },
        packageSize = packageSize.takeIf { it.isFinite() && it >= 0.0 } ?: 1.0,
        estimatedPrice = estimatedPrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        actualPrice = actualPrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
        status = ShoppingStatus.fromRaw(status).name,
        autoSuggested = autoSuggested,
        reasonAr = reasonAr,
        reasonEn = reasonEn,
        purchasedEpochMs = purchasedEpochMs,
        createdEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedEpochMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class HouseholdMetaFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val kind: String = "CATEGORY",
    val code: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val symbolAr: String? = null,
    val symbolEn: String? = null,
    val dimension: String? = null,
    val toBaseFactor: Double? = null,
    val iconKey: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): HouseholdMetaEntity = HouseholdMetaEntity(
        id = id,
        householdId = householdId,
        kind = kind,
        code = code,
        nameAr = nameAr,
        nameEn = nameEn,
        symbolAr = symbolAr,
        symbolEn = symbolEn,
        dimension = dimension,
        toBaseFactor = toBaseFactor,
        iconKey = iconKey,
        createdEpochMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class AssistantMessageFs(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val fromUser: Boolean = true,
    val text: String = "",
    val timestampEpochMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): AssistantMessageEntity = AssistantMessageEntity(
        id = id,
        householdId = householdId,
        userId = userId,
        fromUser = fromUser,
        text = text,
        timestampEpochMs = timestampEpochMs.takeIf { it > 0L } ?: (createdAt?.toDate()?.time ?: System.currentTimeMillis()),
    )
}

// --- Room Entity -> Domain Mappers ---

fun HouseholdEntity.toDomain() = Household(
    id = id,
    ownerId = ownerId,
    name = name,
    inviteCode = inviteCode,
    memberUids = memberUidsCsv.split(",").filter { it.isNotBlank() },
    currency = currency,
    createdEpochMs = createdEpochMs,
    updatedEpochMs = updatedEpochMs,
)

fun HouseholdMemberEntity.toDomain() = HouseholdMember(
    id = id,
    householdId = householdId,
    userId = userId,
    displayName = displayName,
    role = HouseholdRole.fromRaw(role),
    joinedEpochMs = joinedEpochMs,
)

fun ProductEntity.toDomain() = Product(
    id = id,
    householdId = householdId,
    nameAr = nameAr,
    nameEn = nameEn,
    categoryId = categoryId,
    unitCode = unitCode,
    currentQuantity = currentQuantity,
    defaultLocationId = defaultLocationId,
    packageCount = packageCount,
    defaultPackageSize = defaultPackageSize,
    estimatedDailyRate = estimatedDailyRate,
    safetyMarginDays = safetyMarginDays,
    consumptionMode = ConsumptionMode.fromRaw(consumptionMode),
    historyPeriodDays = historyPeriodDays,
    avgPurchasePrice = avgPurchasePrice,
    lastPurchasePrice = lastPurchasePrice,
    currency = currency,
    barcode = barcode,
    brand = brand,
    notes = notes,
    nearestExpirationMs = nearestExpirationMs,
    lastUsedEpochMs = lastUsedEpochMs,
    createdEpochMs = createdEpochMs,
    updatedEpochMs = updatedEpochMs,
)

fun PackageEntity.toDomain() = ProductPackage(
    id = id,
    householdId = householdId,
    productId = productId,
    label = label,
    totalQuantity = totalQuantity,
    remainingQuantity = remainingQuantity,
    unitCode = unitCode,
    locationId = locationId,
    state = PackageState.fromRaw(state),
    expirationEpochMs = expirationEpochMs,
    openedEpochMs = openedEpochMs,
    createdEpochMs = createdEpochMs,
    updatedEpochMs = updatedEpochMs,
)

fun BatchEntity.toDomain() = ProductBatch(
    id = id,
    householdId = householdId,
    productId = productId,
    initialQuantity = initialQuantity,
    remainingQuantity = remainingQuantity,
    unitCode = unitCode,
    locationId = locationId,
    purchaseEpochMs = purchaseEpochMs,
    expirationEpochMs = expirationEpochMs,
    purchasePrice = purchasePrice,
    status = BatchStatus.fromRaw(status),
    createdEpochMs = createdEpochMs,
    updatedEpochMs = updatedEpochMs,
)

fun TransactionEntity.toDomain() = InventoryTransaction(
    id = id,
    householdId = householdId,
    productId = productId,
    productNameAr = productNameAr,
    productNameEn = productNameEn,
    type = TransactionType.fromRaw(type),
    quantity = quantity,
    unitCode = unitCode,
    price = price,
    fromLocationId = fromLocationId,
    toLocationId = toLocationId,
    actorUid = actorUid,
    actorName = actorName,
    note = note,
    timestampEpochMs = timestampEpochMs,
)

fun ShoppingItemEntity.toDomain() = ShoppingItem(
    id = id,
    householdId = householdId,
    productId = productId,
    nameAr = nameAr,
    nameEn = nameEn,
    quantity = quantity,
    unitCode = unitCode,
    packageSize = packageSize,
    estimatedPrice = estimatedPrice,
    actualPrice = actualPrice,
    status = ShoppingStatus.fromRaw(status),
    autoSuggested = autoSuggested,
    reasonAr = reasonAr,
    reasonEn = reasonEn,
    purchasedEpochMs = purchasedEpochMs,
    createdEpochMs = createdEpochMs,
    updatedEpochMs = updatedEpochMs,
)

fun HouseholdMetaEntity.toCategoryOrNull(): CategoryDef? =
    if (kind == "CATEGORY") CategoryDef(code, nameAr, nameEn, iconKey ?: "inventory", custom = true) else null

fun HouseholdMetaEntity.toLocationOrNull(): LocationDef? =
    if (kind == "LOCATION") LocationDef(code, nameAr, nameEn, iconKey ?: "warehouse", custom = true) else null

fun HouseholdMetaEntity.toUnitOrNull(): MeasurementUnitDef? =
    if (kind == "UNIT") MeasurementUnitDef(
        code = code,
        nameAr = nameAr,
        nameEn = nameEn,
        symbolAr = symbolAr ?: nameAr,
        symbolEn = symbolEn ?: nameEn,
        dimension = UnitDimension.fromRaw(dimension),
        toBaseFactor = toBaseFactor?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0,
        custom = true,
    ) else null

fun AssistantMessageEntity.toDomain() = AssistantMessage(
    id = id,
    householdId = householdId,
    userId = userId,
    fromUser = fromUser,
    text = text,
    timestampEpochMs = timestampEpochMs,
)
