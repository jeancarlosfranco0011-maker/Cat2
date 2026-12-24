package com.cat2.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cat2.shared.model.ThemeMode

@Immutable
data class Cat2Colors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val text: Color,
    val textSecondary: Color,
    val outline: Color,
    val error: Color,
    val success: Color,
)

/** Paleta oscura oficial de Cat2. */
val DarkCat2Colors = Cat2Colors(
    isDark = true,
    background = Color(0xFF101827),
    surface = Color(0xFF1B2B42),
    surfaceRaised = Color(0xFF243652),
    primary = Color(0xFF55D9DC),
    onPrimary = Color(0xFF062B2E),
    secondary = Color(0xFF668CFF),
    onSecondary = Color(0xFF0B1A4D),
    text = Color(0xFFF5F7FA),
    textSecondary = Color(0xFFA8BACB),
    outline = Color(0x33A8BACB),
    error = Color(0xFFFF6B7A),
    success = Color(0xFF4ADE9A),
)

/** Variante clara derivada de la oficial, con contraste suficiente para texto. */
val LightCat2Colors = Cat2Colors(
    isDark = false,
    background = Color(0xFFF4F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFE9EFF8),
    primary = Color(0xFF08797F),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF3B5BDB),
    onSecondary = Color(0xFFFFFFFF),
    text = Color(0xFF101827),
    textSecondary = Color(0xFF4A5D73),
    outline = Color(0x26101827),
    error = Color(0xFFC62839),
    success = Color(0xFF15803D),
)

val LocalCat2Colors = staticCompositionLocalOf { DarkCat2Colors }

/** true cuando el ancho disponible es reducido (teléfono). Lo define la estructura de la app. */
val LocalCompact = compositionLocalOf { true }

object Cat2Theme {
    val colors: Cat2Colors
        @Composable get() = LocalCat2Colors.current
}

val Cat2FontFamily: FontFamily = FontFamily.SansSerif

private fun style(size: Int, weight: FontWeight, spacing: Double = 0.0, line: Int = 0) = TextStyle(
    fontFamily = Cat2FontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    letterSpacing = spacing.sp,
    lineHeight = if (line > 0) line.sp else TextStyle.Default.lineHeight,
)

val Cat2Typography = Typography(
    headlineLarge = style(30, FontWeight.Bold, -0.5, 36),
    headlineMedium = style(24, FontWeight.Bold, -0.3, 30),
    titleLarge = style(20, FontWeight.SemiBold, -0.2, 26),
    titleMedium = style(16, FontWeight.SemiBold, 0.0, 22),
    bodyLarge = style(16, FontWeight.Normal, 0.1, 24),
    bodyMedium = style(14, FontWeight.Normal, 0.1, 20),
    bodySmall = style(12, FontWeight.Normal, 0.2, 16),
    labelLarge = style(14, FontWeight.SemiBold, 0.2, 20),
    labelMedium = style(12, FontWeight.Medium, 0.3, 16),
    labelSmall = style(10, FontWeight.Medium, 0.3, 14),
)

val Cat2Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun Cat2Colors.toMaterial() = if (isDark) {
    darkColorScheme(
        primary = primary, onPrimary = onPrimary, secondary = secondary, onSecondary = onSecondary,
        background = background, onBackground = text, surface = surface, onSurface = text,
        surfaceVariant = surfaceRaised, onSurfaceVariant = textSecondary, outline = outline,
        error = error,
    )
} else {
    lightColorScheme(
        primary = primary, onPrimary = onPrimary, secondary = secondary, onSecondary = onSecondary,
        background = background, onBackground = text, surface = surface, onSurface = text,
        surfaceVariant = surfaceRaised, onSurfaceVariant = textSecondary, outline = outline,
        error = error,
    )
}

/** Tema de Cat2: claro, oscuro o automático según el sistema. */
@Composable
fun Cat2Theme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkCat2Colors else LightCat2Colors
    MaterialTheme(colorScheme = colors.toMaterial(), typography = Cat2Typography, shapes = Cat2Shapes) {
        CompositionLocalProvider(LocalCat2Colors provides colors) {
            Box(Modifier.fillMaxSize().background(colors.background)) { content() }
        }
    }
}
