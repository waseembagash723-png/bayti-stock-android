package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "households")
data class HouseholdEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val name: String,
    val inviteCode: String,
    val memberUidsCsv: String,
    val currency: String,
    val createdEpochMs: Long,
    val updatedEpochMs: Long,
)

@Entity(
    tableName = "household_members",
    indices = [Index("householdId")]
)
data class HouseholdMemberEntity(
    @PrimaryKey val id: String, // householdId_userId
    val householdId: String,
    val userId: String,
    val displayName: String,
    val role: String,
    val joinedEpochMs: Long,
)

@Entity(
    tableName = "products",
    indices = [Index("householdId"), Index("categoryId"), Index("barcode")]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val nameAr: String,
    val nameEn: String,
    val categoryId: String,
    val unitCode: String,
    val currentQuantity: Double,
    val defaultLocationId: String,
    val packageCount: Int,
    val defaultPackageSize: Double,
    val estimatedDailyRate: Double,
    val safetyMarginDays: Int,
    val consumptionMode: String,
    val historyPeriodDays: Int,
    val avgPurchasePrice: Double,
    val lastPurchasePrice: Double,
    val currency: String,
    val barcode: String?,
    val brand: String?,
    val notes: String?,
    val nearestExpirationMs: Long?,
    val lastUsedEpochMs: Long,
    val createdEpochMs: Long,
    val updatedEpochMs: Long,
    val dirty: Boolean = false,
)

@Entity(
    tableName = "packages",
    indices = [Index("householdId"), Index("productId")]
)
data class PackageEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val productId: String,
    val label: String,
    val totalQuantity: Double,
    val remainingQuantity: Double,
    val unitCode: String,
    val locationId: String,
    val state: String,
    val expirationEpochMs: Long?,
    val openedEpochMs: Long?,
    val createdEpochMs: Long,
    val updatedEpochMs: Long,
)

@Entity(
    tableName = "batches",
    indices = [Index("householdId"), Index("productId")]
)
data class BatchEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val productId: String,
    val initialQuantity: Double,
    val remainingQuantity: Double,
    val unitCode: String,
    val locationId: String,
    val purchaseEpochMs: Long,
    val expirationEpochMs: Long?,
    val purchasePrice: Double,
    val status: String,
    val createdEpochMs: Long,
    val updatedEpochMs: Long,
)

@Entity(
    tableName = "transactions",
    indices = [Index("householdId"), Index("productId"), Index("timestampEpochMs")]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val productId: String,
    val productNameAr: String,
    val productNameEn: String,
    val type: String,
    val quantity: Double,
    val unitCode: String,
    val price: Double,
    val fromLocationId: String?,
    val toLocationId: String?,
    val actorUid: String,
    val actorName: String,
    val note: String?,
    val timestampEpochMs: Long,
)

@Entity(
    tableName = "shopping_items",
    indices = [Index("householdId"), Index("status")]
)
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val productId: String?,
    val nameAr: String,
    val nameEn: String,
    val quantity: Double,
    val unitCode: String,
    val packageSize: Double,
    val estimatedPrice: Double,
    val actualPrice: Double,
    val status: String,
    val autoSuggested: Boolean,
    val reasonAr: String?,
    val reasonEn: String?,
    val purchasedEpochMs: Long?,
    val createdEpochMs: Long,
    val updatedEpochMs: Long,
)

@Entity(
    tableName = "household_meta",
    indices = [Index("householdId"), Index("kind")]
)
data class HouseholdMetaEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val kind: String, // CATEGORY, UNIT, LOCATION
    val code: String,
    val nameAr: String,
    val nameEn: String,
    val symbolAr: String?,
    val symbolEn: String?,
    val dimension: String?,
    val toBaseFactor: Double?,
    val iconKey: String?,
    val createdEpochMs: Long,
)

@Entity(
    tableName = "assistant_messages",
    indices = [Index("householdId"), Index("timestampEpochMs")]
)
data class AssistantMessageEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val fromUser: Boolean,
    val text: String,
    val timestampEpochMs: Long,
)
