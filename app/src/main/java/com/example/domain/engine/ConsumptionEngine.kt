package com.example.domain.engine

import com.example.domain.model.ConsumptionMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sqrt

const val MILLIS_PER_DAY = 86_400_000L

/**
 * Calculates total quantities from package structures while keeping package counts distinct.
 * Examples:
 * - 5 packages × 1 kg = 5 kg (5 pkgs)
 * - 1 package × 5 kg = 5 kg (1 pkg)
 * - 5 packages × 5 kg = 25 kg (5 pkgs)
 * - 2 cartons × 12 bottles × 500 ml = 12000 ml (12 L)
 */
object PackageCalculator {
    data class PackageTotal(
        val packageCount: Int,
        val innerCount: Int,
        val unitSize: Double,
        val totalQuantity: Double,
        val unitCode: String,
    )

    fun calculateTotal(
        packageCount: Int,
        unitSize: Double,
        unitCode: String,
        innerCount: Int = 1,
        normalizeLargeMetric: Boolean = false,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): PackageTotal {
        val safeCount = packageCount.coerceAtLeast(1)
        val safeInner = innerCount.coerceAtLeast(1)
        val safeSize = if (unitSize.isFinite() && unitSize > 0.0) unitSize else 0.0
        val rawTotal = MeasurementEngine.roundSafe(safeCount * safeInner * safeSize, 6)
        if (normalizeLargeMetric) {
            val code = MeasurementEngine.normalizeCode(unitCode, customUnits)
            if (code == "ml" && rawTotal >= 1000.0) {
                return PackageTotal(safeCount, safeInner, safeSize, MeasurementEngine.convert(rawTotal, "ml", "l", customUnits), "l")
            }
            if (code == "g" && rawTotal >= 1000.0) {
                return PackageTotal(safeCount, safeInner, safeSize, MeasurementEngine.convert(rawTotal, "g", "kg", customUnits), "kg")
            }
        }
        return PackageTotal(safeCount, safeInner, safeSize, rawTotal, MeasurementEngine.normalizeCode(unitCode, customUnits))
    }
}

enum class RateSource(val labelAr: String, val labelEn: String) {
    HISTORY_7D("متوسط آخر 7 أيام (فعلي)", "7-day actual average"),
    HISTORY_30D("متوسط آخر 30 يوماً (فعلي)", "30-day actual average"),
    HISTORY_90D("متوسط آخر 90 يوماً (فعلي)", "90-day actual average"),
    USER_ESTIMATE("تقدير المستخدم", "User estimate"),
    NONE("لا توجد بيانات استهلاك بعد", "No consumption data yet");

