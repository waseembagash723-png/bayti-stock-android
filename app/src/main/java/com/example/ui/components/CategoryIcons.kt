package com.example.ui.components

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
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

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
    else -> Icons.Rounded.Inventory2
}

fun categoryTint(categoryId: String): Color = when (categoryId) {
    "RICE_AND_FLOUR", "GRAINS" -> Color(0xFFB8862B)
    "SUGAR_AND_SWEETS" -> Color(0xFFC45B7A)
    "OILS" -> Color(0xFFD49A1A)
    "DAIRY" -> Color(0xFF2B7BB9)
    "MEAT" -> Color(0xFFB5413A)
    "VEGETABLES" -> Color(0xFF1E8E4E)
    "FRUITS" -> Color(0xFFD96B27)
    "DRINKS" -> Color(0xFF0E86B8)
    "CLEANING", "LAUNDRY" -> Color(0xFF1A8F7D)
    "BATHROOM", "PERSONAL_CARE" -> Color(0xFF6B65C2)
    "MEDICAL" -> Color(0xFFC93B3B)
    "ELECTRICAL" -> Color(0xFFD4A11E)
    "TOOLS" -> Color(0xFF566873)
    "CLOTHING" -> Color(0xFF7B5EA7)
    "STATIONERY" -> Color(0xFF3A7D6B)
    else -> Color(0xFF0A5C3B)
}
