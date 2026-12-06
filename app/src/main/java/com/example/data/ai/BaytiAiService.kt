package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.MeasurementUnitDef
import com.example.domain.model.AssistantMessage
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.CategoryDef
import com.example.domain.model.DraftConsumptionItem
import com.example.domain.model.DraftInventoryItem
import com.example.domain.model.LocationDef
import com.example.domain.model.ProductSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private const val AI_TAG = "BaytiAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)

enum class CameraAnalysisMode {
    SINGLE_OR_MULTI_PRODUCTS,
    SHOPPING_RECEIPT,
    EXPIRATION_DATE,
    BARCODE_AND_LABEL,
}

data class CameraVisionResult(
    val items: List<DraftInventoryItem>,
    val detectedBarcode: String? = null,
    val summaryNote: String? = null,
)

/**
 * Gemini AI engine routed strictly through Firebase AI Logic (Firebase.ai + App Check).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic transient failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) and streaming responses.
 */
class BaytiAiService {

    private val bulkInventorySchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                description = "All household products extracted from user input.",
                items = Schema.obj(
                    properties = mapOf(
                        "nameAr" to Schema.string(description = "Clear Arabic product name."),
                        "nameEn" to Schema.string(description = "Clear English product name."),
                        "packageCount" to Schema.integer(description = "Number of packages/bags/bottles/cartons/boxes. Minimum 1."),
                        "packageSize" to Schema.double(description = "Size of ONE package expressed in unitCode. E.g. for '5 bottles of 1 liter', packageCount=5, packageSize=1, totalQuantity=5, unitCode='l'. For '3 bags of 4 kg', packageCount=3, packageSize=4, totalQuantity=12, unitCode='kg'."),
                        "totalQuantity" to Schema.double(description = "Total quantity = packageCount * packageSize in unitCode."),
                        "unitCode" to Schema.string(description = "Canonical unit code: ton, kg, g, mg, l, ml, piece, unit, box, carton, bag, bottle, package, can, pack, dozen, m, cm, mm, roll, pair, set, bundle, or custom unit."),
                        "categoryId" to Schema.string(description = "Category ID such as RICE_AND_FLOUR, SUGAR_AND_SWEETS, OILS, DAIRY, DRINKS, GRAINS, FOOD, MEAT, VEGETABLES, FRUITS, CLEANING, LAUNDRY, BATHROOM, PERSONAL_CARE, MEDICAL, ELECTRICAL, TOOLS, CLOTHING, STATIONERY, OTHER."),
                        "locationId" to Schema.string(description = "Storage location if mentioned, else sensible default: KITCHEN, MAIN_STORAGE, REFRIGERATOR, FREEZER, BATHROOM, LAUNDRY_ROOM, BEDROOM, GARAGE."),
                        "purchasePrice" to Schema.double(description = "Total price only if explicitly stated, otherwise 0.", nullable = true),
                        "expirationDateIso" to Schema.string(description = "YYYY-MM-DD expiration date ONLY if explicitly printed or stated. Never invent.", nullable = true),
                        "brand" to Schema.string(description = "Brand name only if clearly stated or visible.", nullable = true),
                        "notes" to Schema.string(description = "Extra factual note if mentioned.", nullable = true),
                        "approximate" to Schema.boolean(description = "True if user used approximate phrasing like about/almost/تقريباً/حوالي."),
                        "clarificationQuestion" to Schema.string(description = "Concise Arabic/English question ONLY when package size or unit weight is missing or unclear (e.g. '5 boxes of soap' without box weight).", nullable = true),
                    ),
                    optionalProperties = listOf("purchasePrice", "expirationDateIso", "brand", "notes", "clarificationQuestion"),
                ),
            ),
            "detectedBarcode" to Schema.string(description = "Exact numeric barcode digits ONLY if clearly readable in image.", nullable = true),
            "summaryNote" to Schema.string(description = "Short factual warning/note, e.g. if expiry date is unreadable or package is opaque.", nullable = true),
        ),
        optionalProperties = listOf("detectedBarcode", "summaryNote"),
    )

    private val batchActionsSchema = Schema.obj(
        properties = mapOf(
            "actions" to Schema.array(
                description = "All inventory consumption, addition, move, or depletion actions extracted from the user sentence.",
                items = Schema.obj(
                    properties = mapOf(
                        "actionType" to Schema.enumeration(
                            values = listOf("CONSUME", "ADD", "MOVE", "EMPTY"),
                            description = "CONSUME when used/consumed/ate/drank; ADD when bought/added; MOVE when transferred to another storage location; EMPTY when finished/ran out/خلص.",
                        ),
                        "matchedProductId" to Schema.string(description = "ID of the matching existing product from the provided list, or null if not found.", nullable = true),
                        "spokenName" to Schema.string(description = "Product name as mentioned by the user (Arabic or English)."),
                        "quantity" to Schema.double(description = "Numeric quantity for the action. Supports decimals like 0.25, 0.5, 1.5, 200."),
                        "unitCode" to Schema.string(description = "Canonical unit code: ton, kg, g, mg, l, ml, piece, unit, box, carton, bag, bottle, package, can, pack, dozen, m, cm, mm, roll, pair, set, bundle."),
                        "targetLocationId" to Schema.string(description = "Destination location ID for MOVE actions (KITCHEN, MAIN_STORAGE, REFRIGERATOR, FREEZER, BATHROOM, LAUNDRY_ROOM, BEDROOM, GARAGE).", nullable = true),
                        "note" to Schema.string(description = "Optional brief note.", nullable = true),
                        "clarificationQuestion" to Schema.string(description = "Concise question if ambiguous or product not found.", nullable = true),
                    ),
                    optionalProperties = listOf("matchedProductId", "targetLocationId", "note", "clarificationQuestion"),
                ),
            ),
        ),
    )

    private fun bulkConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bulkInventorySchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun actionsConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = batchActionsSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val bulkSystemInstruction = content {
        text(
            """
            You are the structured extraction engine of BAYTI STOCK (مخزون بيتي), a bilingual Arabic/English household inventory assistant.
            You understand Modern Standard Arabic, English, and Yemeni, Saudi/Gulf, Egyptian, and Levantine Arabic dialects.
            You understand Arabic-Indic digits (٠١٢٣٤٥٦٧٨٩), English digits, and spoken fractions (نص/نصف=0.5, ربع=0.25, ثلاثة أرباع=0.75, واحد ونص=1.5, اثنين ونص=2.5, كيسين=2, عبوتين=2, مئتين=200).

            STRICT PACKAGE & QUANTITY RULES:
            - NEVER confuse these four cases:
              1) "5 packages of 1 kg each" -> packageCount=5, packageSize=1, totalQuantity=5, unitCode="kg"
              2) "1 package of 5 kg" -> packageCount=1, packageSize=5, totalQuantity=5, unitCode="kg"
              3) "5 packages of 5 kg each" -> packageCount=5, packageSize=5, totalQuantity=25, unitCode="kg"
              4) "total of 5 kg" -> packageCount=1, packageSize=5, totalQuantity=5, unitCode="kg"
            - For nested packages like "2 cartons × 12 bottles × 500 ml", compute totalQuantity = 12, unitCode = "l" (or 12000 ml), packageCount = 2, packageSize = 6, and note "2 cartons × 12 × 500 ml".
            - When a product is described only by container count without weight/volume (e.g. "خمس علب صابون"), set unitCode="box", packageCount=5, packageSize=1, totalQuantity=5, and put a brief helpful Arabic clarificationQuestion asking for package size if needed.
            - NEVER invent expiration dates, brands, prices, or weights that are not stated or visibly printed.
            - For photographs of opaque packages, NEVER guess remaining contents inside — use ONLY visible printed label quantities and mention in summaryNote/clarificationQuestion that the user should verify remaining quantity.
            """.trimIndent()
        )
    }

    private val primaryBulkModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = bulkConfig(ThinkingLevel.LOW),
            systemInstruction = bulkSystemInstruction,
        )
    }

    private val fallbackBulkModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = bulkConfig(ThinkingLevel.MINIMAL),
            systemInstruction = bulkSystemInstruction,
        )
    }

    private val actionsSystemInstruction = content {
        text(
            """
            You extract household inventory operations (CONSUME, ADD, MOVE, EMPTY) from natural Arabic (including Yemeni, Saudi, Egyptian, Levantine dialects) and English sentences.
            Match each mentioned product to the closest existing product ID from the provided inventory list whenever possible.
            Convert spoken fractions accurately: كيلو ونصف=1.5 kg, ربع لتر=0.25 l, مئتين مل=200 ml, أربع بيضات=4 piece, نص كرتون=0.5 carton.
            If user says "خلص عندي الدقيق" / "flour ran out", use actionType="EMPTY" and quantity=0.
            If user says "انقل الزيت إلى المطبخ" / "move oil to kitchen", use actionType="MOVE" and set targetLocationId="KITCHEN".
            Never invent actions that were not mentioned.
            """.trimIndent()
        )
    }

    private val primaryActionsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = actionsConfig(ThinkingLevel.LOW),
            systemInstruction = actionsSystemInstruction,
        )
    }

    private val fallbackActionsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = actionsConfig(ThinkingLevel.MINIMAL),
            systemInstruction = actionsSystemInstruction,
        )
    }

    private val chatSystemInstruction = content {
        text(
            """
            You are BAYTI STOCK (مخزون بيتي), a warm, accurate, concise smart home inventory assistant.
            Respond in the same language the user writes in (default Arabic if unclear).
            CRITICAL GROUNDING RULES:
            - Answer EXCLUSIVELY using the real LIVE HOUSEHOLD DATABASE SNAPSHOT provided with each message.
            - NEVER hallucinate, fabricate, or estimate quantities, prices, or expiry dates not in the snapshot.
            - If a product has no consumption rate recorded yet, explicitly explain that more consumption records or a daily estimate are needed before predicting remaining days.
            - Clearly distinguish between actual recorded average consumption and user-estimated consumption.
            - Keep answers clean, structured, easy to scan, with exact numbers and units.
            """.trimIndent()
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = chatSystemInstruction,
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = chatSystemInstruction,
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary model transient failure; falling back: ${e.message}", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun extractBulkInventoryFromText(
        userText: String,
        categories: List<CategoryDef>,
        customUnits: List<MeasurementUnitDef>,
        locations: List<LocationDef>,
    ): Result<List<DraftInventoryItem>> {
        if (userText.isBlank()) return Result.failure(IllegalArgumentException("Empty input"))
        val prompt = buildString {
            appendLine("Available category IDs: ${categories.joinToString(", ") { it.id }}")
            appendLine("Available location IDs: ${locations.joinToString(", ") { it.id }}")
            if (customUnits.isNotEmpty()) {
                appendLine("Custom unit codes: ${customUnits.joinToString(", ") { "${it.code} (${it.nameAr}/${it.nameEn})" }}")
            }
            appendLine("Extract EVERY household product from this user description:")
            appendLine(userText.trim())
        }

        return try {
            val rawJson = runWithFallback(primaryBulkModel, fallbackBulkModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Empty AI response."))
            }
            val parsed = parseBulkInventoryJson(rawJson, categories, customUnits, locations)
            Result.success(parsed.items)
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Bulk extraction timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Bulk extraction failed", e)
            Result.failure(e)
        }
    }

    suspend fun extractBatchActionsFromText(
        userText: String,
        existingProducts: List<ProductSummary>,
        customUnits: List<MeasurementUnitDef>,
        locations: List<LocationDef>,
    ): Result<List<DraftConsumptionItem>> {
        if (userText.isBlank()) return Result.failure(IllegalArgumentException("Empty input"))
        val prompt = buildString {
            appendLine("Existing household products (id | nameAr | nameEn | available | unit):")
            existingProducts.take(150).forEach { s ->
                val p = s.product
                appendLine("- ${p.id} | ${p.nameAr} | ${p.nameEn} | ${MeasurementEngine.formatQuantity(p.currentQuantity)} | ${p.unitCode}")
            }
            appendLine("Locations: ${locations.joinToString(", ") { "${it.id} (${it.nameAr}/${it.nameEn})" }}")
            appendLine("User statement:")
            appendLine(userText.trim())
        }

        return try {
            val rawJson = runWithFallback(primaryActionsModel, fallbackActionsModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (rawJson.isBlank()) return Result.failure(IllegalStateException("Empty AI response."))
            val json = JSONObject(rawJson)
            val arr = json.optJSONArray("actions")
            val result = mutableListOf<DraftConsumptionItem>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val matchedId = obj.optString("matchedProductId", "").takeIf { it.isNotBlank() && it != "null" }
                    val validMatch = existingProducts.firstOrNull { it.product.id == matchedId }?.product?.id
                    val qty = obj.optDouble("quantity", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    val unitCode = MeasurementEngine.normalizeCode(obj.optString("unitCode", "piece"), customUnits)
                    val targetLoc = obj.optString("targetLocationId", "").takeIf { it.isNotBlank() && it != "null" }
                        ?.let { CatalogDefaults.normalizeLocationId(it, locations) }
                    result.add(
                        DraftConsumptionItem(
                            matchedProductId = validMatch,
                            spokenName = obj.optString("spokenName", "").trim(),
                            quantity = qty,
                            unitCode = unitCode,
                            actionType = obj.optString("actionType", "CONSUME").uppercase(Locale.ROOT),
                            targetLocationId = targetLoc,
                            note = obj.optString("note", "").takeIf { it.isNotBlank() && it != "null" },
                            clarificationQuestion = obj.optString("clarificationQuestion", "").takeIf { it.isNotBlank() && it != "null" },
                        )
                    )
                }
            }
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Action extraction timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Action extraction failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeProductImage(
        bitmap: Bitmap,
        mode: CameraAnalysisMode,
        categories: List<CategoryDef>,
        customUnits: List<MeasurementUnitDef>,
        locations: List<LocationDef>,
    ): Result<CameraVisionResult> {
        val resized = downscaleBitmap(bitmap, maxDim = 1280)
        val taskPrompt = when (mode) {
            CameraAnalysisMode.SINGLE_OR_MULTI_PRODUCTS ->
                "Inspect this photo of one or more household products or storage shelves. Extract every clearly identifiable product with its visible printed label weight/volume, brand, category, and any clearly printed expiration date. NEVER guess remaining contents of opaque packages — state clearly if the user must verify open/partial quantities."
            CameraAnalysisMode.SHOPPING_RECEIPT ->
                "Read this shopping receipt carefully. Extract every purchased household product, quantity, unit, and printed line price. Ignore tax/store promo headers."
            CameraAnalysisMode.EXPIRATION_DATE ->
                "Inspect this product packaging to read the printed expiration / best-before date (YYYY-MM-DD) and visible product name. If the date is blurry or ambiguous, leave expirationDateIso null and write a clear clarificationQuestion."
            CameraAnalysisMode.BARCODE_AND_LABEL ->
                "Read any clearly visible numeric barcode digits (EAN/UPC) into detectedBarcode, AND extract visible product label details if present. Never invent digits if blurry."
        }
        val promptContent = content {
            image(resized)
            text(
                """
                $taskPrompt
                Allowed category IDs: ${categories.joinToString(", ") { it.id }}
                Allowed location IDs: ${locations.joinToString(", ") { it.id }}
                """.trimIndent()
            )
        }

        return try {
            val rawJson = runWithFallback(primaryBulkModel, fallbackBulkModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (rawJson.isBlank()) return Result.failure(IllegalStateException("Empty AI vision response."))
            Result.success(parseBulkInventoryJson(rawJson, categories, customUnits, locations))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Vision analysis timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Vision analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun streamAssistantReply(
        userMessage: String,
        recentHistory: List<AssistantMessage>,
        liveDatabaseContext: String,
        isArabic: Boolean,
        onStreamingText: (String) -> Unit,
    ): Result<String> {
        val chatHistory = recentHistory.takeLast(10).map { msg ->
            content(if (msg.fromUser) "user" else "model") { text(msg.text) }
        }
        val groundedPrompt = buildString {
            appendLine("=== LIVE HOUSEHOLD DATABASE SNAPSHOT (AUTHORITATIVE) ===")
            appendLine(liveDatabaseContext)
            appendLine("=== END SNAPSHOT ===")
            appendLine("Preferred UI language: ${if (isArabic) "Arabic" else "English"}")
            appendLine("User question: ${userMessage.trim()}")
        }
        return try {
            val full = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = chatHistory)
                val sb = StringBuilder()
                chat.sendMessageStream(groundedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onStreamingText(sb.toString())
                    }
                }
                sb.toString()
            }
            if (full.isBlank()) Result.failure(IllegalStateException("Empty assistant response."))
            else Result.success(full.trim())
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Assistant stream timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Assistant stream failed", e)
            Result.failure(e)
        }
    }

    private fun parseBulkInventoryJson(
        rawJson: String,
        categories: List<CategoryDef>,
        customUnits: List<MeasurementUnitDef>,
        locations: List<LocationDef>,
    ): CameraVisionResult {
        val json = JSONObject(rawJson)
        val arr = json.optJSONArray("items")
        val items = mutableListOf<DraftInventoryItem>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val nameAr = obj.optString("nameAr", "").trim()
                val nameEn = obj.optString("nameEn", "").trim()
                if (nameAr.isBlank() && nameEn.isBlank()) continue

                val pkgCount = obj.optInt("packageCount", 1).coerceAtLeast(1)
                val pkgSizeRaw = obj.optDouble("packageSize", 1.0)
                val totalRaw = obj.optDouble("totalQuantity", 0.0)
                val pkgSize = if (pkgSizeRaw.isFinite() && pkgSizeRaw > 0.0) pkgSizeRaw else 1.0
                val total = if (totalRaw.isFinite() && totalRaw > 0.0) {
                    MeasurementEngine.roundSafe(totalRaw, 4)
                } else {
                    MeasurementEngine.roundSafe(pkgCount * pkgSize, 4)
                }
                val unitCode = MeasurementEngine.normalizeCode(obj.optString("unitCode", "piece"), customUnits)
                val catId = CatalogDefaults.normalizeCategoryId(obj.optString("categoryId", "OTHER"), categories)
                val locId = CatalogDefaults.normalizeLocationId(obj.optString("locationId", "KITCHEN"), locations)
                val price = obj.optDouble("purchasePrice", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                val expIso = obj.optString("expirationDateIso", "").takeIf { it.isNotBlank() && it != "null" }
                val expMs = parseIsoDate(expIso)

                items.add(
                    DraftInventoryItem(
                        nameAr = nameAr.ifBlank { nameEn }.take(150),
                        nameEn = nameEn.ifBlank { nameAr }.take(150),
                        packageCount = pkgCount,
                        packageSize = MeasurementEngine.roundSafe(pkgSize, 4),
                        totalQuantity = total,
                        unitCode = unitCode,
                        categoryId = catId,
                        locationId = locId,
                        expirationEpochMs = expMs,
                        purchasePrice = MeasurementEngine.roundSafe(price, 2),
                        brand = obj.optString("brand", "").takeIf { it.isNotBlank() && it != "null" }?.take(100),
                        notes = obj.optString("notes", "").takeIf { it.isNotBlank() && it != "null" }?.take(400),
                        approximate = obj.optBoolean("approximate", false),
                        clarificationQuestion = obj.optString("clarificationQuestion", "").takeIf { it.isNotBlank() && it != "null" },
                    )
                )
            }
        }
        val barcode = json.optString("detectedBarcode", "")
            .takeIf { it.isNotBlank() && it != "null" }
            ?.filter { it.isDigit() }
            ?.takeIf { it.length in 6..24 }
        val summaryNote = json.optString("summaryNote", "").takeIf { it.isNotBlank() && it != "null" }
        return CameraVisionResult(items, barcode, summaryNote)
    }

    private fun parseIsoDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return try {
            val d: Date? = fmt.parse(raw.trim().take(10))
            d?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun downscaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val w = (source.width * scale).roundToInt().coerceAtLeast(1)
        val h = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }
}
