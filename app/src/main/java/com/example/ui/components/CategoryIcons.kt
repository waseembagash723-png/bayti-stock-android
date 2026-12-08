package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Bathtub
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
    "restaurant" -> Icons.Rounded.Restaurant
    "grain" -> Icons.Rounded.Grain
    "bakery" -> Icons.Rounded.BakeryDining
    "cake" -> Icons.Rounded.Cake
    "oil" -> Icons.Rounded.WaterDrop
    "dairy" -> Icons.Rounded.Egg
    "meat" -> Icons.Rounded.SetMeal
    "eco" -> Icons.Rounded.Eco
    "apple" -> Icons.Rounded.LocalGroceryStore
    "water" -> Icons.Rounded.LocalDrink
    "cleaning" -> Icons.Rounded.CleaningServices
    "laundry" -> Icons.Rounded.LocalLaundryService
    "bathroom" -> Icons.Rounded.Bathtub
    "spa" -> Icons.Rounded.Spa
    "medical" -> Icons.Rounded.MedicalServices
    "bolt" -> Icons.Rounded.Bolt
    "build" -> Icons.Rounded.Build
    "checkroom" -> Icons.Rounded.Checkroom
    "edit" -> Icons.Rounded.EditNote
    "kitchen" -> Icons.Rounded.Kitchen
    "warehouse" -> Icons.Rounded.Warehouse
    "fridge" -> Icons.Rounded.Kitchen
    "freezer" -> Icons.Rounded.AcUnit
    "bed" -> Icons.Rounded.Bed
    "garage" -> Icons.Rounded.Garage
    "more" -> Icons.Rounded.MoreHoriz
    else -> Icons.Rounded.Inventory2
}

fun categoryTint(categoryId: String): Color = when (categoryId) {
    "RICE_AND_FLOUR", "GRAINS" -> Color(0xFFB8862B)
    "SUGAR_AND_SWEETS" -> Color(0xFFC45B7A)
    "OILS" -> Color(0xFFD49A1A)
    "DAIRY" -> Color(0xFF2B7BB9)
    "MEAT" -> Color(0xFFB5413A)
    "VEGETABLES" -> Color(0xFF149351)
    "FRUITS" -> Color(0xFFD96B27)
    "DRINKS" -> Color(0xFF0E86B8)
    "CLEANING", "LAUNDRY" -> Color(0xFF1A8F7D)
    "BATHROOM", "PERSONAL_CARE" -> Color(0xFF6B65C2)
    "MEDICAL" -> Color(0xFFC02A1D)
    "ELECTRICAL" -> Color(0xFFD4A11E)
    "TOOLS" -> Color(0xFF566873)
    "CLOTHING" -> Color(0xFF7B5EA7)
    "STATIONERY" -> Color(0xFF3A7D6B)
    else -> Color(0xFF085E36)
}

@DrawableRes
fun categoryDrawableRes(categoryId: String): Int? = when (categoryId) {
    "FOOD", "VEGETABLES", "FRUITS", "MEAT" -> R.drawable.img_cat_food
    "RICE_AND_FLOUR", "GRAINS", "SUGAR_AND_SWEETS" -> R.drawable.img_pantry_rice
    "OILS" -> R.drawable.img_cat_oil
    "DRINKS", "DAIRY" -> R.drawable.img_cat_drinks
    "CLEANING", "LAUNDRY" -> R.drawable.img_cat_cleaning
    "BATHROOM", "PERSONAL_CARE" -> R.drawable.img_cat_supplies
    "TOOLS", "ELECTRICAL" -> R.drawable.img_cat_household
    else -> null
}

@DrawableRes
fun productDrawableRes(
    nameAr: String,
    nameEn: String,
    categoryId: String,
): Int? {
    val combined = "$nameAr $nameEn".lowercase()
    return when {
        listOf("زيت", "oil", "سمن", "ghee", "زبدة").any { it in combined } -> R.drawable.img_cat_oil
        listOf("أرز", "ارز", "رز", "rice", "دقيق", "طحين", "flour", "قمح", "wheat", "سكر", "sugar", "عدس", "شوفان", "حبوب").any { it in combined } -> R.drawable.img_pantry_rice
        listOf("ماء", "مياه", "water", "عصير", "juice", "مشروب", "حليب", "milk", "لبن", "شاي", "قهوة").any { it in combined } -> R.drawable.img_cat_drinks
        listOf("منظف", "تنظيف", "clean", "صابون", "soap", "كلور", "غسيل", "مسحوق", "detergent", "شامبو", "بخاخ").any { it in combined } -> R.drawable.img_cat_cleaning
        listOf("منديل", "مناديل", "ورق", "tissue", "paper", "تواليت", "toilet", "حمام", "رول").any { it in combined } -> R.drawable.img_cat_supplies
        listOf("قدر", "طنجرة", "pot", "مقلاة", "pan", "صحن", "أداة", "أدوات", "tool", "مطبخ").any { it in combined } -> R.drawable.img_cat_household
        listOf("خضار", "فاكهة", "فواكه", "طماطم", "بطاطس", "بصل", "جزر", "موز", "تفاح", "برتقال", "tomato", "fruit", "veg").any { it in combined } -> R.drawable.img_cat_food
        else -> categoryDrawableRes(categoryId)
    }
}

@Composable
fun CategoryArtwork(
    categoryId: String,
    iconKey: String,
    contentDescription: String?,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    val resId = categoryDrawableRes(categoryId)
    if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    } else if (categoryId == "OTHER" || iconKey == "more") {
        Box(
            modifier = modifier
                .size(size * 0.88f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    } else {
        val tint = categoryTint(categoryId)
        Box(
            modifier = modifier
                .size(size * 0.88f)
                .clip(RoundedCornerShape(14.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = categoryIcon(iconKey),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
fun ProductArtwork(
    nameAr: String,
    nameEn: String,
    categoryId: String,
    iconKey: String,
    contentDescription: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val resId = productDrawableRes(nameAr, nameEn, categoryId)
    if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    } else {
        CategoryArtwork(
            categoryId = categoryId,
            iconKey = iconKey,
            contentDescription = contentDescription,
            size = size,
            modifier = modifier,
        )
    }
}
