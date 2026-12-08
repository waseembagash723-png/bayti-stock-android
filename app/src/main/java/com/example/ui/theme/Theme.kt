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
    val isDark: Boolean,
    val headerStart: Color,
    val headerEnd: Color,
    val heroCardStart: Color,
    val heroCardEnd: Color,
    val ctaStart: Color,
    val ctaEnd: Color,
    val vibrantAccent: Color,
    val metricTileBg: Color,
    val welcomeBottomBg: Color,
    val gold: Color,
    val goldBright: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val chartRemaining: Color,
    val statusOk: Color,
    val statusOkBg: Color,
    val statusOkBgEnd: Color,
    val statusWarn: Color,
    val statusWarnBg: Color,
    val statusWarnBgEnd: Color,
    val statusDanger: Color,
    val statusDangerBg: Color,
    val statusDangerBgEnd: Color,
    val statusInfo: Color,
    val statusInfoBg: Color,
    val cardBorder: Color,
)

private val LightExtendedColors = BaytiExtendedColors(
    isDark = false,
    headerStart = EmeraldHeaderMid,
    headerEnd = EmeraldDeep,
    heroCardStart = EmeraldHeroStart,
    heroCardEnd = EmeraldHeroEnd,
    ctaStart = EmeraldCtaTop,
    ctaEnd = EmeraldCtaBottom,
    vibrantAccent = EmeraldVibrant,
    metricTileBg = MetricTileLight,
    welcomeBottomBg = WelcomeCreamBottom,
    gold = GoldAccent,
    goldBright = GoldBright,
    goldContainer = GoldContainer,
    onGoldContainer = GoldDarkText,
    chartRemaining = ChartOlive,
    statusOk = StatusOk,
    statusOkBg = StatusOkBg,
    statusOkBgEnd = StatusOkBgEnd,
    statusWarn = StatusWarn,
    statusWarnBg = StatusWarnBg,
    statusWarnBgEnd = StatusWarnBgEnd,
    statusDanger = StatusDanger,
    statusDangerBg = StatusDangerBg,
    statusDangerBgEnd = StatusDangerBgEnd,
    statusInfo = StatusInfo,
    statusInfoBg = StatusInfoBg,
    cardBorder = OutlineSoftLight,
)

private val DarkExtendedColors = BaytiExtendedColors(
    isDark = true,
    headerStart = EmeraldDarkHeader,
    headerEnd = Color(0xFF021E12),
    heroCardStart = Color(0xFF0E5E37),
    heroCardEnd = Color(0xFF06351E),
    ctaStart = Color(0xFF199D57),
    ctaEnd = Color(0xFF0C6838),
    vibrantAccent = EmeraldPrimaryDark,
    metricTileBg = MetricTileDark,
    welcomeBottomBg = CanvasDark,
    gold = GoldBright,
    goldBright = GoldBright,
    goldContainer = Color(0xFF3A2E14),
    onGoldContainer = GoldBright,
    chartRemaining = Color(0xFFD8C24E),
    statusOk = EmeraldPrimaryDark,
    statusOkBg = StatusOkBgDark,
    statusOkBgEnd = Color(0xFF0D2A1D),
    statusWarn = Color(0xFFF6C258),
    statusWarnBg = StatusWarnBgDark,
    statusWarnBgEnd = Color(0xFF2E200B),
    statusDanger = Color(0xFFF27D7D),
    statusDangerBg = StatusDangerBgDark,
    statusDangerBgEnd = Color(0xFF2F1212),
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
    outlineVariant = OutlineSubtleLight,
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
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun BaytiStockTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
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
