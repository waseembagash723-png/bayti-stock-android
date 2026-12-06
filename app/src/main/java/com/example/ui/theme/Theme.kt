package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class BaytiExtendedColors(
    val headerStart: Color,
    val headerEnd: Color,
    val vibrantAccent: Color,
    val gold: Color,
    val goldBright: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val statusOk: Color,
    val statusOkBg: Color,
    val statusWarn: Color,
    val statusWarnBg: Color,
    val statusDanger: Color,
    val statusDangerBg: Color,
    val statusInfo: Color,
    val statusInfoBg: Color,
    val cardBorder: Color,
)

private val LightExtendedColors = BaytiExtendedColors(
    headerStart = EmeraldPrimary,
    headerEnd = EmeraldDeep,
    vibrantAccent = EmeraldVibrant,
    gold = GoldAccent,
    goldBright = GoldBright,
    goldContainer = GoldContainer,
    onGoldContainer = GoldDarkText,
    statusOk = StatusOk,
    statusOkBg = StatusOkBg,
    statusWarn = StatusWarn,
    statusWarnBg = StatusWarnBg,
    statusDanger = StatusDanger,
    statusDangerBg = StatusDangerBg,
    statusInfo = StatusInfo,
    statusInfoBg = StatusInfoBg,
    cardBorder = OutlineSoftLight,
)

private val DarkExtendedColors = BaytiExtendedColors(
    headerStart = EmeraldDarkHeader,
    headerEnd = Color(0xFF032115),
    vibrantAccent = EmeraldPrimaryDark,
    gold = GoldBright,
    goldBright = GoldBright,
    goldContainer = Color(0xFF3A2E14),
    onGoldContainer = GoldBright,
    statusOk = EmeraldPrimaryDark,
    statusOkBg = StatusOkBgDark,
    statusWarn = Color(0xFFF6B458),
    statusWarnBg = StatusWarnBgDark,
    statusDanger = Color(0xFFF27D7D),
    statusDangerBg = StatusDangerBgDark,
    statusInfo = Color(0xFF6BC2F5),
    statusInfoBg = StatusInfoBgDark,
    cardBorder = OutlineSoftDark,
)

val LocalBaytiColors = staticCompositionLocalOf { LightExtendedColors }

private val BaytiLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldMintContainer,
    onPrimaryContainer = EmeraldDeep,
    secondary = EmeraldVibrant,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSoftSurface,
    onSecondaryContainer = EmeraldDeep,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = GoldDarkText,
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = CardWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineSoftLight,
    outlineVariant = Color(0xFFE3EAE6),
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerBg,
    onErrorContainer = Color(0xFF6B1414),
)

private val BaytiDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFFBDF5DA),
    secondary = EmeraldBright,
    onSecondary = EmeraldOnPrimaryDark,
    secondaryContainer = SurfaceElevatedDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = GoldBright,
    onTertiary = Color(0xFF2B1E02),
    tertiaryContainer = Color(0xFF3A2E14),
    onTertiaryContainer = GoldBright,
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = CardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineSoftDark,
    outlineVariant = Color(0xFF20362B),
    error = Color(0xFFF27D7D),
    onError = Color(0xFF420808),
    errorContainer = StatusDangerBgDark,
    onErrorContainer = Color(0xFFFFDAD6),
)

val BaytiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun BaytiStockTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    isArabic: Boolean = true,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) BaytiDarkColorScheme else BaytiLightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalBaytiColors provides extended,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BaytiTypography,
            shapes = BaytiShapes,
            content = content,
        )
    }
}
