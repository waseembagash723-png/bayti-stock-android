package com.example

import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.ConsumptionEngine
import com.example.domain.engine.ConsumptionSample
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.ExpirationEngine
import com.example.domain.engine.IncompatibleUnitException
import com.example.domain.engine.InventoryAnalytics
import com.example.domain.engine.MILLIS_PER_DAY
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.PackageCalculator
import com.example.domain.engine.RateSource
import com.example.domain.model.BatchStatus
import com.example.domain.model.ConsumptionMode
import com.example.domain.model.PackageState
import com.example.domain.model.Product
import com.example.domain.model.ProductBatch
import com.example.domain.model.ProductPackage
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive unit test suite verifying Section 30 mathematical precision,
 * unit conversions, dimensional safety, Arabic/English numeral parsing,
 * package distinctions, multi-location sums, expiration buckets, and
 * duplicate-free smart shopping suggestions.
 */
class BaytiMathAndEngineTest {

    @Test
    fun `exact subtraction across same and compatible units`() {
        // 50 - 1.5 = 48.5 kg
        assertEquals(48.5, MeasurementEngine.subtract(50.0, "kg", 1.5, "kg"), 1e-6)
        // 5000 - 200 = 4800 ml
        assertEquals(4800.0, MeasurementEngine.subtract(5000.0, "ml", 200.0, "ml"), 1e-6)
        // 5 L - 200 ml = 4.8 L
        assertEquals(4.8, MeasurementEngine.subtract(5.0, "l", 200.0, "ml"), 1e-6)
        // 30 - 4 = 26 eggs
        assertEquals(26.0, MeasurementEngine.subtract(30.0, "piece", 4.0, "piece"), 1e-6)
        // Clamp to zero instead of negative
        assertEquals(0.0, MeasurementEngine.subtract(2.0, "kg", 5.0, "kg"), 1e-6)
    }

    @Test
    fun `exact metric unit conversions`() {
        assertEquals(1000.0, MeasurementEngine.convert(1.0, "l", "ml"), 1e-6)
        assertEquals(1000.0, MeasurementEngine.convert(1.0, "kg", "g"), 1e-6)
        assertEquals(1000.0, MeasurementEngine.convert(1.0, "ton", "kg"), 1e-6)
        assertEquals(0.2, MeasurementEngine.convert(200.0, "ml", "l"), 1e-6)
        assertEquals(12.0, MeasurementEngine.convert(1.0, "dozen", "piece"), 1e-6)
        assertEquals(100.0, MeasurementEngine.convert(1.0, "m", "cm"), 1e-6)
    }

    @Test(expected = IncompatibleUnitException::class)
    fun `rejects weight to volume conversion`() {
        MeasurementEngine.convert(1.0, "kg", "l")
    }

    @Test
    fun `canConvert returns false for incompatible dimensions`() {
        assertFalse(MeasurementEngine.canConvert("kg", "ml"))
        assertFalse(MeasurementEngine.canConvert("l", "g"))
        assertFalse(MeasurementEngine.canConvert("bag", "box"))
        assertTrue(MeasurementEngine.canConvert("كيلو", "جرام"))
        assertTrue(MeasurementEngine.canConvert("لتر", "مل"))
    }

    @Test
    fun `depletion prediction days and periods exact math`() {
        val now = 1_700_000_000_000L
        // 50 / 1.5 = 33.3333 days
        val rice = ConsumptionEngine.calculatePrediction(50.0, "kg", 1.5, "kg", safetyMarginDays = 5, nowEpochMs = now)
        assertEquals(33.3333, rice.remainingDays!!, 1e-3)
        assertEquals(10.5, rice.weeklyConsumption, 1e-4)
        assertEquals(45.0, rice.monthlyConsumption, 1e-4)
        assertEquals(547.5, rice.yearlyConsumption, 1e-4)
        assertNotNull(rice.expectedDepletionEpochMs)
        assertNotNull(rice.recommendedPurchaseEpochMs)

        // 5 L / 200 ml = 25 days
        val oil = ConsumptionEngine.calculatePrediction(5.0, "l", 200.0, "ml", safetyMarginDays = 5, nowEpochMs = now)
        assertEquals(25.0, oil.remainingDays!!, 1e-6)

        // 12 kg / 200 g = 60 days
        val detergent = ConsumptionEngine.calculatePrediction(12.0, "kg", 200.0, "g", safetyMarginDays = 7, nowEpochMs = now)
        assertEquals(60.0, detergent.remainingDays!!, 1e-6)
    }

