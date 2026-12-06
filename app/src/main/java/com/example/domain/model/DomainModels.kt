package com.example.domain.model

import com.example.domain.engine.DepletionPrediction
import com.example.domain.engine.ExpirationBucket
import java.util.UUID

data class Product(
    val id: String,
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
    val consumptionMode: ConsumptionMode,
    val historyPeriodDays: Int,
    val avgPurchasePrice: Double,
    val lastPurchasePrice: Double,
    val currency: String,
    val barcode: String? = null,
    val brand: String? = null,
    val notes: String? = null,
    val nearestExpirationMs: Long? = null,
    val lastUsedEpochMs: Long = 0L,
    val createdEpochMs: Long = System.currentTimeMillis(),
    val updatedEpochMs: Long = System.currentTimeMillis(),
) {
    fun displayName(isArabic: Boolean): String =
        if (isArabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }

    fun secondaryName(isArabic: Boolean): String? {
        val alt = if (isArabic) nameEn else nameAr
        val primary = displayName(isArabic)
        return alt.takeIf { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
    }
}

data class ProductPackage(
    val id: String,
    val householdId: String,
    val productId: String,
    val label: String,
    val totalQuantity: Double,
    val remainingQuantity: Double,
    val unitCode: String,
    val locationId: String,
    val state: PackageState,
    val expirationEpochMs: Long? = null,
    val openedEpochMs: Long? = null,
    val createdEpochMs: Long = System.currentTimeMillis(),
    val updatedEpochMs: Long = System.currentTimeMillis(),
)

data class ProductBatch(
    val id: String,
    val householdId: String,
    val productId: String,
    val initialQuantity: Double,
    val remainingQuantity: Double,
    val unitCode: String,
    val locationId: String,
    val purchaseEpochMs: Long = System.currentTimeMillis(),
    val expirationEpochMs: Long? = null,
    val purchasePrice: Double = 0.0,
    val status: BatchStatus = BatchStatus.ACTIVE,
    val createdEpochMs: Long = System.currentTimeMillis(),
    val updatedEpochMs: Long = System.currentTimeMillis(),
)

data class InventoryTransaction(
    val id: String,
    val householdId: String,
    val productId: String,
    val productNameAr: String,
    val productNameEn: String,
    val type: TransactionType,
    val quantity: Double,
    val unitCode: String,
    val price: Double = 0.0,
    val fromLocationId: String? = null,
    val toLocationId: String? = null,
    val actorUid: String,
    val actorName: String,
    val note: String? = null,
    val timestampEpochMs: Long = System.currentTimeMillis(),
) {
    fun displayProductName(isArabic: Boolean): String =
        if (isArabic) productNameAr.ifBlank { productNameEn } else productNameEn.ifBlank { productNameAr }
}

data class ShoppingItem(
    val id: String,
    val householdId: String,
    val productId: String? = null,
    val nameAr: String,
    val nameEn: String,
    val quantity: Double,
    val unitCode: String,
    val packageSize: Double = 1.0,
    val estimatedPrice: Double = 0.0,
    val actualPrice: Double = 0.0,
    val status: ShoppingStatus = ShoppingStatus.PENDING,
    val autoSuggested: Boolean = false,
    val reasonAr: String? = null,
    val reasonEn: String? = null,
    val purchasedEpochMs: Long? = null,
    val createdEpochMs: Long = System.currentTimeMillis(),
    val updatedEpochMs: Long = System.currentTimeMillis(),
) {
    fun displayName(isArabic: Boolean): String =
        if (isArabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }
}

data class Household(
    val id: String,
    val ownerId: String,
    val name: String,
    val inviteCode: String,
    val memberUids: List<String>,
    val currency: String,
    val createdEpochMs: Long = System.currentTimeMillis(),
    val updatedEpochMs: Long = System.currentTimeMillis(),
)

data class HouseholdMember(
    val id: String,
    val householdId: String,
    val userId: String,
    val displayName: String,
    val role: HouseholdRole,
    val joinedEpochMs: Long = System.currentTimeMillis(),
)

data class AssistantMessage(
    val id: String,
    val householdId: String,
    val userId: String,
    val fromUser: Boolean,
    val text: String,
    val timestampEpochMs: Long = System.currentTimeMillis(),
)

data class ProductSummary(
    val product: Product,
    val prediction: DepletionPrediction,
    val packages: List<ProductPackage>,
    val batches: List<ProductBatch>,
    val quantityByLocation: Map<String, Double>,
    val nearestExpiryBucket: ExpirationBucket,
    val daysToNearestExpiry: Int?,
    val consumedToday: Double,
    val last7DaysDailyTotals: List<Double>, // oldest -> today (7 entries)
)

/**
 * Editable row in the Smart Bulk Review Table (text, voice, or camera extraction).
 */
data class DraftInventoryItem(
    val draftId: String = UUID.randomUUID().toString(),
    val nameAr: String = "",
    val nameEn: String = "",
    val packageCount: Int = 1,
    val packageSize: Double = 1.0,
    val totalQuantity: Double = 1.0,
    val unitCode: String = "piece",
    val categoryId: String = "OTHER",
    val locationId: String = "KITCHEN",
    val expirationEpochMs: Long? = null,
    val purchasePrice: Double = 0.0,
    val brand: String? = null,
    val barcode: String? = null,
    val notes: String? = null,
    val estimatedDailyRate: Double = 0.0,
    val clarificationQuestion: String? = null,
    val approximate: Boolean = false,
)

/**
 * Editable row for multi-item consumption extraction (e.g. voice or text batch consumption).
 */
data class DraftConsumptionItem(
    val draftId: String = UUID.randomUUID().toString(),
    val matchedProductId: String? = null,
    val spokenName: String = "",
    val quantity: Double = 0.0,
    val unitCode: String = "piece",
    val note: String? = null,
    val actionType: String = "CONSUME", // CONSUME, ADD, MOVE, EMPTY
    val targetLocationId: String? = null,
    val clarificationQuestion: String? = null,
)

data class ShoppingSuggestion(
    val productId: String,
    val nameAr: String,
    val nameEn: String,
    val suggestedQuantity: Double,
    val unitCode: String,
    val reasonAr: String,
    val reasonEn: String,
    val urgency: AlertSeverity,
    val estimatedPrice: Double,
)

enum class AlertSeverity { CRITICAL, WARNING, INFO }

data class AlertItem(
    val id: String,
    val productId: String,
    val titleAr: String,
    val titleEn: String,
    val bodyAr: String,
    val bodyEn: String,
    val severity: AlertSeverity,
    val categoryId: String,
)

data class DailyHomeReport(
    val addedTodayCount: Int,
    val consumedTodayCount: Int,
    val totalProducts: Int,
    val totalOpenPackages: Int,
    val lowStockCount: Int,
    val outOfStockCount: Int,
    val expiringSoonCount: Int,
    val expiredCount: Int,
    val spentToday: Double,
    val spentThisMonth: Double,
    val averageCoverageDays: Int?,
    val attentionProducts: List<ProductSummary>,
)

enum class ReportPeriod(val days: Int, val labelAr: String, val labelEn: String) {
    DAILY(1, "يومي", "Daily"),
    WEEKLY(7, "أسبوعي", "Weekly"),
    MONTHLY(30, "شهري", "Monthly"),
    ANNUAL(365, "سنوي", "Annual");

    fun display(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class TopConsumedRow(
    val productId: String,
    val nameAr: String,
    val nameEn: String,
    val totalConsumed: Double,
    val unitCode: String,
    val shareFraction: Float,
)

data class CategorySpendRow(
    val categoryId: String,
    val amount: Double,
    val shareFraction: Float,
)

data class PeriodReport(
    val period: ReportPeriod,
    val totalSpent: Double,
    val purchaseCount: Int,
    val averagePurchaseCost: Double,
    val estimatedMonthlyCost: Double,
    val consumptionEvents: Int,
    val wasteEvents: Int,
    val wasteValue: Double,
    val consumedSharePercent: Float,
    val topConsumed: List<TopConsumedRow>,
    val spendByCategory: List<CategorySpendRow>,
    val expiredCount: Int,
    val expiresTodayCount: Int,
    val expires3DaysCount: Int,
    val expires7DaysCount: Int,
    val expires30DaysCount: Int,
)

enum class SyncStatus { SYNCED, SYNCING, OFFLINE, ERROR }
