package com.scholar.learning.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scholar.learning.ui.navigation.ScholarDestination
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

/**
 * Floating glass bottom navigation (§8).
 * Rounded glass dock, elevated, violet selected state, dominant central Create button.
 */
@Composable
fun GlassBottomNav(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ScholarThemeTokens.palette
    val shape = RoundedCornerShape(ScholarDimens.radiusNav)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScholarDimens.space4)
            .height(ScholarDimens.navHeight),
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ScholarDimens.navHeight)
                .padding(horizontal = ScholarDimens.space2),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScholarDestination.topLevel.forEach { dest ->
                if (dest == ScholarDestination.Create) {
                    CreateButton(onClick = { onNavigate(dest.route) })
                } else {
                    NavItem(
                        destination = dest,
                        selected = currentRoute == dest.route,
                        onClick = { onNavigate(dest.route) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(
    destination: ScholarDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = ScholarThemeTokens.palette
    val tint by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.textSecondary,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "navTint"
    )
    val iconScale by animateDpAsState(
        targetValue = if (selected) 26.dp else 22.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "navIcon"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space1),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.label,
            tint = tint,
            modifier = Modifier.size(iconScale)
        )
        Text(
            text = destination.label,
            color = tint,
            style = ScholarType.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun CreateButton(onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(ScholarDimens.navCreateButton)
            .clip(CircleShape)
            .background(
                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(palette.primary, palette.accent)
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = ScholarDestination.Create.icon,
            contentDescription = "Create Course",
            tint = Color.White,
            modifier = Modifier.size(30.dp)
        )
    }
}
