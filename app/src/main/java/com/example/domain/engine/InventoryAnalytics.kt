package com.example.domain.engine

import com.example.domain.model.AlertItem
import com.example.domain.model.AlertSeverity
import com.example.domain.model.BatchStatus
import com.example.domain.model.CategorySpendRow
import com.example.domain.model.DailyHomeReport
import com.example.domain.model.InventoryTransaction
import com.example.domain.model.LocationDef
import com.example.domain.model.PackageState
import com.example.domain.model.PeriodReport
import com.example.domain.model.Product
import com.example.domain.model.ProductBatch
import com.example.domain.model.ProductPackage
import com.example.domain.model.ProductSummary
import com.example.domain.model.ReportPeriod
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingStatus
import com.example.domain.model.ShoppingSuggestion
import com.example.domain.model.TopConsumedRow
import com.example.domain.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

object InventoryAnalytics {

    private fun startOfDayMs(nowEpochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun buildProductSummaries(
        products: List<Product>,
        packages: List<ProductPackage>,
        batches: List<ProductBatch>,
        transactions: List<InventoryTransaction>,
        customUnits: List<MeasurementUnitDef>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<ProductSummary> {
        val pkgsByProd = packages.groupBy { it.productId }
        val batsByProd = batches.groupBy { it.productId }
        val consumeTxByProd = transactions
            .filter { it.type == TransactionType.CONSUME }
            .groupBy { it.productId }
        val todayStart = startOfDayMs(nowEpochMs)

        return products.map { p ->
            val pPkgs = pkgsByProd[p.id].orEmpty()
            val pBats = batsByProd[p.id].orEmpty()
            val pConsumeTx = consumeTxByProd[p.id].orEmpty()

            val samples = pConsumeTx.map { ConsumptionSample(it.quantity, it.unitCode, it.timestampEpochMs) }
            val prediction = ConsumptionEngine.resolvePredictionForProduct(
                availableQty = p.currentQuantity,
                unitCode = p.unitCode,
                mode = p.consumptionMode,
                estimatedDailyRate = p.estimatedDailyRate,
                historyPeriodDays = p.historyPeriodDays,
                safetyMarginDays = p.safetyMarginDays,
                samples = samples,
                nowEpochMs = nowEpochMs,
                customUnits = customUnits,
            )

            // Aggregate quantities by storage location from active batches; fallback to defaultLocation
            val activeBats = pBats.filter { it.status == BatchStatus.ACTIVE && it.remainingQuantity > 0.0 }
            val byLocation = if (activeBats.isNotEmpty()) {
                val map = linkedMapOf<String, Double>()
                activeBats.forEach { b ->
                    map[b.locationId] = MeasurementEngine.roundSafe((map[b.locationId] ?: 0.0) + b.remainingQuantity, 4)
                }
                map
            } else if (p.currentQuantity > 0.0) {
                mapOf(p.defaultLocationId to p.currentQuantity)
            } else emptyMap()

            val nearestExpiry = activeBats.mapNotNull { it.expirationEpochMs }.minOrNull() ?: p.nearestExpirationMs
            val bucket = if (p.currentQuantity <= 0.0) ExpirationBucket.NONE else ExpirationEngine.classify(nearestExpiry, nowEpochMs)
            val daysToExp = if (p.currentQuantity <= 0.0) null else ExpirationEngine.daysUntil(nearestExpiry, nowEpochMs)

            var consumedToday = 0.0
            val last7 = DoubleArray(7)
            pConsumeTx.forEach { tx ->
                if (MeasurementEngine.canConvert(tx.unitCode, p.unitCode, customUnits)) {
                    val qty = MeasurementEngine.convert(tx.quantity, tx.unitCode, p.unitCode, customUnits)
                    if (tx.timestampEpochMs >= todayStart) consumedToday += qty
                    val daysAgo = ((todayStart - startOfDayMs(tx.timestampEpochMs)) / MILLIS_PER_DAY).toInt()
                    if (daysAgo in 0..6) {
                        last7[6 - daysAgo] += qty
                    }
                }
            }

            ProductSummary(
                product = p,
                prediction = prediction,
                packages = pPkgs,
                batches = pBats,
                quantityByLocation = byLocation,
                nearestExpiryBucket = bucket,
                daysToNearestExpiry = daysToExp,
                consumedToday = MeasurementEngine.roundSafe(consumedToday, 3),
                last7DaysDailyTotals = last7.map { MeasurementEngine.roundSafe(it, 3) },
            )
        }
    }

    fun buildAlerts(
        summaries: List<ProductSummary>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<AlertItem> {
        val alerts = mutableListOf<AlertItem>()
        for (s in summaries) {
            val p = s.product
            // Batch-level expiration alerts (never mix expiration between batches!)
            s.batches.filter { it.status == BatchStatus.ACTIVE && it.remainingQuantity > 0.0 && it.expirationEpochMs != null }
                .forEach { b ->
                    val bucket = ExpirationEngine.classify(b.expirationEpochMs, nowEpochMs)
                    val days = ExpirationEngine.daysUntil(b.expirationEpochMs, nowEpochMs) ?: 0
                    when (bucket) {
                        ExpirationBucket.EXPIRED -> alerts.add(
                            AlertItem(
                                id = "exp_${b.id}", productId = p.id, categoryId = p.categoryId,
                                severity = AlertSeverity.CRITICAL,
                                titleAr = "منتهي الصلاحية: ${p.nameAr}",
                                titleEn = "Expired: ${p.nameEn}",
                                bodyAr = "دفعة بكمية ${MeasurementEngine.formatQuantity(b.remainingQuantity)} انتهت منذ ${-days} يوم.",
                                bodyEn = "Batch of ${MeasurementEngine.formatQuantity(b.remainingQuantity)} expired ${-days}d ago.",
                            )
                        )
                        ExpirationBucket.EXPIRES_TODAY -> alerts.add(
                            AlertItem(
                                id = "exp_${b.id}", productId = p.id, categoryId = p.categoryId,
                                severity = AlertSeverity.CRITICAL,
                                titleAr = "ينتهي اليوم: ${p.nameAr}",
                                titleEn = "Expires today: ${p.nameEn}",
                                bodyAr = "تنتهي صلاحية هذه الدفعة اليوم.",
                                bodyEn = "This batch expires today.",
                            )
                        )
                        ExpirationBucket.WITHIN_3_DAYS -> alerts.add(
                            AlertItem(
                                id = "exp_${b.id}", productId = p.id, categoryId = p.categoryId,
                                severity = AlertSeverity.CRITICAL,
                                titleAr = "قريب الانتهاء: ${p.nameAr}",
                                titleEn = "Expiring very soon: ${p.nameEn}",
                                bodyAr = "تنتهي الصلاحية خلال $days أيام فقط.",
                                bodyEn = "Expires in $days day(s).",
                            )
                        )
                        ExpirationBucket.WITHIN_7_DAYS -> alerts.add(
                            AlertItem(
                                id = "exp_${b.id}", productId = p.id, categoryId = p.categoryId,
                                severity = AlertSeverity.WARNING,
                                titleAr = "تنبيه صلاحية: ${p.nameAr}",
                                titleEn = "Expiry reminder: ${p.nameEn}",
                                bodyAr = "تنتهي الصلاحية خلال $days أيام.",
                                bodyEn = "Expires in $days days.",
                            )
                        )
                        ExpirationBucket.WITHIN_30_DAYS -> alerts.add(
                            AlertItem(
                                id = "exp_${b.id}", productId = p.id, categoryId = p.categoryId,
                                severity = AlertSeverity.INFO,
                                titleAr = "تذكير صلاحية: ${p.nameAr}",
                                titleEn = "Expiry notice: ${p.nameEn}",
                                bodyAr = "تنتهي الصلاحية خلال $days يوماً.",
                                bodyEn = "Expires in $days days.",
                            )
                        )
                        else -> Unit
                    }
                }

            // Stock / depletion alerts
            when {
                p.currentQuantity <= 0.0 -> alerts.add(
                    AlertItem(
                        id = "oos_${p.id}", productId = p.id, categoryId = p.categoryId,
                        severity = AlertSeverity.CRITICAL,
                        titleAr = "نفد المخزون: ${p.nameAr}",
                        titleEn = "Out of stock: ${p.nameEn}",
                        bodyAr = "الكمية الحالية 0 — أضفه لقائمة المشتريات.",
                        bodyEn = "Remaining quantity is 0 — add to shopping list.",
                    )
                )
                s.prediction.hasPrediction && (s.prediction.remainingDays ?: 999.0) <= 3.0 -> alerts.add(
                    AlertItem(
                        id = "low_${p.id}", productId = p.id, categoryId = p.categoryId,
                        severity = AlertSeverity.CRITICAL,
                        titleAr = "سينفد قريباً: ${p.nameAr}",
                        titleEn = "Running out: ${p.nameEn}",
                        bodyAr = "يكفي لمدة ${MeasurementEngine.formatQuantity(s.prediction.remainingDays ?: 0.0, 1)} يوم فقط!",
                        bodyEn = "Only ~${MeasurementEngine.formatQuantity(s.prediction.remainingDays ?: 0.0, 1)} days left!",
                    )
                )
                s.prediction.isLowStock -> alerts.add(
                    AlertItem(
                        id = "buy_${p.id}", productId = p.id, categoryId = p.categoryId,
                        severity = AlertSeverity.WARNING,
                        titleAr = "موعد الشراء: ${p.nameAr}",
                        titleEn = "Time to buy: ${p.nameEn}",
                        bodyAr = "يكفي لمدة ${MeasurementEngine.formatQuantity(s.prediction.remainingDays ?: 0.0, 1)} يوم (ضمن هامش الأمان ${p.safetyMarginDays} أيام).",
                        bodyEn = "~${MeasurementEngine.formatQuantity(s.prediction.remainingDays ?: 0.0, 1)} days left (within ${p.safetyMarginDays}d safety margin).",
                    )
                )
            }
        }
        return alerts.sortedBy { it.severity.ordinal }
    }

    fun buildShoppingSuggestions(
        summaries: List<ProductSummary>,
        existingShopping: List<ShoppingItem>,
    ): List<ShoppingSuggestion> {
        val pendingProductIds = existingShopping
            .filter { it.status == ShoppingStatus.PENDING && !it.productId.isNullOrBlank() }
            .mapNotNull { it.productId }
            .toSet()

        val suggestions = mutableListOf<ShoppingSuggestion>()
        for (s in summaries) {
            val p = s.product
            if (p.id in pendingProductIds) continue
            val days = s.prediction.remainingDays
            when {
                p.currentQuantity <= 0.0 -> {
                    val qty = when {
                        s.prediction.monthlyConsumption > 0.0 -> ceil(s.prediction.monthlyConsumption)
                        p.defaultPackageSize > 0.0 -> p.defaultPackageSize
                        else -> 1.0
                    }
                    suggestions.add(
                        ShoppingSuggestion(
                            productId = p.id, nameAr = p.nameAr, nameEn = p.nameEn,
                            suggestedQuantity = qty, unitCode = p.unitCode,
                            reasonAr = "نفد من المنزل", reasonEn = "Out of stock",
                            urgency = AlertSeverity.CRITICAL,
                            estimatedPrice = p.lastPurchasePrice,
                        )
                    )
                }
                s.prediction.isLowStock && days != null -> {
                    val qty = when {
                        s.prediction.monthlyConsumption > 0.0 -> ceil(s.prediction.monthlyConsumption)
                        p.defaultPackageSize > 0.0 -> p.defaultPackageSize
                        else -> 1.0
                    }
                    suggestions.add(
                        ShoppingSuggestion(
                            productId = p.id, nameAr = p.nameAr, nameEn = p.nameEn,
                            suggestedQuantity = qty, unitCode = p.unitCode,
                            reasonAr = "يكفي ${MeasurementEngine.formatQuantity(days, 1)} يوم فقط",
                            reasonEn = "Only ${MeasurementEngine.formatQuantity(days, 1)} days left",
                            urgency = if (days <= 3.0) AlertSeverity.CRITICAL else AlertSeverity.WARNING,
                            estimatedPrice = p.lastPurchasePrice,
                        )
                    )
                }
            }
        }
        return suggestions.sortedBy { it.urgency.ordinal }
    }

    fun buildDailyHomeReport(
        summaries: List<ProductSummary>,
        transactions: List<InventoryTransaction>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): DailyHomeReport {
        val todayStart = startOfDayMs(nowEpochMs)
        val monthStart = nowEpochMs - 30L * MILLIS_PER_DAY
        val addedToday = transactions.count {
            (it.type == TransactionType.ADD || it.type == TransactionType.PURCHASE) && it.timestampEpochMs >= todayStart
        }
        val consumedToday = transactions.count {
            it.type == TransactionType.CONSUME && it.timestampEpochMs >= todayStart
        }
        val spentToday = MeasurementEngine.roundSafe(
            transactions.filter { it.type == TransactionType.PURCHASE && it.timestampEpochMs >= todayStart }.sumOf { it.price }, 2
        )
        val spentMonth = MeasurementEngine.roundSafe(
            transactions.filter { it.type == TransactionType.PURCHASE && it.timestampEpochMs >= monthStart }.sumOf { it.price }, 2
        )
        val openPkgs = summaries.sumOf { s -> s.packages.count { it.state != PackageState.EMPTY } }
        val oos = summaries.count { it.product.currentQuantity <= 0.0 }
        val low = summaries.count { it.product.currentQuantity > 0.0 && it.prediction.isLowStock }
        val expired = summaries.count { it.nearestExpiryBucket == ExpirationBucket.EXPIRED }
        val expiringSoon = summaries.count {
            it.nearestExpiryBucket == ExpirationBucket.EXPIRES_TODAY ||
                it.nearestExpiryBucket == ExpirationBucket.WITHIN_3_DAYS ||
                it.nearestExpiryBucket == ExpirationBucket.WITHIN_7_DAYS
        }
        val coverageVals = summaries.mapNotNull { it.prediction.remainingDays?.takeIf { d -> d.isFinite() && d >= 0.0 } }
        val avgCoverage = if (coverageVals.isNotEmpty()) coverageVals.average().roundToInt() else null
        val attention = summaries
            .filter {
                it.product.currentQuantity <= 0.0 ||
                    it.prediction.isLowStock ||
                    it.nearestExpiryBucket.isUrgent() ||
                    it.nearestExpiryBucket == ExpirationBucket.WITHIN_7_DAYS
            }
            .sortedBy { it.prediction.remainingDays ?: (if (it.product.currentQuantity <= 0.0) -1.0 else 999.0) }
            .take(6)

        return DailyHomeReport(
            addedTodayCount = addedToday,
            consumedTodayCount = consumedToday,
            totalProducts = summaries.size,
            totalOpenPackages = openPkgs,
            lowStockCount = low,
            outOfStockCount = oos,
            expiringSoonCount = expiringSoon,
            expiredCount = expired,
            spentToday = spentToday,
            spentThisMonth = spentMonth,
            averageCoverageDays = avgCoverage,
            attentionProducts = attention,
        )
    }

    fun buildPeriodReport(
        period: ReportPeriod,
        summaries: List<ProductSummary>,
        transactions: List<InventoryTransaction>,
        customUnits: List<MeasurementUnitDef>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): PeriodReport {
        val windowStart = nowEpochMs - period.days.toLong() * MILLIS_PER_DAY
        val inPeriod = transactions.filter { it.timestampEpochMs in windowStart..nowEpochMs }
        val purchases = inPeriod.filter { it.type == TransactionType.PURCHASE && it.price > 0.0 }
        val totalSpent = MeasurementEngine.roundSafe(purchases.sumOf { it.price }, 2)
        val avgPurchase = if (purchases.isNotEmpty()) MeasurementEngine.roundSafe(totalSpent / purchases.size, 2) else 0.0
        val estMonthly = if (period.days > 0) MeasurementEngine.roundSafe(totalSpent * (30.0 / period.days), 2) else 0.0
        val consumes = inPeriod.filter { it.type == TransactionType.CONSUME }
        val wastes = inPeriod.filter { it.type == TransactionType.WASTE }
        val wasteVal = MeasurementEngine.roundSafe(wastes.sumOf { it.price }, 2)

        val prodMap = summaries.associateBy { it.product.id }

        // Top consumed products (normalized by count of events + relative fraction for clean visual bars)
        val consumedByProd = consumes.groupBy { it.productId }.mapNotNull { (pid, list) ->
            val p = prodMap[pid]?.product ?: return@mapNotNull null
            val total = list.sumOf { tx ->
                if (MeasurementEngine.canConvert(tx.unitCode, p.unitCode, customUnits)) {
                    MeasurementEngine.convert(tx.quantity, tx.unitCode, p.unitCode, customUnits)
                } else 0.0
            }
            if (total <= 0.0) null else Triple(p, MeasurementEngine.roundSafe(total, 2), list.size)
        }.sortedByDescending { it.third.toDouble() + (if (it.second > 0) 0.1 else 0.0) }.take(5)

        val totalEventsForTop = consumedByProd.sumOf { it.third }.coerceAtLeast(1)
        val topRows = consumedByProd.map { (p, qty, events) ->
            TopConsumedRow(
                productId = p.id, nameAr = p.nameAr, nameEn = p.nameEn,
                totalConsumed = qty, unitCode = p.unitCode,
                shareFraction = (events.toFloat() / totalEventsForTop.toFloat()).coerceIn(0.05f, 1f),
            )
        }

        // Consumed vs Remaining share across all products that have initial/period movement
        val totalRemainingCount = summaries.count { it.product.currentQuantity > 0.0 }.toFloat()
        val consumedRatio = if (consumes.isEmpty() && totalRemainingCount == 0f) 0f
        else {
            val activeSum = summaries.sumOf { it.product.currentQuantity.coerceAtLeast(0.0) }
            val consumedSum = consumes.sumOf { it.quantity.coerceAtLeast(0.0) }
            val denom = activeSum + consumedSum
            if (denom > 0.0) ((consumedSum / denom) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
        }

        // Spend by category
        val spendByCatMap = linkedMapOf<String, Double>()
        purchases.forEach { tx ->
            val catId = prodMap[tx.productId]?.product?.categoryId ?: "OTHER"
            spendByCatMap[catId] = MeasurementEngine.roundSafe((spendByCatMap[catId] ?: 0.0) + tx.price, 2)
        }
        val catRows = spendByCatMap.entries
            .sortedByDescending { it.value }
            .map { (catId, amt) ->
                CategorySpendRow(
                    categoryId = catId,
                    amount = amt,
                    shareFraction = if (totalSpent > 0.0) (amt / totalSpent).toFloat().coerceIn(0f, 1f) else 0f,
                )
            }

        // Expiration batch counts
        val allActiveBatches = summaries.flatMap { it.batches }
            .filter { it.status == BatchStatus.ACTIVE && it.remainingQuantity > 0.0 && it.expirationEpochMs != null }
        var exp = 0; var today = 0; var d3 = 0; var d7 = 0; var d30 = 0
        allActiveBatches.forEach { b ->
            when (ExpirationEngine.classify(b.expirationEpochMs, nowEpochMs)) {
                ExpirationBucket.EXPIRED -> exp++
                ExpirationBucket.EXPIRES_TODAY -> today++
                ExpirationBucket.WITHIN_3_DAYS -> d3++
                ExpirationBucket.WITHIN_7_DAYS -> d7++
                ExpirationBucket.WITHIN_30_DAYS -> d30++
                else -> Unit
            }
        }

        return PeriodReport(
            period = period,
            totalSpent = totalSpent,
            purchaseCount = purchases.size,
            averagePurchaseCost = avgPurchase,
            estimatedMonthlyCost = estMonthly,
            consumptionEvents = consumes.size,
            wasteEvents = wastes.size,
            wasteValue = wasteVal,
            consumedSharePercent = consumedRatio,
            topConsumed = topRows,
            spendByCategory = catRows,
            expiredCount = exp,
            expiresTodayCount = today,
            expires3DaysCount = d3,
            expires7DaysCount = d7,
            expires30DaysCount = d30,
        )
    }

    /**
     * Builds a compact, exact live text snapshot of the household's real database records
     * for grounding the Gemini Smart Inventory Conversation Assistant.
     */
    fun buildLiveAssistantSnapshot(
        householdName: String,
        currency: String,
        summaries: List<ProductSummary>,
        transactions: List<InventoryTransaction>,
        shoppingItems: List<ShoppingItem>,
        suggestions: List<ShoppingSuggestion>,
        locations: List<LocationDef>,
        customUnits: List<MeasurementUnitDef>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = dateFmt.format(Date(nowEpochMs))
        val daily = buildDailyHomeReport(summaries, transactions, nowEpochMs)
        val locLookup = locations.associateBy { it.id }

        return buildString {
            appendLine("Date: $todayStr | Household: $householdName | Currency: $currency")
            appendLine("Totals: ${daily.totalProducts} products, ${daily.totalOpenPackages} active packages, ${daily.outOfStockCount} out-of-stock, ${daily.lowStockCount} low-stock, ${daily.expiredCount} expired, ${daily.expiringSoonCount} expiring <=7d.")
            appendLine("Activity today: ${daily.addedTodayCount} added/purchased, ${daily.consumedTodayCount} consumption records, spent today: ${daily.spentToday} $currency, spent last 30d: ${daily.spentThisMonth} $currency.")
            appendLine()
            if (summaries.isEmpty()) {
                appendLine("INVENTORY: Currently EMPTY (0 products registered).")
            } else {
                appendLine("INVENTORY PRODUCTS:")
                summaries.take(120).forEach { s ->
                    val p = s.product
                    val unitSym = MeasurementEngine.resolveUnit(p.unitCode, customUnits).symbol(false)
                    val pred = s.prediction
                    val rateInfo = if (pred.hasPrediction) {
                        val depDate = pred.expectedDepletionEpochMs?.let { dateFmt.format(Date(it)) } ?: "N/A"
                        val buyDate = pred.recommendedPurchaseEpochMs?.let { dateFmt.format(Date(it)) } ?: "N/A"
                        "daily=${MeasurementEngine.formatQuantity(pred.dailyConsumption, 2)} $unitSym, weekly=${MeasurementEngine.formatQuantity(pred.weeklyConsumption, 2)}, monthly=${MeasurementEngine.formatQuantity(pred.monthlyConsumption, 2)}, daysLeft=${MeasurementEngine.formatQuantity(pred.remainingDays ?: 0.0, 1)}, depletion=$depDate, buyBy=$buyDate, source=${pred.rateSource.name}"
                    } else {
                        "NO consumption rate recorded yet"
                    }
                    val locText = s.quantityByLocation.entries.joinToString(", ") { (lid, q) ->
                        val l = locLookup[lid]
                        "${l?.nameAr ?: lid}/${l?.nameEn ?: lid}: ${MeasurementEngine.formatQuantity(q, 2)} $unitSym"
                    }.ifBlank { locLookup[p.defaultLocationId]?.nameAr ?: p.defaultLocationId }
                    val expText = p.nearestExpirationMs?.let { " | nearestExpiry=${dateFmt.format(Date(it))} (${s.nearestExpiryBucket.name})" }.orEmpty()
                    appendLine("- ${p.nameAr} (${p.nameEn}): qty=${MeasurementEngine.formatQuantity(p.currentQuantity, 3)} $unitSym, pkgs=${p.packageCount}x${MeasurementEngine.formatQuantity(p.defaultPackageSize, 2)}, locations=[$locText], $rateInfo, consumedToday=${MeasurementEngine.formatQuantity(s.consumedToday, 2)} $unitSym, lastPrice=${p.lastPurchasePrice} ${p.currency}$expText")
                }
            }
            val pendingShop = shoppingItems.filter { it.status == ShoppingStatus.PENDING }
            if (pendingShop.isNotEmpty()) {
                appendLine()
                appendLine("CURRENT SHOPPING LIST (${pendingShop.size}):")
                pendingShop.forEach {
                    appendLine("- ${it.nameAr} (${it.nameEn}): ${MeasurementEngine.formatQuantity(it.quantity, 2)} ${it.unitCode}")
                }
            }
            if (suggestions.isNotEmpty()) {
                appendLine()
                appendLine("AUTO SHOPPING SUGGESTIONS (${suggestions.size}):")
                suggestions.forEach {
                    appendLine("- ${it.nameAr} (${it.nameEn}): suggested ${MeasurementEngine.formatQuantity(it.suggestedQuantity, 2)} ${it.unitCode} (${it.reasonAr} / ${it.reasonEn})")
                }
            }
        }
    }
}
