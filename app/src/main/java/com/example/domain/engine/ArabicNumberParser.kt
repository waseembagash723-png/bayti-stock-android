package com.example.domain.engine

/**
 * Pure utility for parsing Arabic-Indic numerals, Eastern Arabic numerals,
 * English decimals, and common Arabic/English spoken numeric/fraction expressions.
 */
object ArabicNumberParser {

    private val arabicDigitMap = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٫' to '.', '٬' to ',', '،' to ',',
    )

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(arabicDigitMap[ch] ?: ch)
        }
        return sb.toString()
    }

    /**
     * Parses a numeric input string supporting Arabic digits, English digits,
     * decimals, fractions like "1/2", "3/4", and Arabic/English spoken expressions
     * like "نصف", "نص", "ربع", "ثلاثة أرباع", "واحد ونصف", "اثنين ونص", "كيلو ونصف",
     * "خمسين", "خمسة وعشرين", "مئتين", "half", "quarter", "three quarters", "one and a half".
     */
    fun parseNumberOrNull(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val normalized = normalizeDigits(raw.trim())
            .replace(",", "")
            .lowercase()

        // 1. Direct numeric decimal
        normalized.toDoubleOrNull()?.let { if (it.isFinite()) return it }

        // 2. Simple fraction e.g. "1/2", "3/4", "1 1/2"
        val mixedMatch = Regex("^(\\d+)\\s+(\\d+)\\s*/\\s*(\\d+)$").find(normalized)
        if (mixedMatch != null) {
            val whole = mixedMatch.groupValues[1].toDoubleOrNull() ?: return null
            val num = mixedMatch.groupValues[2].toDoubleOrNull() ?: return null
            val den = mixedMatch.groupValues[3].toDoubleOrNull() ?: return null
            if (den != 0.0) return MeasurementEngine.roundSafe(whole + (num / den), 4)
        }
        val fracMatch = Regex("^(\\d+)\\s*/\\s*(\\d+)$").find(normalized)
        if (fracMatch != null) {
            val num = fracMatch.groupValues[1].toDoubleOrNull() ?: return null
            val den = fracMatch.groupValues[2].toDoubleOrNull() ?: return null
            if (den != 0.0) return MeasurementEngine.roundSafe(num / den, 4)
        }

        // 3. Pure fraction words
        val cleanAr = normalized
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace(Regex("\\s+"), " ")
            .trim()

        val exactFractionMap = mapOf(
            "نصف" to 0.5, "نص" to 0.5, "half" to 0.5, "a half" to 0.5,
            "ربع" to 0.25, "quarter" to 0.25, "a quarter" to 0.25,
            "ثلاثه ارباع" to 0.75, "ثلاث ارباع" to 0.75, "تلت ارباع" to 0.75, "three quarters" to 0.75,
            "ثلث" to 0.333, "تلت" to 0.333, "one third" to 0.333,
            "ثلثين" to 0.667, "two thirds" to 0.667,
            "واحد ونصف" to 1.5, "واحد ونص" to 1.5, "كيلو ونصف" to 1.5, "كيلو ونص" to 1.5,
            "لتر ونصف" to 1.5, "لتر ونص" to 1.5, "one and a half" to 1.5,
            "واحد وربع" to 1.25, "كيلو وربع" to 1.25, "لتر وربع" to 1.25, "one and a quarter" to 1.25,
            "اثنين ونصف" to 2.5, "اثنين ونص" to 2.5, "اتنين ونص" to 2.5, "two and a half" to 2.5,
            "اثنان ونصف" to 2.5, "كيلوين ونصف" to 2.5, "كيلوين ونص" to 2.5,
            "كيلوين" to 2.0, "لترين" to 2.0, "كيسين" to 2.0, "علبتين" to 2.0, "كرتونين" to 2.0, "عبوتين" to 2.0, "حبتين" to 2.0,
        )
        exactFractionMap[cleanAr]?.let { return it }

        // 4. Number + "ونصف"/"ونص"/"وربع"
        val numPlusHalf = Regex("^(\\d+(?:\\.\\d+)?)\\s*(?:ونصف|ونص|and a half)$").find(cleanAr)
        if (numPlusHalf != null) {
            return (numPlusHalf.groupValues[1].toDoubleOrNull() ?: 0.0) + 0.5
        }
        val numPlusQuarter = Regex("^(\\d+(?:\\.\\d+)?)\\s*(?:وربع|and a quarter)$").find(cleanAr)
        if (numPlusQuarter != null) {
            return (numPlusQuarter.groupValues[1].toDoubleOrNull() ?: 0.0) + 0.25
        }

        // 5. Arabic spoken cardinal accumulator (e.g. "خمسه وعشرين" -> 25, "مئتين" -> 200)
        val wordValues = mapOf(
            "صفر" to 0.0, "zero" to 0.0,
            "واحد" to 1.0, "واحده" to 1.0, "one" to 1.0,
            "اثنين" to 2.0, "اثنان" to 2.0, "اتنين" to 2.0, "ثنتين" to 2.0, "two" to 2.0,
            "ثلاث" to 3.0, "ثلاثه" to 3.0, "تلاته" to 3.0, "three" to 3.0,
            "اربع" to 4.0, "اربعه" to 4.0, "four" to 4.0,
            "خمس" to 5.0, "خمسه" to 5.0, "five" to 5.0,
            "ست" to 6.0, "سته" to 6.0, "six" to 6.0,
            "سبع" to 7.0, "سبعه" to 7.0, "seven" to 7.0,
            "ثمان" to 8.0, "ثمانيه" to 8.0, "تمانيه" to 8.0, "eight" to 8.0,
            "تسع" to 9.0, "تسعه" to 9.0, "nine" to 9.0,
            "عشر" to 10.0, "عشره" to 10.0, "ten" to 10.0,
            "احد عشر" to 11.0, "اثنا عشر" to 12.0, "درزن" to 12.0, "twelve" to 12.0,
            "خمسه عشر" to 15.0, "خمستعش" to 15.0, "fifteen" to 15.0,
            "عشرين" to 20.0, "عشرون" to 20.0, "twenty" to 20.0,
            "ثلاثين" to 30.0, "ثلاثون" to 30.0, "تلاتين" to 30.0, "thirty" to 30.0,
            "اربعين" to 40.0, "اربعون" to 40.0, "forty" to 40.0,
            "خمسين" to 50.0, "خمسون" to 50.0, "fifty" to 50.0,
            "ستين" to 60.0, "ستون" to 60.0, "sixty" to 60.0,
            "سبعين" to 70.0, "سبعون" to 70.0, "seventy" to 70.0,
            "ثمانين" to 80.0, "ثمانون" to 80.0, "eighty" to 80.0,
            "تسعين" to 90.0, "تسعون" to 90.0, "ninety" to 90.0,
            "مئه" to 100.0, "مائه" to 100.0, "ميه" to 100.0, "hundred" to 100.0,
            "مئتين" to 200.0, "مائتين" to 200.0, "ميتين" to 200.0,
            "ثلاثمئه" to 300.0, "اربعمئه" to 400.0, "خمسمئه" to 500.0, "نص كيلو" to 0.5,
            "الف" to 1000.0, "thousand" to 1000.0,
        )
        wordValues[cleanAr]?.let { return it }

        val tokens = cleanAr.split(" ").filter { it.isNotBlank() }
        var total = 0.0
        var matchedAny = false
        for (rawTok in tokens) {
            val tok = if (rawTok.startsWith("و") && rawTok.length > 2) rawTok.substring(1) else rawTok
            when {
                tok == "نصف" || tok == "نص" -> {
                    total += 0.5
                    matchedAny = true
                }
                tok == "ربع" -> {
                    total += 0.25
                    matchedAny = true
                }
                wordValues.containsKey(tok) -> {
                    total += wordValues.getValue(tok)
                    matchedAny = true
                }
                tok.toDoubleOrNull() != null -> {
                    total += tok.toDouble()
                    matchedAny = true
                }
            }
        }
        return if (matchedAny && total.isFinite()) MeasurementEngine.roundSafe(total, 4) else null
    }
}
