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
import androidx.compose.ui.unit.dp

@Immutable
data class FiberExtendedColors(
    val canvasOuter: Color,
    val sheet: Color,
    val pill: Color,
    val subtleSurface: Color,
    val border: Color,
    val navActivePill: Color,
    val obsidian: Color,
    val onObsidian: Color,
    val userBubble: Color,
    val inkMuted: Color,
    val terracottaSoft: Color,
    val sage: Color,
    val sageSoft: Color
)

private val LightExtendedColors = FiberExtendedColors(
    canvasOuter = FiberCanvasOuterLight,
    sheet = FiberSheetLight,
    pill = FiberPillLight,
    subtleSurface = FiberSubtleSurfaceLight,
    border = FiberBorderLight,
    navActivePill = FiberNavActivePillLight,
    obsidian = FiberObsidianLight,
    onObsidian = Color(0xFFFFFFFF),
    userBubble = FiberUserBubbleLight,
    inkMuted = FiberInkMutedLight,
    terracottaSoft = FiberTerracottaSoftLight,
    sage = FiberSage,
    sageSoft = FiberSageSoft
)

private val DarkExtendedColors = FiberExtendedColors(
    canvasOuter = FiberCanvasOuterDark,
    sheet = FiberSheetDark,
    pill = FiberPillDark,
    subtleSurface = FiberSubtleSurfaceDark,
    border = FiberBorderDark,
    navActivePill = FiberNavActivePillDark,
    obsidian = FiberObsidianDark,
    onObsidian = Color(0xFF141413),
    userBubble = FiberUserBubbleDark,
    inkMuted = FiberInkMutedDark,
    terracottaSoft = FiberTerracottaSoftDark,
    sage = Color(0xFF8AB89B),
    sageSoft = Color(0xFF202D25)
)

val LocalFiberColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = FiberTerracotta,
    onPrimary = Color.White,
    primaryContainer = FiberTerracottaSoftLight,
    onPrimaryContainer = FiberTerracottaDeep,
    secondary = FiberInkPrimaryLight,
    onSecondary = Color.White,
    secondaryContainer = FiberNavActivePillLight,
    onSecondaryContainer = FiberInkPrimaryLight,
    tertiary = FiberSage,
    onTertiary = Color.White,
    background = FiberCanvasOuterLight,
    onBackground = FiberInkPrimaryLight,
    surface = FiberSheetLight,
    onSurface = FiberInkPrimaryLight,
    surfaceVariant = FiberSubtleSurfaceLight,
    onSurfaceVariant = FiberInkSecondaryLight,
    outline = FiberBorderLight,
    outlineVariant = Color(0xFFEFEDE8),
    error = FiberCrimson,
    onError = Color.White,
    errorContainer = FiberCrimsonSoft,
    onErrorContainer = FiberCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = FiberTerracotta,
    onPrimary = Color(0xFF1A120E),
    primaryContainer = FiberTerracottaSoftDark,
    onPrimaryContainer = Color(0xFFF3B5A0),
    secondary = FiberInkPrimaryDark,
    onSecondary = Color(0xFF161513),
    secondaryContainer = FiberNavActivePillDark,
    onSecondaryContainer = FiberInkPrimaryDark,
    tertiary = Color(0xFF8AB89B),
    onTertiary = Color(0xFF102016),
    background = FiberCanvasOuterDark,
    onBackground = FiberInkPrimaryDark,
    surface = FiberSheetDark,
    onSurface = FiberInkPrimaryDark,
    surfaceVariant = FiberSubtleSurfaceDark,
    onSurfaceVariant = FiberInkSecondaryDark,
    outline = FiberBorderDark,
    outlineVariant = Color(0xFF2B2A26),
    error = Color(0xFFE07D7D),
    onError = Color(0xFF290E0E),
    errorContainer = Color(0xFF3E1E1E),
    onErrorContainer = Color(0xFFF5BABA)
)

val FiberShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FiberTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFiberColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = FiberShapes,
            content = content
        )
    }
}

object FiberThemeTokens {
    val colors: FiberExtendedColors
        @Composable
        get() = LocalFiberColors.current
}
