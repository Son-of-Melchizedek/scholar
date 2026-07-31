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
    primary = PrimaryBrass,
    onPrimary = DeepBrass,
    primaryContainer = SoftBrass,
    onPrimaryContainer = DeepBrass,
    accent = AccentViolet,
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
    primary = PrimaryBrassDark,
    onPrimary = Color(0xFF1E1708),
    primaryContainer = Color(0xFF2A2110),
    onPrimaryContainer = SoftBrass,
    accent = AccentVioletDark,
    onAccent = Color(0xFF17102E),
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
    gradientStart = Color(0xFFFBF4E2),
    gradientEnd = Color(0xFFFEFBF2),
    particle = PrimaryBrass,
    heroTint = Color(0x22B98A2F)
)

val OceanAtmosphere = ScholarAtmosphere(
    name = "Ocean",
    gradientStart = Color(0xFFE4F2FB),
    gradientEnd = Color(0xFFF7FCFE),
    particle = Color(0xFF2E86C1),
    heroTint = Color(0x332E86C1)
)

val ForestAtmosphere = ScholarAtmosphere(
    name = "Forest",
    gradientStart = Color(0xFFE8F3E7),
    gradientEnd = Color(0xFFF9FCF7),
    particle = Color(0xFF3E8E5A),
    heroTint = Color(0x333E8E5A)
)

val SunsetAtmosphere = ScholarAtmosphere(
    name = "Sunset",
    gradientStart = Color(0xFFFDEBE9),
    gradientEnd = Color(0xFFFFF9F6),
    particle = Color(0xFFD9705F),
    heroTint = Color(0x33D9705F)
)

val SpaceAtmosphere = ScholarAtmosphere(
    name = "Space",
    gradientStart = Color(0xFFE9E8F7),
    gradientEnd = Color(0xFFFAFAFE),
    particle = Color(0xFF6C5CE7),
    heroTint = Color(0x336C5CE7)
)

val MinimalAtmosphere = ScholarAtmosphere(
    name = "Minimal",
    gradientStart = Color(0xFFF3F3F4),
    gradientEnd = Color(0xFFFCFCFC),
    particle = Color(0xFF8A8A8E),
    heroTint = Color(0x228A8A8E)
)

val ClassicAtmosphere = ScholarAtmosphere(
    name = "Classic",
    gradientStart = Color(0xFFFFF3E2),
    gradientEnd = Color(0xFFFFFBF4),
    particle = Color(0xFFC07B2F),
    heroTint = Color(0x33C07B2F)
)

/** Map a persisted theme id (ScholarPrefs.theme) to its atmosphere. */
fun atmosphereFor(themeId: String): ScholarAtmosphere = when (themeId) {
    "ocean" -> OceanAtmosphere
    "forest" -> ForestAtmosphere
    "sunset" -> SunsetAtmosphere
    "space" -> SpaceAtmosphere
    "minimal" -> MinimalAtmosphere
    "classic" -> ClassicAtmosphere
    else -> AuroraAtmosphere
}

val ScholarPaletteLocal = staticCompositionLocalOf { LightScholarPalette }
val ScholarAtmosphereLocal = staticCompositionLocalOf { AuroraAtmosphere }
val ScholarIsDarkLocal = staticCompositionLocalOf { false }
val ScholarReducedMotionLocal = staticCompositionLocalOf { false }

object ScholarThemeTokens {
    val palette: ScholarPalette @Composable get() = ScholarPaletteLocal.current
    val atmosphere: ScholarAtmosphere @Composable get() = ScholarAtmosphereLocal.current
    val isDark: Boolean @Composable get() = ScholarIsDarkLocal.current
    val reducedMotion: Boolean @Composable get() = ScholarReducedMotionLocal.current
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
    reducedMotion: Boolean = false,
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
        ScholarIsDarkLocal provides darkMode,
        ScholarReducedMotionLocal provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = ScholarShapes,
            typography = androidx.compose.material3.Typography(
                headlineLarge = ScholarType.display,
                headlineMedium = ScholarType.pageTitle,
                titleLarge = ScholarType.sectionTitle,
                titleMedium = ScholarType.cardTitle,
                bodyLarge = ScholarType.body,
                bodyMedium = ScholarType.bodySmall,
                labelLarge = ScholarType.buttonLabel,
                labelMedium = ScholarType.metadata,
                labelSmall = ScholarType.caption
            ),
            content = content
        )
    }
}
