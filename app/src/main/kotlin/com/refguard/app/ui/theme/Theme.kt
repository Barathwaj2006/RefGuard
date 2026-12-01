package com.refguard.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class RefGuardSemanticColors(
    val isDark: Boolean,
    val brand: Color,
    val brandGradientStart: Color,
    val brandGradientEnd: Color,
    val brandSurface: Color,
    val safe: Color,
    val safeGradientEnd: Color,
    val safeContainer: Color,
    val warning: Color,
    val warningGradientEnd: Color,
    val warningContainer: Color,
    val high: Color,
    val highGradientEnd: Color,
    val highContainer: Color,
    val critical: Color,
    val criticalGradientEnd: Color,
    val criticalContainer: Color,
    val subtleBorder: Color,
    val cardElevated: Color
)

private val LightSemanticColors = RefGuardSemanticColors(
    isDark = false,
    brand = ColorBrand,
    brandGradientStart = ColorBrandDeep,
    brandGradientEnd = ColorBrand,
    brandSurface = ColorBrandSurface,
    safe = ColorSafe,
    safeGradientEnd = ColorSafeDeep,
    safeContainer = ColorSafeContainer,
    warning = ColorWarning,
    warningGradientEnd = ColorWarningDeep,
    warningContainer = ColorWarningContainer,
    high = ColorHigh,
    highGradientEnd = ColorHighDeep,
    highContainer = ColorHighContainer,
    critical = ColorCritical,
    criticalGradientEnd = ColorCriticalDeep,
    criticalContainer = ColorCriticalContainer,
    subtleBorder = Color(0xFFE2E8F0),
    cardElevated = Color.White
)

private val DarkSemanticColors = RefGuardSemanticColors(
    isDark = true,
    brand = ColorBrandDarkPrimary,
    brandGradientStart = Color(0xFF0A1931),
    brandGradientEnd = Color(0xFF18448E),
    brandSurface = ColorBrandSurfaceDark,
    safe = ColorSafeDark,
    safeGradientEnd = Color(0xFF0F6B41),
    safeContainer = ColorSafeContainerDark,
    warning = ColorWarningDark,
    warningGradientEnd = Color(0xFF92400E),
    warningContainer = ColorWarningContainerDark,
    high = ColorHighDark,
    highGradientEnd = Color(0xFF9A3412),
    highContainer = ColorHighContainerDark,
    critical = ColorCriticalDark,
    criticalGradientEnd = Color(0xFF7F1D1D),
    criticalContainer = ColorCriticalContainerDark,
    subtleBorder = Color(0xFF283548),
    cardElevated = Color(0xFF161F2E)
)

val LocalRefGuardColors = staticCompositionLocalOf { LightSemanticColors }

object RefGuardThemeExtras {
    val colors: RefGuardSemanticColors
        @Composable get() = LocalRefGuardColors.current
}

private val LightColorScheme = lightColorScheme(
    primary = ColorBrand,
    onPrimary = Color.White,
    primaryContainer = ColorBrandSurface,
    onPrimaryContainer = Color(0xFF0A2458),
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    background = Color(0xFFF5F7FB),
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF2F8),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = Color(0xFFCBD5E1)
)

private val DarkColorScheme = darkColorScheme(
    primary = ColorBrandDarkPrimary,
    onPrimary = Color(0xFF08224F),
    primaryContainer = ColorBrandSurfaceDark,
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF67E8F9),
    onSecondary = Color(0xFF063744),
    background = Color(0xFF0B111C),
    surface = Color(0xFF111927),
    surfaceVariant = Color(0xFF1C2738),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF2D3A4F)
)

private val RefGuardTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

@Composable
fun RefGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalRefGuardColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RefGuardTypography,
            content = content
        )
    }
}