    @Test
    fun `zero consumption produces no NaN or Infinity`() {
        val p = ConsumptionEngine.calculatePrediction(50.0, "kg", 0.0, "kg")
        assertFalse(p.hasPrediction)
        assertNull(p.remainingDays)
        assertNull(p.expectedDepletionEpochMs)
        assertEquals(RateSource.NONE, p.rateSource)
        assertEquals(0.0, p.dailyConsumption, 0.0)
        assertFalse(p.dailyConsumption.isNaN())
        assertFalse(p.dailyConsumption.isInfinite())
    }

    @Test
    fun `package distinction never confuses count vs size`() {
        val fiveByOne = PackageCalculator.calculateTotal(5, 1.0, "kg")
        val oneByFive = PackageCalculator.calculateTotal(1, 5.0, "kg")
        val fiveByFive = PackageCalculator.calculateTotal(5, 5.0, "kg")
        val cartons = PackageCalculator.calculateTotal(2, 500.0, "ml", innerCount = 12, normalizeLargeMetric = true)

        assertEquals(5.0, fiveByOne.totalQuantity, 1e-6)
        assertEquals(5, fiveByOne.packageCount)
        assertEquals(5.0, oneByFive.totalQuantity, 1e-6)
        assertEquals(1, oneByFive.packageCount)
        assertEquals(25.0, fiveByFive.totalQuantity, 1e-6)
        assertEquals(12.0, cartons.totalQuantity, 1e-6)
        assertEquals("l", cartons.unitCode)
    }

    @Test
    fun `arabic and english numerals decimals and fractions`() {
        assertEquals(50.0, ArabicNumberParser.parseNumberOrNull("٥٠")!!, 1e-6)
        assertEquals(1.5, ArabicNumberParser.parseNumberOrNull("١٫٥")!!, 1e-6)
        assertEquals(0.5, ArabicNumberParser.parseNumberOrNull("نصف")!!, 1e-6)
        assertEquals(0.25, ArabicNumberParser.parseNumberOrNull("ربع")!!, 1e-6)
        assertEquals(0.75, ArabicNumberParser.parseNumberOrNull("ثلاثة أرباع")!!, 1e-6)
        assertEquals(1.5, ArabicNumberParser.parseNumberOrNull("كيلو ونصف")!!, 1e-6)
        assertEquals(200.0, ArabicNumberParser.parseNumberOrNull("مئتين")!!, 1e-6)
        assertEquals(25.0, ArabicNumberParser.parseNumberOrNull("خمسة وعشرين")!!, 1e-6)
        assertEquals(1.5, ArabicNumberParser.parseNumberOrNull("1 1/2")!!, 1e-6)
        assertEquals(0.75, ArabicNumberParser.parseNumberOrNull("3/4")!!, 1e-6)
    }

