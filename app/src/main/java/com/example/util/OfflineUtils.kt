package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.MeasurementUnitDef
import com.example.domain.model.DraftConsumptionItem
import com.example.domain.model.DraftInventoryItem
import com.example.domain.model.LocationDef
import com.example.domain.model.PeriodReport
import com.example.domain.model.ProductSummary
import com.example.domain.model.ShoppingItem
import com.example.domain.model.ShoppingStatus
import com.example.domain.model.ShoppingSuggestion

const val LOCAL_USER_ID = "local_device_user"
const val LOCAL_HOUSEHOLD_ID = "hh_local_device"

object NetworkUtils {
    fun isOnline(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Deterministic on-device engine so bulk text parsing, quick consumption parsing,
 * and instant inventory Q&A all work reliably WITHOUT internet using live Room data.
 */
object LocalOfflineEngine {

    private val unitAliasMap: List<Pair<List<String>, String>> = listOf(
        listOf("كيلوغرام", "كيلوجرام", "كيلو", "كجم", "كغ", "kg", "kilo", "kilogram") to "kg",
        listOf("غرام", "جرام", "جم", "غم", "gram", "grams", "gm", "g") to "g",
        listOf("مليلتر", "ملل", "ملي", "مل", "ml") to "ml",
        listOf("لتر", "ليتر", "لترات", "liter", "liters", "litre", "l") to "l",
        listOf("كرتون", "كراتين", "كرتونة", "carton", "cartons") to "carton",
        listOf("كيس", "أكياس", "اكياس", "شوال", "bag", "bags", "sack") to "bag",
        listOf("علبة", "علبه", "علب", "باكيت", "عبوة", "عبوه", "عبوات", "box", "boxes", "can", "pack") to "box",
        listOf("قارورة", "زجاجة", "زجاجه", "قنينة", "دبة", "دبه", "جالون", "bottle", "bottles") to "bottle",
        listOf("رول", "لفة", "لفات", "roll", "rolls") to "roll",
        listOf("حبة", "حبه", "حبات", "قطعة", "قطعه", "قطع", "بيضة", "بيضات", "بيض", "piece", "pieces", "pcs") to "piece",
    )

    private fun inferCategory(name: String): String {
        val n = name.lowercase()
        return when {
            listOf("أرز", "ارز", "رز", "دقيق", "طحين", "قمح", "شوفان", "rice", "flour", "wheat").any { it in n } -> "RICE_AND_FLOUR"
            listOf("سكر", "عسل", "مربى", "شوكولاته", "حلاوة", "sugar", "honey", "jam").any { it in n } -> "SUGAR_AND_SWEETS"
            listOf("زيت", "سمن", "زبدة", "oil", "ghee", "butter").any { it in n } -> "OILS"
            listOf("حليب", "لبن", "جبن", "زبادي", "بيض", "قشطة", "milk", "cheese", "yogurt", "egg").any { it in n } -> "DAIRY"
            listOf("لحم", "دجاج", "سمك", "تونة", "تونه", "meat", "chicken", "fish", "tuna").any { it in n } -> "MEAT"
            listOf("طماطم", "بطاطس", "بصل", "ثوم", "خيار", "جزر", "خس", "فلفل", "خضار", "tomato", "potato", "onion").any { it in n } -> "VEGETABLES"
            listOf("تفاح", "موز", "برتقال", "عنب", "ليمون", "تمر", "فواكه", "فاكهة", "apple", "banana", "orange").any { it in n } -> "FRUITS"
            listOf("ماء", "مياه", "عصير", "شاي", "قهوة", "نسكافيه", "مشروب", "water", "juice", "tea", "coffee").any { it in n } -> "DRINKS"
            listOf("صابون", "منظف", "كلور", "فلاش", "ديتول", "سائل صحون", "فيري", "تنظيف", "soap", "clean", "bleach").any { it in n } -> "CLEANING"
            listOf("غسيل", "مسحوق", "تايد", "اريال", "أريال", "معطر", "detergent", "laundry").any { it in n } -> "LAUNDRY"
            listOf("منديل", "مناديل", "ورق", "تواليت", "حمام", "شامبو", "معجون", "فرشاة", "tissue", "paper", "shampoo").any { it in n } -> "BATHROOM"
            listOf("دواء", "مسكن", "بندول", "فيتامين", "شاش", "medicine", "vitamin").any { it in n } -> "MEDICAL"
            listOf("قدر", "طنجرة", "مقلاة", "صحن", "كوب", "ملعقة", "أداة", "مفك", "pot", "pan", "tool").any { it in n } -> "TOOLS"
            listOf("لمبة", "بطارية", "شاحن", "سلك", "bulb", "battery", "cable").any { it in n } -> "ELECTRICAL"
            listOf("مكرونة", "معكرونة", "عدس", "فول", "حمص", "فاصوليا", "صلصة", "ملح", "بهار", "كمون", "pasta", "lentil", "salt").any { it in n } -> "FOOD"
            else -> "FOOD"
        }
    }

    private fun extractQtyAndUnit(segment: String, customUnits: List<MeasurementUnitDef>): Triple<Double, String, String> {
        var working = ArabicNumberParser.normalizeDigits(segment.trim())
            .replace(Regex("^(عندي|لدي|اشتريت|أضف|اضف|يوجد|فيه|في البيت|استهلكت|استخدمت|أخذت|اخذت|سحبت|طبخت|خلص|نفد|انتهى|bought|added|used|have)\\s+"), "")
            .trim()

        // Spoken duals/fractions & number words
        var detectedQty: Double? = null
        val spokenPairs = listOf(
            "واحد ونص" to 1.5, "واحد ونصف" to 1.5,
            "اثنين ونص" to 2.5, "اثنين ونصف" to 2.5,
            "ثلاثة أرباع" to 0.75, "ثلاثة ارباع" to 0.75,
            "كيسين" to 2.0, "علبتين" to 2.0, "عبوتين" to 2.0, "كرتونين" to 2.0, "لترين" to 2.0, "كيلوين" to 2.0, "حبتين" to 2.0,
            "خمسين" to 50.0, "خمسون" to 50.0, "أربعين" to 40.0, "اربعين" to 40.0,
            "ثلاثين" to 30.0, "ثلاثون" to 30.0, "عشرين" to 20.0, "عشرون" to 20.0,
            "نصف" to 0.5, "نص" to 0.5, "ربع" to 0.25, "ثلث" to 0.33,
            "عشرة" to 10.0, "عشر" to 10.0, "خمسة" to 5.0, "خمس" to 5.0,
            "أربعة" to 4.0, "أربع" to 4.0, "اربع" to 4.0, "ثلاثة" to 3.0, "ثلاث" to 3.0,
        )
        for ((phrase, value) in spokenPairs) {
            if (working.contains(phrase)) {
                detectedQty = value
                if (phrase !in listOf("كيسين", "علبتين", "عبوتين", "كرتونين", "لترين", "كيلوين", "حبتين")) {
                    working = working.replace(phrase, " ").trim()
                }
                break
            }
        }

        // Numeric pattern (e.g. 5, 2.5, 1/2)
        if (detectedQty == null) {
            val numRegex = Regex("(\\d+(?:[.,]\\d+)?)")
            val match = numRegex.find(working)
            if (match != null) {
                detectedQty = match.groupValues[1].replace(',', '.').toDoubleOrNull()
                working = working.removeRange(match.range).trim()
            }
        }

        var unitCode = "piece"
        for ((aliases, code) in unitAliasMap) {
            val found = aliases.firstOrNull { alias ->
                Regex("(^|\\s)${Regex.escape(alias)}(\\s|$)", RegexOption.IGNORE_CASE).containsMatchIn(working)
            }
            if (found != null) {
                unitCode = code
                working = working.replace(
                    Regex("(^|\\s)${Regex.escape(found)}(\\s|$)", RegexOption.IGNORE_CASE),
                    " "
                ).trim()
                break
            }
        }

        // Handle dual nouns unit mapping if still piece
        if (segment.contains("كيلوين")) unitCode = "kg"
        else if (segment.contains("لترين")) unitCode = "l"
        else if (segment.contains("كرتونين")) unitCode = "carton"
        else if (segment.contains("كيسين")) unitCode = "bag"
        else if (segment.contains("علبتين") || segment.contains("عبوتين")) unitCode = "box"

        // Clean leftover spoken words
        val cleanName = working
            .replace(Regex("^(كيسين|علبتين|عبوتين|كرتونين|لترين|كيلوين|حبتين|نصف|نص|ربع|ثلث|من|of)\\s+"), "")
            .replace(Regex("\\s+(من|في|بـ|ب)\\s*$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val normalizedUnit = MeasurementEngine.normalizeCode(unitCode, customUnits)
        val qty = (detectedQty ?: 1.0).coerceIn(0.01, 100_000.0)
        return Triple(qty, normalizedUnit, cleanName)
    }

    /**
     * Parses free-form lines or comma-separated Arabic/English inventory items offline.
     * Example: "10 كيلو أرز، 2 لتر زيت، 3 علب حليب"
     */
    fun parseBulkTextOffline(
        rawText: String,
        customUnits: List<MeasurementUnitDef>,
    ): List<DraftInventoryItem> {
        val segments = rawText
            .split(Regex("[\\n،,;]+|\\s+و(?=\\s*(?:\\d|نصف|نص|ربع|كيس|علب|عبو|كرتون|كيلو|لتر|حبتين|خمس|ثلاث|أربع))"))
            .map { it.trim() }
            .filter { it.length >= 2 }

        return segments.mapNotNull { seg ->
            val (qty, unit, name) = extractQtyAndUnit(seg, customUnits)
            val finalName = name.ifBlank { seg.take(40) }.trim()
            if (finalName.isBlank()) null
            else DraftInventoryItem(
                nameAr = finalName,
                nameEn = finalName,
                categoryId = inferCategory(finalName),
                packageCount = 1,
                packageSize = qty,
                totalQuantity = qty,
                unitCode = unit,
                locationId = if (inferCategory(finalName) in setOf("DAIRY", "MEAT", "VEGETABLES", "FRUITS")) "FRIDGE" else "KITCHEN",
            )
        }
    }

    /**
     * Parses quick daily consumption / empty / restock notes offline against existing Room items.
     */
    fun parseConsumptionOffline(
        rawText: String,
        summaries: List<ProductSummary>,
        customUnits: List<MeasurementUnitDef>,
    ): List<DraftConsumptionItem> {
        val segments = rawText
            .split(Regex("[\\n،,;]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }

        return segments.mapNotNull { seg ->
            val isEmpty = listOf("خلص", "نفد", "انتهى", "فارغ", "ran out", "empty", "finished").any { seg.contains(it, ignoreCase = true) }
            val isAdd = listOf("اشتريت", "أضفت", "اضفت", "زودت", "bought", "added", "restocked").any { seg.contains(it, ignoreCase = true) }
            val (qty, unit, name) = extractQtyAndUnit(seg, customUnits)
            val targetName = name.ifBlank { seg }
            val matched = summaries.firstOrNull { s ->
                val ar = s.product.nameAr
                val en = s.product.nameEn
                (ar.isNotBlank() && (targetName.contains(ar, true) || ar.contains(targetName, true))) ||
                    (en.isNotBlank() && (targetName.contains(en, true) || en.contains(targetName, true)))
            }
            if (targetName.isBlank() && matched == null) return@mapNotNull null
            DraftConsumptionItem(
                actionType = when {
                    isEmpty -> "EMPTY"
                    isAdd -> "ADD"
                    else -> "CONSUME"
                },
                matchedProductId = matched?.product?.id,
                spokenName = matched?.product?.nameAr ?: targetName,
                quantity = if (isEmpty) 0.0 else qty,
                unitCode = if (unit == "piece" && matched != null) matched.product.unitCode else unit,
            )
        }
    }

    /**
     * Generates an accurate, grounded, instant response directly from local Room inventory records
     * when the device has no internet connection.
     */
    fun answerFromLocalInventory(
        question: String,
        isArabic: Boolean,
        currencySymbol: String,
        summaries: List<ProductSummary>,
        shoppingItems: List<ShoppingItem>,
        suggestions: List<ShoppingSuggestion>,
        locations: List<LocationDef>,
        customUnits: List<MeasurementUnitDef>,
        monthlyReport: PeriodReport,
    ): String {
        val q = question.trim().lowercase()

        if (summaries.isEmpty()) {
            return if (isArabic) {
                "مخزون بيتك فارغ حالياً.\nابدأ بإضافة منتجاتك من زر (+) في الشاشة الرئيسية وسأجيبك فوراً عن الكميات ومدة الكفاية — حتى بدون إنترنت."
            } else {
                "Your home inventory is empty right now.\nTap the (+) button on the Home screen to add your first items — everything works completely offline."
            }
        }

        // 1. Check specific product mention first
        val matchedProducts = summaries.filter { s ->
            val ar = s.product.nameAr.trim().lowercase()
            val en = s.product.nameEn.trim().lowercase()
            val arWords = ar.split(" ").filter { it.length >= 2 }
            (ar.length >= 2 && q.contains(ar)) ||
                (en.length >= 2 && q.contains(en)) ||
                arWords.any { w -> q.contains(w) }
        }
        if (matchedProducts.isNotEmpty()) {
            return buildString {
                if (isArabic) appendLine("📦 من مخزونك المحلي (بدون إنترنت):")
                else appendLine("📦 From your local inventory (offline):")
                matchedProducts.take(5).forEach { s ->
                    val p = s.product
                    val qty = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isArabic, customUnits)
                    val loc = locations.firstOrNull { it.id == p.defaultLocationId }?.displayName(isArabic) ?: p.defaultLocationId
                    val days = s.prediction.remainingDays?.let {
                        val d = MeasurementEngine.formatQuantity(it, 0)
                        if (isArabic) "يكفي تقريباً $d يوم" else "lasts ~$d days"
                    } ?: (if (isArabic) "أضف معدل استهلاك يومي لحساب مدة الكفاية" else "set daily usage to calculate days left")
                    appendLine("• ${p.displayName(isArabic)}: $qty — $days")
                    appendLine(if (isArabic) "  المكان: $loc" else "  Location: $loc")
                    if (p.nearestExpirationMs != null) {
                        appendLine(
                            if (isArabic) "  أقرب انتهاء صلاحية: ${DateFormats.shortDate(p.nearestExpirationMs, true)}"
                            else "  Nearest expiry: ${DateFormats.shortDate(p.nearestExpirationMs, false)}"
                        )
                    }
                }
            }.trim()
        }

        // 2. Expiring / expired items
        if (listOf("صلاحية", "ينتهي", "منتهي", "الانتهاء", "expir").any { it in q }) {
            val expiring = summaries.filter {
                it.nearestExpiryBucket in setOf(
                    ExpirationBucket.EXPIRED,
                    ExpirationBucket.EXPIRES_TODAY,
                    ExpirationBucket.WITHIN_3_DAYS,
                    ExpirationBucket.WITHIN_7_DAYS,
                    ExpirationBucket.WITHIN_30_DAYS,
                )
            }.sortedBy { it.product.nearestExpirationMs ?: Long.MAX_VALUE }

            return if (expiring.isEmpty()) {
                if (isArabic) "✅ ممتاز! لا توجد منتجات مسجلة قريبة من انتهاء الصلاحية."
                else "✅ All good! No items are expiring soon."
            } else {
                buildString {
                    appendLine(if (isArabic) "⏰ المنتجات القريبة من انتهاء الصلاحية (${expiring.size}):" else "⏰ Expiring soon (${expiring.size}):")
                    expiring.take(8).forEach { s ->
                        val dateStr = DateFormats.shortDate(s.product.nearestExpirationMs, isArabic)
                        val qty = MeasurementEngine.formatWithUnit(s.product.currentQuantity, s.product.unitCode, isArabic, customUnits)
                        appendLine("• ${s.product.displayName(isArabic)} ($qty) — $dateStr")
                    }
                }.trim()
            }
        }

        // 3. Shopping / what to buy / low stock
        if (listOf("أشتري", "اشتري", "مشتريات", "ناقص", "نواقص", "منخفض", "نفد", "خلص", "buy", "shop", "low").any { it in q }) {
            val pending = shoppingItems.filter { it.status == ShoppingStatus.PENDING }
            val low = summaries.filter {
                it.prediction.isOutOfStock || (it.prediction.remainingDays != null && it.prediction.remainingDays <= it.product.safetyMarginDays)
            }
            return buildString {
                if (pending.isNotEmpty()) {
                    appendLine(if (isArabic) "🛒 في قائمة المشتريات (${pending.size}):" else "🛒 Pending shopping list (${pending.size}):")
                    pending.take(6).forEach {
                        val qty = MeasurementEngine.formatWithUnit(it.quantity, it.unitCode, isArabic, customUnits)
                        appendLine("• ${if (isArabic) it.nameAr else it.nameEn} — $qty")
                    }
                }
                if (suggestions.isNotEmpty() || low.isNotEmpty()) {
                    if (isNotEmpty()) appendLine()
                    appendLine(if (isArabic) "⚠️ منتجات منخفضة أو نفدت:" else "⚠️ Low or empty stock:")
                    low.take(6).forEach { s ->
                        val qty = MeasurementEngine.formatWithUnit(s.product.currentQuantity, s.product.unitCode, isArabic, customUnits)
                        appendLine("• ${s.product.displayName(isArabic)} ($qty)")
                    }
                }
                if (isEmpty()) {
                    append(if (isArabic) "✅ لا توجد نواقص حالياً ومخزونك في وضع آمن!" else "✅ Nothing urgent to buy right now!")
                }
            }.trim()
        }

        // 4. Spending / budget
        if (listOf("صرفت", "إنفاق", "انفاق", "ميزانية", "فلوس", "سعر", "تكلفة", "spend", "spent", "budget", "cost").any { it in q }) {
            val total = MeasurementEngine.formatQuantity(monthlyReport.totalSpent, 2)
            val avg = MeasurementEngine.formatQuantity(monthlyReport.averagePurchaseCost, 2)
            return if (isArabic) {
                "💰 ملخص الإنفاق هذا الشهر (من بياناتك المحلية):\n• إجمالي الإنفاق: $total $currencySymbol (${monthlyReport.purchaseCount} عملية شراء)\n• متوسط الشراء: $avg $currencySymbol\n• عمليات الاستهلاك: ${monthlyReport.consumptionEvents}"
            } else {
                "💰 This Month's Spending (local data):\n• Total spent: $total $currencySymbol (${monthlyReport.purchaseCount} purchases)\n• Avg purchase: $avg $currencySymbol\n• Consumption logs: ${monthlyReport.consumptionEvents}"
            }
        }

        // 5. General inventory overview
        val lowCount = summaries.count { it.prediction.isOutOfStock || (it.prediction.remainingDays != null && it.prediction.remainingDays <= 5.0) }
        return buildString {
            if (isArabic) {
                appendLine("🏠 ملخص مخزون بيتك (وضع بدون إنترنت):")
                appendLine("• إجمالي الأصناف: ${summaries.size} صنف")
                appendLine("• أصناف تحتاج انتباهاً قريباً: $lowCount")
                appendLine()
                appendLine("أبرز الأصناف الموجودة:")
            } else {
                appendLine("🏠 Home Stock Summary (Offline):")
                appendLine("• Total items: ${summaries.size}")
                appendLine("• Low/out of stock: $lowCount")
                appendLine()
                appendLine("Current items:")
            }
            summaries.take(8).forEach { s ->
                val qty = MeasurementEngine.formatWithUnit(s.product.currentQuantity, s.product.unitCode, isArabic, customUnits)
                val days = s.prediction.remainingDays?.let {
                    if (isArabic) " (يكفي ${MeasurementEngine.formatQuantity(it, 0)} يوم)"
                    else " (~${MeasurementEngine.formatQuantity(it, 0)}d left)"
                }.orEmpty()
                appendLine("• ${s.product.displayName(isArabic)}: $qty$days")
            }
            if (summaries.size > 8) {
                appendLine(if (isArabic) "... و ${summaries.size - 8} أصناف أخرى في قائمة المخزون." else "... and ${summaries.size - 8} more in Inventory.")
            }
        }.trim()
    }
}
