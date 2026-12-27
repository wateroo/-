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
data class GlassPalette(
    val isDark: Boolean,
    val backdropTop: Color,
    val backdropBottom: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassPillActive: Color,
    val specularBorder: Color,
    val subtleBorder: Color,
    val codeBackground: Color,
    val quoteBackground: Color,
    val badgeAccent: Color,
    val pinColor: Color,
    val pinInkColor: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    backdropTop = IosBackgroundLight,
    backdropBottom = IosCanvasBottomLight,
    glowPrimary = AmbientGlowPrimaryLight,
    glowSecondary = AmbientGlowSecondaryLight,
    glassSurface = GlassSurfaceLight,
    glassSurfaceStrong = GlassSurfaceStrongLight,
    glassPillActive = Color(0xFFFFFFFF),
    specularBorder = GlassSpecularBorderLight,
    subtleBorder = GlassSubtleBorderLight,
    codeBackground = CodeBgLight,
    quoteBackground = QuoteBgLight,
    badgeAccent = IosSecondaryLight,
    pinColor = IosAmber,
    pinInkColor = IosAmberInkLight,
    inkPrimary = InkPrimaryLight,
    inkSecondary = InkSecondaryLight,
    inkTertiary = InkTertiaryLight,
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    backdropTop = IosBackgroundDark,
    backdropBottom = IosCanvasBottomDark,
    glowPrimary = AmbientGlowPrimaryDark,
    glowSecondary = AmbientGlowSecondaryDark,
    glassSurface = GlassSurfaceDark,
    glassSurfaceStrong = GlassSurfaceStrongDark,
    glassPillActive = Color(0xFF3A3A3C),
    specularBorder = GlassSpecularBorderDark,
    subtleBorder = GlassSubtleBorderDark,
    codeBackground = CodeBgDark,
    quoteBackground = QuoteBgDark,
    badgeAccent = IosSecondaryDark,
    pinColor = IosAmber,
    pinInkColor = IosAmberInkDark,
    inkPrimary = InkPrimaryDark,
    inkSecondary = InkSecondaryDark,
    inkTertiary = InkTertiaryDark,
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }

private val LightColors = lightColorScheme(
    primary = IosPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = IosPrimaryContainerLight,
    onPrimaryContainer = InkPrimaryLight,
    secondary = IosSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = IosSecondaryContainerLight,
    onSecondaryContainer = InkPrimaryLight,
    background = IosBackgroundLight,
    onBackground = InkPrimaryLight,
    surface = GlassSurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = InkSecondaryLight,
    outline = GlassSubtleBorderLight,
    error = IosRedLight,
)

private val DarkColors = darkColorScheme(
    primary = IosPrimaryDark,
    onPrimary = Color(0xFF000000),
    primaryContainer = IosPrimaryContainerDark,
    onPrimaryContainer = InkPrimaryDark,
    secondary = IosSecondaryDark,
    onSecondary = Color(0xFF000000),
    secondaryContainer = IosSecondaryContainerDark,
    onSecondaryContainer = InkPrimaryDark,
    background = IosBackgroundDark,
    onBackground = InkPrimaryDark,
    surface = GlassSurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = InkSecondaryDark,
    outline = GlassSubtleBorderDark,
    error = IosRedDark,
)

private val EnshanShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun EnshanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EnshanTypography,
            shapes = EnshanShapes,
            content = content,
        )
    }
}

object EnshanGlass {
    val palette: GlassPalette
        @Composable get() = LocalGlassPalette.current
}
