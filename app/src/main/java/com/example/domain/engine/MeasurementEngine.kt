package com.example.domain.engine

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs

enum class UnitDimension(val nameAr: String, val nameEn: String) {
    WEIGHT("الوزن", "Weight"),
    VOLUME("الحجم", "Volume"),
    COUNT("العدد والعبوات", "Count"),
    LENGTH("الطول", "Length"),
    OTHER("أخرى", "Other");

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn

    companion object {
        fun fromRaw(raw: String?): UnitDimension =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

data class MeasurementUnitDef(
    val code: String,
    val nameAr: String,
    val nameEn: String,
    val symbolAr: String,
    val symbolEn: String,
    val dimension: UnitDimension,
    val toBaseFactor: Double,
    val custom: Boolean = false,
) {
    fun label(isArabic: Boolean): String = if (isArabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }
    fun symbol(isArabic: Boolean): String = if (isArabic) symbolAr.ifBlank { nameAr } else symbolEn.ifBlank { nameEn }
}

class IncompatibleUnitException(
    val fromUnit: String,
    val toUnit: String,
    message: String = "Cannot convert between incompatible unit dimensions: $fromUnit -> $toUnit"
) : IllegalArgumentException(message)

object MeasurementEngine {

    val defaultUnits: List<MeasurementUnitDef> = listOf(
        // WEIGHT (base = gram)
        MeasurementUnitDef("ton", "طن", "Ton", "طن", "t", UnitDimension.WEIGHT, 1_000_000.0),
        MeasurementUnitDef("kg", "كيلوجرام", "Kilogram", "كجم", "kg", UnitDimension.WEIGHT, 1_000.0),
        MeasurementUnitDef("g", "جرام", "Gram", "جم", "g", UnitDimension.WEIGHT, 1.0),
        MeasurementUnitDef("mg", "ملليجرام", "Milligram", "ملجم", "mg", UnitDimension.WEIGHT, 0.001),

        // VOLUME (base = milliliter)
        MeasurementUnitDef("l", "لتر", "Liter", "لتر", "L", UnitDimension.VOLUME, 1_000.0),
        MeasurementUnitDef("ml", "ملليلتر", "Milliliter", "مل", "ml", UnitDimension.VOLUME, 1.0),

        // COUNT (base = piece; container count units remain countable with factor 1 unless packageSize is specified)
        MeasurementUnitDef("piece", "حبة / قطعة", "Piece", "قطعة", "pc", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("unit", "وحدة", "Unit", "وحدة", "unit", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("box", "علبة / صندوق", "Box", "علبة", "box", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("carton", "كرتون", "Carton", "كرتون", "ctn", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("bag", "كيس", "Bag", "كيس", "bag", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("bottle", "عبوة / زجاجة", "Bottle", "عبوة", "btl", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("package", "باكيت / عبوة", "Package", "عبوة", "pkg", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("can", "علبة معدنية", "Can", "علبة", "can", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("pack", "حزمة / عبوة", "Pack", "باكيت", "pack", UnitDimension.COUNT, 1.0),
        MeasurementUnitDef("dozen", "درزن", "Dozen", "درزن", "dz", UnitDimension.COUNT, 12.0),

        // LENGTH (base = millimeter)
        MeasurementUnitDef("m", "متر", "Meter", "م", "m", UnitDimension.LENGTH, 1_000.0),
        MeasurementUnitDef("cm", "سنتيمتر", "Centimeter", "سم", "cm", UnitDimension.LENGTH, 10.0),
        MeasurementUnitDef("mm", "ملليمتر", "Millimeter", "مم", "mm", UnitDimension.LENGTH, 1.0),

        // OTHER (only converts to identical code)
        MeasurementUnitDef("roll", "لفة / رول", "Roll", "رول", "roll", UnitDimension.OTHER, 1.0),
        MeasurementUnitDef("pair", "زوج", "Pair", "زوج", "pair", UnitDimension.OTHER, 1.0),
        MeasurementUnitDef("set", "طقم", "Set", "طقم", "set", UnitDimension.OTHER, 1.0),
        MeasurementUnitDef("bundle", "ربطة", "Bundle", "ربطة", "bdl", UnitDimension.OTHER, 1.0),
    )

    private val aliasMap: Map<String, String> = mapOf(
        // Weight
        "t" to "ton", "ton" to "ton", "tons" to "ton", "tonne" to "ton", "طن" to "ton", "اطنان" to "ton", "أطنان" to "ton",
        "kg" to "kg", "kgs" to "kg", "kilo" to "kg", "kilos" to "kg", "kilogram" to "kg", "kilograms" to "kg",
        "كجم" to "kg", "كغ" to "kg", "كيلو" to "kg", "كيلوجرام" to "kg", "كيلوغرام" to "kg", "كيلوات" to "kg",
        "g" to "g", "gm" to "g", "gms" to "g", "gram" to "g", "grams" to "g",
        "جم" to "g", "غ" to "g", "غرام" to "g", "جرام" to "g", "جرامات" to "g", "غرامات" to "g",
        "mg" to "mg", "milligram" to "mg", "milligrams" to "mg", "ملجم" to "mg", "ملغ" to "mg", "ملليجرام" to "mg", "مليغرام" to "mg",
        // Volume
        "l" to "l", "lt" to "l", "ltr" to "l", "liter" to "l", "liters" to "l", "litre" to "l", "litres" to "l",
        "لتر" to "l", "لترات" to "l", "ل" to "l", "ليتر" to "l",
        "ml" to "ml", "milliliter" to "ml", "milliliters" to "ml", "millilitre" to "ml",
        "مل" to "ml", "ملل" to "ml", "ملليلتر" to "ml", "ملي" to "ml", "مليلتر" to "ml",
        // Count
        "pc" to "piece", "pcs" to "piece", "piece" to "piece", "pieces" to "piece", "egg" to "piece", "eggs" to "piece",
        "قطعة" to "piece", "قطع" to "piece", "حبة" to "piece", "حبات" to "piece", "بيضة" to "piece", "بيضات" to "piece", "بيض" to "piece",
        "unit" to "unit", "units" to "unit", "وحدة" to "unit", "وحدات" to "unit",
        "box" to "box", "boxes" to "box", "علبة" to "box", "علب" to "box", "صندوق" to "box", "صناديق" to "box",
        "carton" to "carton", "cartons" to "carton", "ctn" to "carton", "كرتون" to "carton", "كراتين" to "carton", "كرتونة" to "carton",
        "bag" to "bag", "bags" to "bag", "sack" to "bag", "sacks" to "bag", "كيس" to "bag", "أكياس" to "bag", "اكياس" to "bag", "كيسين" to "bag", "شوال" to "bag",
        "bottle" to "bottle", "bottles" to "bottle", "btl" to "bottle", "عبوة" to "bottle", "عبوات" to "bottle", "زجاجة" to "bottle", "زجاجات" to "bottle", "قارورة" to "bottle", "قوارير" to "bottle", "جالون" to "bottle",
        "package" to "package", "packages" to "package", "pkg" to "package", "مغلف" to "package",
        "can" to "can", "cans" to "can", "tin" to "can", "قوطي" to "can",
        "pack" to "pack", "packs" to "pack", "packet" to "pack", "packets" to "pack", "باكيت" to "pack", "باكت" to "pack", "شدة" to "pack",
        "dozen" to "dozen", "dozens" to "dozen", "dz" to "dozen", "درزن" to "dozen", "دستة" to "dozen", "طبق" to "pack",
        // Length
        "m" to "m", "meter" to "m", "meters" to "m", "metre" to "m", "متر" to "m", "أمتار" to "m", "امتار" to "m", "م" to "m",
        "cm" to "cm", "centimeter" to "cm", "centimeters" to "cm", "سم" to "cm", "سنتيمتر" to "cm",
        "mm" to "mm", "millimeter" to "mm", "millimeters" to "mm", "مم" to "mm", "ملليمتر" to "mm",
        // Other
        "roll" to "roll", "rolls" to "roll", "رول" to "roll", "لفة" to "roll", "لفات" to "roll",
        "pair" to "pair", "pairs" to "pair", "زوج" to "pair", "أزواج" to "pair",
        "set" to "set", "sets" to "set", "طقم" to "set", "أطقم" to "set",
        "bundle" to "bundle", "bundles" to "bundle", "ربطة" to "bundle", "ربطات" to "bundle", "حزمة" to "bundle",
    )

    fun resolveUnit(raw: String?, customUnits: List<MeasurementUnitDef> = emptyList()): MeasurementUnitDef {
        val all = defaultUnits + customUnits
        if (raw.isNullOrBlank()) return all.first { it.code == "piece" }
        val trimmed = raw.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        val normalizedCode = aliasMap[lower] ?: aliasMap[trimmed] ?: lower
        return all.firstOrNull {
            it.code.equals(normalizedCode, ignoreCase = true) ||
                it.nameAr == trimmed ||
                it.nameEn.equals(trimmed, ignoreCase = true) ||
                it.symbolAr == trimmed ||
                it.symbolEn.equals(trimmed, ignoreCase = true)
        } ?: MeasurementUnitDef(
            code = normalizedCode.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "unit" },
            nameAr = trimmed,
            nameEn = trimmed,
            symbolAr = trimmed,
            symbolEn = trimmed,
            dimension = UnitDimension.OTHER,
            toBaseFactor = 1.0,
            custom = true,
        )
    }

    fun normalizeCode(raw: String?, customUnits: List<MeasurementUnitDef> = emptyList()): String =
        resolveUnit(raw, customUnits).code

    fun canConvert(
        fromCode: String,
        toCode: String,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): Boolean {
        val from = resolveUnit(fromCode, customUnits)
        val to = resolveUnit(toCode, customUnits)
        if (from.code.equals(to.code, ignoreCase = true)) return true
        if (from.dimension != to.dimension) return false
        return when (from.dimension) {
            UnitDimension.WEIGHT, UnitDimension.VOLUME, UnitDimension.LENGTH -> true
            UnitDimension.COUNT -> {
                // Only convert between piece/unit/dozen automatically; don't blindly equate bag == box
                val pureCount = setOf("piece", "unit", "dozen")
                (from.code in pureCount && to.code in pureCount)
            }
            UnitDimension.OTHER -> false
        }
    }

    fun convert(
        value: Double,
        fromCode: String,
        toCode: String,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): Double {
        if (!value.isFinite()) return 0.0
        val from = resolveUnit(fromCode, customUnits)
        val to = resolveUnit(toCode, customUnits)
        if (from.code.equals(to.code, ignoreCase = true)) return roundSafe(value, 6)
        if (!canConvert(from.code, to.code, customUnits)) {
            throw IncompatibleUnitException(from.code, to.code)
        }
        val baseValue = BigDecimal.valueOf(value).multiply(BigDecimal.valueOf(from.toBaseFactor))
        val converted = baseValue.divide(BigDecimal.valueOf(to.toBaseFactor), 8, RoundingMode.HALF_UP)
        return roundSafe(converted.toDouble(), 6)
    }

    fun compatibleUnitsFor(
        unitCode: String,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): List<MeasurementUnitDef> {
        val target = resolveUnit(unitCode, customUnits)
        val all = defaultUnits + customUnits
        return all.filter { canConvert(it.code, target.code, customUnits) }
    }

    fun add(
        a: Double,
        unitA: String,
        b: Double,
        unitB: String,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): Double {
        val safeA = if (a.isFinite()) a else 0.0
        val safeB = if (b.isFinite()) b else 0.0
        val bInA = convert(safeB, unitB, unitA, customUnits)
        return roundSafe(safeA + bInA, 6)
    }

    fun subtract(
        available: Double,
        availableUnit: String,
        consumed: Double,
        consumedUnit: String,
        customUnits: List<MeasurementUnitDef> = emptyList(),
    ): Double {
        val safeAvail = if (available.isFinite()) available else 0.0
        val safeConsumed = if (consumed.isFinite()) consumed else 0.0
        val consumedInAvail = convert(safeConsumed, consumedUnit, availableUnit, customUnits)
        val result = safeAvail - consumedInAvail
        return roundSafe(if (result < 0.0) 0.0 else result, 6)
    }

    fun roundSafe(value: Double, decimals: Int = 3): Double {
        if (!value.isFinite() || abs(value) < 1e-12) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(decimals, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun formatQuantity(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return "0"
        val rounded = roundSafe(value, decimals)
        val bd = BigDecimal.valueOf(rounded).stripTrailingZeros()
        return if (bd.scale() <= 0) {
            bd.toBigInteger().toString()
        } else {
            bd.toPlainString()
        }
    }

    fun formatWithUnit(
        value: Double,
        unitCode: String,
        isArabic: Boolean,
        customUnits: List<MeasurementUnitDef> = emptyList(),
        decimals: Int = 2,
    ): String {
        val unit = resolveUnit(unitCode, customUnits)
        return "${formatQuantity(value, decimals)} ${unit.symbol(isArabic)}"
    }
}