    @Test
    fun `historical 7 30 and 90 day averages`() {
        val now = 1_700_000_000_000L
        val samples = listOf(
            ConsumptionSample(1.4, "kg", now - 1 * MILLIS_PER_DAY),
            ConsumptionSample(2.1, "kg", now - 3 * MILLIS_PER_DAY),
            ConsumptionSample(3.5, "kg", now - 6 * MILLIS_PER_DAY),
            ConsumptionSample(23.0, "kg", now - 20 * MILLIS_PER_DAY),
        )
        val avg7 = ConsumptionEngine.computeHistoricalAverage(samples, 7, "kg", now)
        assertEquals(1.0, avg7.averageDaily, 1e-4) // (1.4+2.1+3.5)/7 = 1.0

        val avg30 = ConsumptionEngine.computeHistoricalAverage(samples, 30, "kg", now)
        assertEquals(1.0, avg30.averageDaily, 1e-4) // 30/30 = 1.0

        val avg90 = ConsumptionEngine.computeHistoricalAverage(samples, 90, "kg", now)
        assertEquals(30.0 / 90.0, avg90.averageDaily, 1e-4)
    }

    @Test
    fun `expiration bucket classification`() {
        val now = 1_700_000_000_000L
        assertEquals(ExpirationBucket.EXPIRED, ExpirationEngine.classify(now - 2 * MILLIS_PER_DAY, now))
        assertEquals(ExpirationBucket.EXPIRES_TODAY, ExpirationEngine.classify(now + 1_000L, now))
        assertEquals(ExpirationBucket.WITHIN_3_DAYS, ExpirationEngine.classify(now + 2 * MILLIS_PER_DAY, now))
        assertEquals(ExpirationBucket.WITHIN_7_DAYS, ExpirationEngine.classify(now + 5 * MILLIS_PER_DAY, now))
        assertEquals(ExpirationBucket.WITHIN_30_DAYS, ExpirationEngine.classify(now + 15 * MILLIS_PER_DAY, now))
        assertEquals(ExpirationBucket.SAFE, ExpirationEngine.classify(now + 60 * MILLIS_PER_DAY, now))
        assertEquals(ExpirationBucket.NONE, ExpirationEngine.classify(null, now))
    }

    @Test
    fun `multi-location breakdown preserves total and shopping suggestions deduplicate`() {
        val prod = Product(
            id = "p_rice", householdId = "hh1",
            nameAr = "أرز", nameEn = "Rice",
            categoryId = "RICE_AND_FLOUR", unitCode = "kg",
            currentQuantity = 5.0, defaultLocationId = "MAIN_STORAGE",
            packageCount = 2, defaultPackageSize = 2.5,
            estimatedDailyRate = 2.0, safetyMarginDays = 5,
            consumptionMode = ConsumptionMode.ESTIMATED, historyPeriodDays = 30,
            avgPurchasePrice = 40.0, lastPurchasePrice = 40.0, currency = "SAR",
        )
        val pkgs = listOf(
            ProductPackage("pk1", "hh1", "p_rice", "#1", 2.5, 2.0, "kg", "KITCHEN", PackageState.OPENED),
            ProductPackage("pk2", "hh1", "p_rice", "#2", 2.5, 3.0, "kg", "MAIN_STORAGE", PackageState.UNOPENED),
        )
        val batches = listOf(
            ProductBatch("b1", "hh1", "p_rice", 5.0, 5.0, "kg", "MAIN_STORAGE", status = BatchStatus.ACTIVE)
        )
        val summaries = InventoryAnalytics.buildProductSummaries(listOf(prod), pkgs, batches, emptyList(), emptyList())
        assertEquals(1, summaries.size)
        val locSum = summaries.first().quantityByLocation.values.sum()
        assertEquals(5.0, locSum, 1e-6)

        // Without existing pending shopping item -> suggested
        val suggestionsBefore = InventoryAnalytics.buildShoppingSuggestions(summaries, emptyList())
        assertEquals(1, suggestionsBefore.size)

        // With existing pending shopping item for p_rice -> deduplicated (0 suggestions)
        val existingPending = listOf(
            ShoppingItem("s1", "hh1", "p_rice", "أرز", "Rice", 5.0, "kg", status = ShoppingStatus.PENDING)
        )
        val suggestionsAfter = InventoryAnalytics.buildShoppingSuggestions(summaries, existingPending)
        assertTrue(suggestionsAfter.isEmpty())
    }
}
