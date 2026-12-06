package com.example.domain.model

data class CategoryDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val iconKey: String,
    val custom: Boolean = false,
) {
    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }
}

data class LocationDef(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val iconKey: String,
    val custom: Boolean = false,
) {
    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }
}

data class CurrencyDef(
    val code: String,
    val symbolAr: String,
    val symbolEn: String,
    val nameAr: String,
    val nameEn: String,
) {
    fun symbol(isArabic: Boolean): String = if (isArabic) symbolAr else symbolEn
}

enum class HouseholdRole(val nameAr: String, val nameEn: String) {
    OWNER("مالك", "Owner"),
    ADMIN("مدير", "Administrator"),
    MEMBER("عضو", "Member"),
    GUEST("ضيف", "Guest");

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
    fun canEdit(): Boolean = this == OWNER || this == ADMIN || this == MEMBER
    fun canManageMembers(): Boolean = this == OWNER || this == ADMIN

    companion object {
        fun fromRaw(raw: String?): HouseholdRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEMBER
    }
}

enum class ConsumptionMode(val nameAr: String, val nameEn: String) {
    AUTO_HISTORY("تلقائي من السجل", "History Average"),
    ESTIMATED("تقديري يومي", "User Estimate"),
    MANUAL("يدوي فقط", "Manual Only");

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn

    companion object {
        fun fromRaw(raw: String?): ConsumptionMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO_HISTORY
    }
}

enum class PackageState(val nameAr: String, val nameEn: String) {
    UNOPENED("مغلق", "Unopened"),
    OPENED("مفتوح", "Opened"),
    EMPTY("فارغ", "Empty");

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn

    companion object {
        fun fromRaw(raw: String?): PackageState =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNOPENED
    }
}

enum class BatchStatus(val nameAr: String, val nameEn: String) {
    ACTIVE("نشط", "Active"),
    EMPTY("فارغ", "Empty"),
    EXPIRED("منتهي الصلاحية", "Expired"),
    WASTED("مهدر", "Wasted");

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn

    companion object {
        fun fromRaw(raw: String?): BatchStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class TransactionType(val nameAr: String, val nameEn: String) {
    ADD("إضافة", "Added"),
    PURCHASE("شراء", "Purchased"),
    CONSUME("استهلاك", "Consumed"),
    MOVE("نقل", "Moved"),
    ADJUST("تعديل", "Adjusted"),
    WASTE("هدر", "Wasted");

    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ADJUST
    }
}

enum class ShoppingStatus {
    PENDING,
    PURCHASED;

