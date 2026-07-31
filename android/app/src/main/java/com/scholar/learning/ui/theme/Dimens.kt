package com.scholar.learning.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Scholar layout system (§2) — 8-point spacing grid.
 * Screen padding 20–24dp · radii: small 12–16, card 20–24, hero 28–32, nav 28–34
 * Minimum touch target 48dp.
 */
object ScholarDimens {
    val screenPadding = 20.dp
    val screenPaddingCompact = 16.dp

    // Spacing scale (8pt system)
    val space0 = 0.dp
    val space1 = 4.dp
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 16.dp
    val space5 = 20.dp
    val space6 = 24.dp
    val space8 = 32.dp
    val space10 = 40.dp
    val space12 = 48.dp

    // Corner radii
    val radiusSmall = 12.dp
    val radiusCard = 20.dp
    val radiusCardLarge = 24.dp
    val radiusHero = 28.dp
    val radiusNav = 30.dp

    // Touch targets
    val touchTarget = 48.dp

    // Glass
    val glassBorderWidth = 1.dp
    val glassHighlightHeight = 1.5.dp

    // Bottom nav
    val navHeight = 72.dp
    val navCreateButton = 56.dp

    // Hero
    val heroMinHeight = 200.dp

    // Course cards
    val courseCardHeight = 150.dp
    val progressBarHeight = 6.dp
    val progressBarThin = 4.dp
}
