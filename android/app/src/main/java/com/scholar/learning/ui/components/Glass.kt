package com.scholar.learning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens

/**
 * Liquid Glass surface (§5).
 * Semi-transparent fill + 1dp border + inner top highlight + diffuse shadow.
 * Blur is emulated via translucency + highlight so readability always wins.
 * Used on: hero panels, nav container, FAB, modal sheets, theme selectors, AI panels.
 * NOT used on every card — content cards stay solid.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(ScholarDimens.radiusCard),
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = ScholarThemeTokens.palette
    val fill = tint ?: palette.surface
    val r = ScholarDimens.radiusCard

    Box(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = palette.shadow,
                spotColor = palette.shadow
            )
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        fill.copy(alpha = 0.92f),
                        fill.copy(alpha = 0.82f)
                    )
                ),
                shape = shape
            )
            .border(
                width = ScholarDimens.glassBorderWidth,
                color = palette.glassBorder,
                shape = shape
            )
            .drawBehind {
                // Inner top highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to palette.glassHighlight.copy(alpha = 0.9f),
                        1f to Color.Transparent
                    ),
                    topLeft = Offset(size.width * 0.06f, size.height * 0.02f),
                    size = Size(size.width * 0.88f, size.height * 0.06f),
                    cornerRadius = CornerRadius(r.value * 0.5f, r.value * 0.5f)
                )
            },
        content = content
    )
}

/**
 * Elevated solid card — content cards that must stay readable (not glass).
 */
@Composable
fun ScholarCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(ScholarDimens.radiusCard),
    content: @Composable BoxScope.() -> Unit
) {
    val palette = ScholarThemeTokens.palette
    Box(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = palette.shadow,
                spotColor = palette.shadow
            )
            .background(palette.surfaceSolid, shape)
            .border(1.dp, palette.border, shape),
        content = content
    )
}