    companion object {
        fun fromRaw(raw: String?): ShoppingStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

object CatalogDefaults {
    val defaultCategories: List<CategoryDef> = listOf(
        CategoryDef("FOOD", "الأطعمة", "Food", "restaurant"),
        CategoryDef("GRAINS", "الحبوب", "Grains", "grain"),
        CategoryDef("RICE_AND_FLOUR", "الأرز والدقيق", "Rice & Flour", "bakery"),
        CategoryDef("SUGAR_AND_SWEETS", "السكر والحلويات", "Sugar & Sweets", "cake"),
        CategoryDef("OILS", "الزيوت", "Oils", "oil"),
        CategoryDef("DAIRY", "الألبان", "Dairy", "dairy"),
        CategoryDef("MEAT", "اللحوم", "Meat", "meat"),
        CategoryDef("VEGETABLES", "الخضروات", "Vegetables", "eco"),
        CategoryDef("FRUITS", "الفواكه", "Fruits", "apple"),
        CategoryDef("DRINKS", "المشروبات", "Drinks", "water"),
        CategoryDef("CLEANING", "مواد التنظيف", "Cleaning", "cleaning"),
        CategoryDef("LAUNDRY", "مستلزمات الغسيل", "Laundry", "laundry"),
        CategoryDef("BATHROOM", "مستلزمات الحمام", "Bathroom", "bathroom"),
        CategoryDef("PERSONAL_CARE", "العناية الشخصية", "Personal Care", "spa"),
        CategoryDef("MEDICAL", "المستلزمات الطبية", "Medical", "medical"),
        CategoryDef("ELECTRICAL", "المستلزمات الكهربائية", "Electrical", "bolt"),
        CategoryDef("TOOLS", "الأدوات المنزلية", "Tools", "build"),
        CategoryDef("CLOTHING", "الملابس", "Clothing", "checkroom"),
        CategoryDef("STATIONERY", "القرطاسية", "Stationery", "edit"),
        CategoryDef("OTHER", "أشياء أخرى", "Other", "inventory"),
    )

    val defaultLocations: List<LocationDef> = listOf(
        LocationDef("KITCHEN", "المطبخ", "Kitchen", "kitchen"),
        LocationDef("MAIN_STORAGE", "المخزن الرئيسي", "Main Storage", "warehouse"),
        LocationDef("REFRIGERATOR", "الثلاجة", "Refrigerator", "fridge"),
        LocationDef("FREEZER", "الفريزر", "Freezer", "freezer"),
        LocationDef("BATHROOM", "الحمام", "Bathroom", "bathroom"),
        LocationDef("LAUNDRY_ROOM", "غرفة الغسيل", "Laundry Room", "laundry"),
        LocationDef("BEDROOM", "غرفة النوم", "Bedroom", "bed"),
        LocationDef("GARAGE", "المرآب / الكراج", "Garage", "garage"),
    )

    val currencies: List<CurrencyDef> = listOf(
        CurrencyDef("SAR", "ر.س", "SAR", "ريال سعودي", "Saudi Riyal"),
        CurrencyDef("YER", "ر.ي", "YER", "ريال يمني", "Yemeni Rial"),
        CurrencyDef("USD", "$", "USD", "دولار أمريكي", "US Dollar"),
        CurrencyDef("AED", "د.إ", "AED", "درهم إماراتي", "UAE Dirham"),
        CurrencyDef("EGP", "ج.م", "EGP", "جنيه مصري", "Egyptian Pound"),
        CurrencyDef("KWD", "د.ك", "KWD", "دينار كويتي", "Kuwaiti Dinar"),
        CurrencyDef("QAR", "ر.ق", "QAR", "ريال قطري", "Qatari Riyal"),
        CurrencyDef("OMR", "ر.ع", "OMR", "ريال عماني", "Omani Rial"),
        CurrencyDef("JOD", "د.أ", "JOD", "دينار أردني", "Jordanian Dinar"),
        CurrencyDef("EUR", "€", "EUR", "يورو", "Euro"),
    )

    fun findCurrency(code: String): CurrencyDef =
        currencies.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: currencies.first()

    fun normalizeCategoryId(raw: String?, allCategories: List<CategoryDef> = defaultCategories): String {
        if (raw.isNullOrBlank()) return "OTHER"
        val cleaned = raw.trim().uppercase().replace(" ", "_").replace("&", "AND")
        allCategories.firstOrNull {
            it.id.equals(cleaned, ignoreCase = true) ||
                it.nameEn.equals(raw.trim(), ignoreCase = true) ||
                it.nameAr == raw.trim()
        }?.let { return it.id }

        val lower = raw.lowercase()
        return when {
            "rice" in lower || "flour" in lower || "أرز" in lower || "رز" in lower || "دقيق" in lower -> "RICE_AND_FLOUR"
            "grain" in lower || "حبوب" in lower || "عدس" in lower || "فول" in lower -> "GRAINS"
            "sugar" in lower || "sweet" in lower || "سكر" in lower || "حلويات" in lower -> "SUGAR_AND_SWEETS"
            "oil" in lower || "زيت" in lower || "زيوت" in lower || "سمن" in lower -> "OILS"
            "dairy" in lower || "milk" in lower || "egg" in lower || "ألبان" in lower || "حليب" in lower || "جبن" in lower || "بيض" in lower -> "DAIRY"
            "meat" in lower || "chicken" in lower || "fish" in lower || "لحم" in lower || "دجاج" in lower || "سمك" in lower -> "MEAT"
            "veg" in lower || "خضار" in lower || "خضروات" in lower -> "VEGETABLES"
            "fruit" in lower || "فواكه" in lower || "فاكهة" in lower -> "FRUITS"
            "drink" in lower || "water" in lower || "juice" in lower || "tea" in lower || "coffee" in lower || "مشروب" in lower || "ماء" in lower || "شاي" in lower || "قهوة" in lower -> "DRINKS"
            "laundry" in lower || "detergent" in lower || "غسيل" in lower -> "LAUNDRY"
            "clean" in lower || "soap" in lower || "تنظيف" in lower || "صابون" in lower -> "CLEANING"
            "bath" in lower || "حمام" in lower -> "BATHROOM"
            "personal" in lower || "care" in lower || "عناية" in lower || "شامبو" in lower -> "PERSONAL_CARE"
            "med" in lower || "دواء" in lower || "طب" in lower -> "MEDICAL"
            "elec" in lower || "battery" in lower || "كهرب" in lower -> "ELECTRICAL"
            "tool" in lower || "أدوات" in lower -> "TOOLS"
            "cloth" in lower || "ملابس" in lower -> "CLOTHING"
            "station" in lower || "قرطاسية" in lower -> "STATIONERY"
            "food" in lower || "طعام" in lower || "أطعمة" in lower -> "FOOD"
            else -> "OTHER"
        }
    }

    fun normalizeLocationId(raw: String?, allLocations: List<LocationDef> = defaultLocations): String {
        if (raw.isNullOrBlank()) return "KITCHEN"
        val cleaned = raw.trim().uppercase().replace(" ", "_")
        allLocations.firstOrNull {
            it.id.equals(cleaned, ignoreCase = true) ||
                it.nameEn.equals(raw.trim(), ignoreCase = true) ||
                it.nameAr == raw.trim()
        }?.let { return it.id }

        val lower = raw.lowercase()
        return when {
            "fridge" in lower || "refrigerator" in lower || "ثلاجة" in lower || "براد" in lower -> "REFRIGERATOR"
            "freez" in lower || "فريزر" in lower || "مجمد" in lower -> "FREEZER"
            "stor" in lower || "pantry" in lower || "مخزن" in lower || "مستودع" in lower -> "MAIN_STORAGE"
            "bath" in lower || "حمام" in lower -> "BATHROOM"
            "laundry" in lower || "غسيل" in lower -> "LAUNDRY_ROOM"
            "bed" in lower || "نوم" in lower -> "BEDROOM"
            "garage" in lower || "كراج" in lower || "مرآب" in lower -> "GARAGE"
            else -> "KITCHEN"
        }
    }
}
