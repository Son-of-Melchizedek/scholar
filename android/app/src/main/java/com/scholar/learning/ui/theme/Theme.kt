package com.scholar.learning.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Scholar semantic color tokens. Screens read these, never raw hex.
 * Theme selection (§16) swaps the ScholarPalette; light/dark (§17) swaps the mode.
 */
data class ScholarPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val positive: Color,
    val warmGold: Color,
    val info: Color,
    val error: Color,
    val background: Color,
    val backgroundAlt: Color,
    val surface: Color,
    val surfaceSolid: Color,
    val onBackground: Color,
    val onSurface: Color,
    val textSecondary: Color,
    val border: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val shadow: Color,
    val difficultyEasy: Color,
    val difficultyMedium: Color,
    val difficultyHard: Color
)

val LightScholarPalette = ScholarPalette(
    primary = PrimaryViolet,
    onPrimary = Color.White,
    primaryContainer = SoftLavender,
    onPrimaryContainer = DeepIndigo,
    accent = AccentMagenta,
    onAccent = Color.White,
    positive = PositiveGreen,
    warmGold = WarmGold,
    info = InfoBlue,
    error = ErrorCoral,
    background = LightBackground,
    backgroundAlt = LightBackgroundAlt,
    surface = LightGlassFill,
    surfaceSolid = LightSurfaceSolid,
    onBackground = LightTextPrimary,
    onSurface = LightTextPrimary,
    textSecondary = LightTextSecondary,
    border = LightBorder,
    glassBorder = LightGlassBorder,
    glassHighlight = LightGlassHighlight,
    shadow = LightShadow,
    difficultyEasy = EasyGreen,
    difficultyMedium = MediumAmber,
    difficultyHard = HardCoral
)

val DarkScholarPalette = ScholarPalette(
    primary = PrimaryVioletDark,
    onPrimary = DeepIndigo,
    primaryContainer = DeepIndigo,
    onPrimaryContainer = SoftLavender,
    accent = AccentMagenta,
    onAccent = Color.White,
    positive = PositiveGreen,
    warmGold = WarmGold,
    info = InfoBlue,
    error = ErrorCoral,
    background = DarkBackground,
    backgroundAlt = DarkBackgroundAlt,
    surface = DarkGlassFill,
    surfaceSolid = DarkSurfaceSolid,
    onBackground = DarkTextPrimary,
    onSurface = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    border = DarkBorder,
    glassBorder = DarkGlassBorder,
    glassHighlight = DarkGlassHighlight,
    shadow = DarkShadow,
    difficultyEasy = EasyGreen,
    difficultyMedium = MediumAmber,
    difficultyHard = HardCoral
)

/** Theme atmospheres (§16) — future themes override atmosphere fields. */
data class ScholarAtmosphere(
    val name: String,
    val gradientStart: Color,
    val gradientEnd: Color,
    val particle: Color,
    val heroTint: Color
)

val AuroraAtmosphere = ScholarAtmosphere(
    name = "Aurora",
    gradientStart = Color(0xFFEEE9FF),
    gradientEnd = Color(0xFFFBFAFF),
    particle = PrimaryViolet,
    heroTint = Color(0x337657F6)
)

val ScholarPaletteLocal = staticCompositionLocalOf { LightScholarPalette }
val ScholarAtmosphereLocal = staticCompositionLocalOf { AuroraAtmosphere }
val ScholarIsDarkLocal = staticCompositionLocalOf { false }

object ScholarThemeTokens {
    val palette: ScholarPalette @Composable get() = ScholarPaletteLocal.current
    val atmosphere: ScholarAtmosphere @Composable get() = ScholarAtmosphereLocal.current
    val isDark: Boolean @Composable get() = ScholarIsDarkLocal.current
}

private val ScholarShapes = Shapes(
    extraSmall = RoundedCornerShape(ScholarDimens.radiusSmall),
    small = RoundedCornerShape(ScholarDimens.radiusCard),
    medium = RoundedCornerShape(ScholarDimens.radiusCardLarge),
    large = RoundedCornerShape(ScholarDimens.radiusHero),
    extraLarge = RoundedCornerShape(ScholarDimens.radiusNav)
)

@Composable
fun ScholarTheme(
    darkMode: Boolean = false,
    palette: ScholarPalette = if (darkMode) DarkScholarPalette else LightScholarPalette,
    atmosphere: ScholarAtmosphere = AuroraAtmosphere,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkMode) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surfaceSolid,
            onSurface = palette.onSurface,
            surfaceVariant = palette.backgroundAlt,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.onPrimaryContainer,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surfaceSolid,
            onSurface = palette.onSurface,
            surfaceVariant = palette.backgroundAlt,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        ScholarPaletteLocal provides palette,
        ScholarAtmosphereLocal provides atmosphere,
        ScholarIsDarkLocal provides darkMode
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = ScholarShapes,
            typography = MaterialTheme.typography,
            content = content
        )
    }
}