    fun display(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class ConsumptionSample(
    val quantity: Double,
    val unitCode: String,
    val timestampEpochMs: Long,
)

data class HistoricalRateResult(
    val periodDays: Int,
    val totalConsumed: Double,
    val averageDaily: Double,
    val sampleCount: Int,
    val hasHighVariance: Boolean,
)

data class DepletionPrediction(
    val availableQuantity: Double,
    val unitCode: String,
    val dailyConsumption: Double,
    val weeklyConsumption: Double,
    val monthlyConsumption: Double,
    val yearlyConsumption: Double,
    val remainingDays: Double?,
    val expectedDepletionEpochMs: Long?,
    val recommendedPurchaseEpochMs: Long?,
    val daysUntilPurchase: Double?,
    val safetyMarginDays: Int,
    val rateSource: RateSource,
    val hasHighVariance: Boolean = false,
) {
    val hasPrediction: Boolean
        get() = remainingDays != null && remainingDays.isFinite() && dailyConsumption > 0.0

    val isOutOfStock: Boolean
        get() = availableQuantity <= 0.0

    val isLowStock: Boolean
        get() = isOutOfStock || (daysUntilPurchase != null && daysUntilPurchase <= 0.0)

    val wholeDaysRemaining: Int?
        get() = remainingDays?.let { floor(it).toInt().coerceAtLeast(0) }

    fun summarySentence(productName: String, isArabic: Boolean): String {
        if (isOutOfStock) {
            return if (isArabic) "نفد مخزون $productName ويحتاج إلى شراء."
            else "$productName is out of stock and needs restocking."
        }
        val days = remainingDays
        if (days == null || !days.isFinite()) {
            return if (isArabic) "أضف معدل استهلاك يومي لحساب مدة كفاية $productName."
            else "Add an estimated daily rate to predict how long $productName will last."
        }
        val roundedDays = if (days < 10.0) MeasurementEngine.formatQuantity(days, 1) else floor(days).toInt().toString()
        val estimateTagAr = if (rateSource == RateSource.USER_ESTIMATE) " (تقديرياً)" else ""
        val estimateTagEn = if (rateSource == RateSource.USER_ESTIMATE) " (estimated)" else ""
        return if (isArabic) {
            "الكمية المتوفرة من $productName ستكفي تقريباً $roundedDays يوماً$estimateTagAr."
        } else {
            "Your $productName supply will last approximately $roundedDays days$estimateTagEn."
        }
    }
}

/**
 * The Universal Consumption Engine.
 * Works generically across all compatible measurement dimensions with zero product-specific hardcoding.
 * Guarantees no division by zero, no NaN, and no Infinity.
 */
object ConsumptionEngine {

    fun computeHistoricalAverage(
        samples: List<ConsumptionSample>,
        periodDays: Int,
        targetUnitCode: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): HistoricalRateResult {
        val safePeriod = periodDays.coerceAtLeast(1)
        val windowStart = nowEpochMs - (safePeriod.toLong() * MILLIS_PER_DAY)
        val converted = samples
            .filter { it.timestampEpochMs in windowStart..nowEpochMs && it.quantity > 0.0 && it.quantity.isFinite() }
            .mapNotNull { sample ->
                if (MeasurementEngine.canConvert(sample.unitCode, targetUnitCode, customUnits)) {
                    MeasurementEngine.convert(sample.quantity, sample.unitCode, targetUnitCode, customUnits)
                } else {
                    null
                }
            }
        if (converted.isEmpty()) {
            return HistoricalRateResult(safePeriod, 0.0, 0.0, 0, false)
        }
        val total = MeasurementEngine.roundSafe(converted.sum(), 6)
        val avgDaily = MeasurementEngine.roundSafe(total / safePeriod.toDouble(), 6)

        // Variability check across sample sizes
        val hasVariance = if (converted.size >= 3) {
            val mean = converted.average()
            if (mean > 0.0) {
                val variance = converted.map { (it - mean) * (it - mean) }.average()
                val cv = sqrt(variance) / mean
                cv > 0.45
            } else false
        } else false

        return HistoricalRateResult(
            periodDays = safePeriod,
            totalConsumed = total,
            averageDaily = avgDaily,
            sampleCount = converted.size,
            hasHighVariance = hasVariance,
        )
    }

    fun calculatePrediction(
        availableQty: Double,
        availableUnitCode: String,
        dailyRateQty: Double,
        dailyRateUnitCode: String = availableUnitCode,
        safetyMarginDays: Int = 5,
        nowEpochMs: Long = System.currentTimeMillis(),
        rateSource: RateSource = RateSource.USER_ESTIMATE,
        hasHighVariance: Boolean = false,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): DepletionPrediction {
        val safeAvail = if (availableQty.isFinite() && availableQty > 0.0) availableQty else 0.0
        val safeSafety = safetyMarginDays.coerceIn(0, 365)
        val normalizedUnit = MeasurementEngine.normalizeCode(availableUnitCode, customUnits)

        val convertedDaily = if (
            dailyRateQty.isFinite() &&
            dailyRateQty > 0.0 &&
            MeasurementEngine.canConvert(dailyRateUnitCode, normalizedUnit, customUnits)
        ) {
            MeasurementEngine.convert(dailyRateQty, dailyRateUnitCode, normalizedUnit, customUnits)
        } else {
            0.0
        }

        if (convertedDaily <= 0.0 || !convertedDaily.isFinite()) {
            return DepletionPrediction(
                availableQuantity = MeasurementEngine.roundSafe(safeAvail, 4),
                unitCode = normalizedUnit,
                dailyConsumption = 0.0,
                weeklyConsumption = 0.0,
                monthlyConsumption = 0.0,
                yearlyConsumption = 0.0,
                remainingDays = null,
                expectedDepletionEpochMs = null,
                recommendedPurchaseEpochMs = null,
                daysUntilPurchase = null,
                safetyMarginDays = safeSafety,
                rateSource = RateSource.NONE,
                hasHighVariance = false,
            )
        }

        val rawDays = safeAvail / convertedDaily
        val safeDays = if (rawDays.isFinite() && rawDays >= 0.0) MeasurementEngine.roundSafe(rawDays, 4) else null
        val depletionMs = safeDays?.let { nowEpochMs + (it * MILLIS_PER_DAY).roundToLong() }
        val purchaseMs = depletionMs?.let { it - (safeSafety.toLong() * MILLIS_PER_DAY) }
        val daysToBuy = safeDays?.let { MeasurementEngine.roundSafe(it - safeSafety.toDouble(), 2) }

        return DepletionPrediction(
            availableQuantity = MeasurementEngine.roundSafe(safeAvail, 4),
            unitCode = normalizedUnit,
            dailyConsumption = MeasurementEngine.roundSafe(convertedDaily, 4),
            weeklyConsumption = MeasurementEngine.roundSafe(convertedDaily * 7.0, 4),
            monthlyConsumption = MeasurementEngine.roundSafe(convertedDaily * 30.0, 4),
            yearlyConsumption = MeasurementEngine.roundSafe(convertedDaily * 365.0, 4),
            remainingDays = safeDays,
            expectedDepletionEpochMs = depletionMs,
            recommendedPurchaseEpochMs = purchaseMs,
            daysUntilPurchase = daysToBuy,
            safetyMarginDays = safeSafety,
            rateSource = rateSource,
            hasHighVariance = hasHighVariance,
        )
    }

    /**
     * Resolves the effective daily rate according to the user's selected mode
     * (AUTO_HISTORY with 7/30/90d fallback to USER_ESTIMATE if no history, ESTIMATED, or MANUAL).
     */
    fun resolvePredictionForProduct(
        availableQty: Double,
        unitCode: String,
        mode: ConsumptionMode,
        estimatedDailyRate: Double,
        historyPeriodDays: Int,
        safetyMarginDays: Int,
        samples: List<ConsumptionSample>,
        nowEpochMs: Long = System.currentTimeMillis(),
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): DepletionPrediction {
        val safePeriod = when (historyPeriodDays) {
            7, 30, 90 -> historyPeriodDays
            else -> 30
        }
        val history = computeHistoricalAverage(samples, safePeriod, unitCode, nowEpochMs, customUnits)
        val historySource = when (safePeriod) {
            7 -> RateSource.HISTORY_7D
            90 -> RateSource.HISTORY_90D
            else -> RateSource.HISTORY_30D
        }

        return when (mode) {
            ConsumptionMode.AUTO_HISTORY -> {
                if (history.sampleCount > 0 && history.averageDaily > 0.0) {
                    calculatePrediction(
                        availableQty = availableQty,
                        availableUnitCode = unitCode,
                        dailyRateQty = history.averageDaily,
                        dailyRateUnitCode = unitCode,
                        safetyMarginDays = safetyMarginDays,
                        nowEpochMs = nowEpochMs,
                        rateSource = historySource,
                        hasHighVariance = history.hasHighVariance,
                        customUnits = customUnits,
                    )
                } else if (estimatedDailyRate > 0.0) {
                    calculatePrediction(
                        availableQty = availableQty,
                        availableUnitCode = unitCode,
                        dailyRateQty = estimatedDailyRate,
                        dailyRateUnitCode = unitCode,
                        safetyMarginDays = safetyMarginDays,
                        nowEpochMs = nowEpochMs,
                        rateSource = RateSource.USER_ESTIMATE,
                        customUnits = customUnits,
                    )
                } else {
                    calculatePrediction(
                        availableQty = availableQty,
                        availableUnitCode = unitCode,
                        dailyRateQty = 0.0,
                        safetyMarginDays = safetyMarginDays,
                        nowEpochMs = nowEpochMs,
                        rateSource = RateSource.NONE,
                        customUnits = customUnits,
                    )
                }
            }
            ConsumptionMode.ESTIMATED -> {
                calculatePrediction(
                    availableQty = availableQty,
                    availableUnitCode = unitCode,
                    dailyRateQty = estimatedDailyRate,
                    dailyRateUnitCode = unitCode,
                    safetyMarginDays = safetyMarginDays,
                    nowEpochMs = nowEpochMs,
                    rateSource = if (estimatedDailyRate > 0.0) RateSource.USER_ESTIMATE else RateSource.NONE,
                    customUnits = customUnits,
                )
            }
            ConsumptionMode.MANUAL -> {
                calculatePrediction(
                    availableQty = availableQty,
                    availableUnitCode = unitCode,
                    dailyRateQty = 0.0,
                    safetyMarginDays = safetyMarginDays,
                    nowEpochMs = nowEpochMs,
                    rateSource = RateSource.NONE,
                    customUnits = customUnits,
                )
            }
        }
    }
}

enum class ExpirationBucket(val labelAr: String, val labelEn: String) {
    EXPIRED("منتهي الصلاحية", "Expired"),
    EXPIRES_TODAY("ينتهي اليوم", "Expires Today"),
    WITHIN_3_DAYS("خلال 3 أيام", "Within 3 Days"),
    WITHIN_7_DAYS("خلال 7 أيام", "Within 7 Days"),
    WITHIN_30_DAYS("خلال 30 يوماً", "Within 30 Days"),
    SAFE("صالح", "Fresh"),
    NONE("بدون تاريخ انتهاء", "No Expiry");

    fun display(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    fun isUrgent(): Boolean = this == EXPIRED || this == EXPIRES_TODAY || this == WITHIN_3_DAYS
    fun isWarning(): Boolean = this == WITHIN_7_DAYS || this == WITHIN_30_DAYS
}

object ExpirationEngine {
    fun daysUntil(expirationEpochMs: Long?, nowEpochMs: Long = System.currentTimeMillis()): Int? {
        if (expirationEpochMs == null || expirationEpochMs <= 0L) return null
        val diff = expirationEpochMs - nowEpochMs
        return if (diff >= 0L) {
            (diff / MILLIS_PER_DAY).toInt()
        } else {
            -((abs(diff) + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt()
        }
    }

    fun classify(expirationEpochMs: Long?, nowEpochMs: Long = System.currentTimeMillis()): ExpirationBucket {
        val days = daysUntil(expirationEpochMs, nowEpochMs) ?: return ExpirationBucket.NONE
        return when {
            days < 0 -> ExpirationBucket.EXPIRED
            days == 0 -> ExpirationBucket.EXPIRES_TODAY
            days <= 3 -> ExpirationBucket.WITHIN_3_DAYS
            days <= 7 -> ExpirationBucket.WITHIN_7_DAYS
            days <= 30 -> ExpirationBucket.WITHIN_30_DAYS
            else -> ExpirationBucket.SAFE
        }
    }
}
