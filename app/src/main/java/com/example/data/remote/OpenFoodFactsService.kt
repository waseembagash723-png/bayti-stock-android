package com.example.data.remote

import android.util.Log
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.DraftInventoryItem
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = false)
data class OffProductResponse(
    val status: Int = 0,
    val code: String? = null,
    val product: OffProductData? = null,
)

@JsonClass(generateAdapter = false)
data class OffProductData(
    @Json(name = "product_name") val productName: String? = null,
    @Json(name = "product_name_ar") val productNameAr: String? = null,
    @Json(name = "product_name_en") val productNameEn: String? = null,
    val brands: String? = null,
    val quantity: String? = null,
    @Json(name = "product_quantity") val productQuantity: String? = null,
    @Json(name = "product_quantity_unit") val productQuantityUnit: String? = null,
    val categories: String? = null,
)

interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json?fields=product_name,product_name_ar,product_name_en,brands,quantity,product_quantity,product_quantity_unit,categories")
    suspend fun getProduct(@Path("barcode") barcode: String): OffProductResponse
}

sealed interface BarcodeLookupResult {
    data class Found(val item: DraftInventoryItem) : BarcodeLookupResult
    data class NotFound(val barcode: String) : BarcodeLookupResult
    data class Error(val message: String) : BarcodeLookupResult
}

/**
 * Real Open Food Facts public barcode database lookup via Retrofit + Moshi.
 * Never fabricates barcode metadata when a product is not found.
 */
class BarcodeLookupRepository {

    private val api: OpenFoodFactsApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "BaytiStockAndroid/1.0 (Household Inventory App)")
                    .build()
                chain.proceed(req)
            }
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl("https://world.openfoodfacts.org/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFoodFactsApi::class.java)
    }

    suspend fun lookup(rawBarcode: String): BarcodeLookupResult {
        val cleaned = ArabicNumberParser.normalizeDigits(rawBarcode).filter { it.isDigit() }
        if (cleaned.length < 4 || cleaned.length > 24) {
            return BarcodeLookupResult.Error("Invalid barcode format.")
        }
        return try {
            val response = api.getProduct(cleaned)
            val data = response.product
            if (response.status != 1 || data == null) {
                return BarcodeLookupResult.NotFound(cleaned)
            }
            val nameAr = data.productNameAr?.takeIf { it.isNotBlank() } ?: data.productName.orEmpty()
            val nameEn = data.productNameEn?.takeIf { it.isNotBlank() } ?: data.productName.orEmpty()
            if (nameAr.isBlank() && nameEn.isBlank()) {
                return BarcodeLookupResult.NotFound(cleaned)
            }

            val (qty, unitCode) = parseQuantityString(
                productQuantity = data.productQuantity,
                productQuantityUnit = data.productQuantityUnit,
                rawQuantity = data.quantity,
            )
            val categoryId = CatalogDefaults.normalizeCategoryId(data.categories ?: "$nameAr $nameEn")

            BarcodeLookupResult.Found(
                DraftInventoryItem(
                    nameAr = nameAr.ifBlank { nameEn }.take(150),
                    nameEn = nameEn.ifBlank { nameAr }.take(150),
                    packageCount = 1,
                    packageSize = qty,
                    totalQuantity = qty,
                    unitCode = unitCode,
                    categoryId = categoryId,
                    locationId = "KITCHEN",
                    brand = data.brands?.take(100),
                    barcode = cleaned,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("BarcodeLookup", "Failed to query Open Food Facts for $cleaned", e)
            BarcodeLookupResult.Error(e.localizedMessage ?: "Network error while checking barcode.")
        }
    }

    private fun parseQuantityString(
        productQuantity: String?,
        productQuantityUnit: String?,
        rawQuantity: String?,
    ): Pair<Double, String> {
        val directQty = productQuantity?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        if (directQty != null && !productQuantityUnit.isNullOrBlank()) {
            return directQty to MeasurementEngine.normalizeCode(productQuantityUnit)
        }
        val raw = rawQuantity?.trim().orEmpty()
        val match = Regex("(\\d+(?:[.,]\\d+)?)\\s*([a-zA-Z\\u0600-\\u06FF]+)").find(raw)
        if (match != null) {
            val num = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            val unit = match.groupValues[2]
            if (num != null && num.isFinite() && num > 0.0) {
                return num to MeasurementEngine.normalizeCode(unit)
            }
        }
        return 1.0 to "piece"
    }
}
