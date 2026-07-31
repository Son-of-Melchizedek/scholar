package com.scholar.learning.ui.screens.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scholar.learning.data.model.ReviewItemEntity
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.ScholarCard
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    onBack: () -> Unit,
    reducedMotion: Boolean = false
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading…", color = palette.textSecondary)
        }
        return
    }

    if (state.done || state.due.isEmpty()) {
        ReviewDone(dueCount = state.total, onRestart = viewModel::restart, onBack = onBack, reducedMotion = reducedMotion)
        return
    }

    val item = state.current ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScholarDimens.screenPadding)
            .testTag("review-scroll")
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar: back + progress dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = palette.onBackground,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(4.dp)
            )
            Spacer(Modifier.width(ScholarDimens.space2))
            Text(
                "Review · ${state.position}/${state.total}",
                style = ScholarType.metadata,
                color = palette.textSecondary
            )
            Spacer(Modifier.weight(1f))
            repeat(state.total) { i ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .size(if (i == state.currentIndex) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                i < state.currentIndex -> palette.positive
                                i == state.currentIndex -> palette.primary
                                else -> palette.border
                            }
                        )
                )
            }
        }

        Spacer(Modifier.height(ScholarDimens.space6))

        // Card front: question
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp),
            shape = RoundedCornerShape(ScholarDimens.radiusHero)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ScholarDimens.space5),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    item.question,
                    style = ScholarType.pageTitle,
                    color = palette.onBackground
                )
                Spacer(Modifier.height(ScholarDimens.space4))
                if (item.cardType == "saved") {
                    Text("Saved concept", style = ScholarType.caption, color = palette.textSecondary)
                }
            }
        }

        Spacer(Modifier.height(ScholarDimens.space4))

        // Answer side
        if (!state.revealed) {
            Button(
                onClick = viewModel::reveal,
                shape = RoundedCornerShape(ScholarDimens.radiusSmall),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = palette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ScholarDimens.touchTarget)
            ) {
                Text("Show Answer", style = ScholarType.buttonLabel)
            }
        } else {
            ScholarCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(ScholarDimens.space4)) {
                    Text("Answer", style = ScholarType.caption, color = palette.textSecondary)
                    Text(
                        item.answer,
                        style = ScholarType.body,
                        color = palette.onBackground,
                        modifier = Modifier.padding(top = ScholarDimens.space1)
                    )
                }
            }
            Spacer(Modifier.height(ScholarDimens.space3))
            Text(
                "How well did you remember?",
                style = ScholarType.metadata,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(ScholarDimens.space2))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2)
            ) {
                GradeButton("Again", color = palette.error, onClick = { viewModel.grade(0) }, Modifier.weight(1f))
                GradeButton("Hard", color = palette.warmGold, onClick = { viewModel.grade(1) }, Modifier.weight(1f))
                GradeButton("Good", color = palette.info, onClick = { viewModel.grade(2) }, Modifier.weight(1f))
                GradeButton("Easy", color = palette.positive, onClick = { viewModel.grade(3) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GradeButton(label: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
            .background(color.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(vertical = ScholarDimens.space3),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = ScholarType.caption, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ReviewDone(dueCount: Int, onRestart: () -> Unit, onBack: () -> Unit, reducedMotion: Boolean) {
    val palette = ScholarThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScholarDimens.screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PigeonMascot(state = PigeonState.CELEBRATE, sizeDp = 140, reducedMotion = reducedMotion)
        Spacer(Modifier.height(ScholarDimens.space5))
        Text(
            if (dueCount == 0) "All caught up!" else "Review complete!",
            style = ScholarType.pageTitle,
            color = palette.onBackground
        )
        Spacer(Modifier.height(ScholarDimens.space1))
        Text(
            if (dueCount == 0) "No cards are due right now. Check back later."
            else "You reviewed $dueCount card${if (dueCount == 1) "" else "s"}. Memory locked in.",
            style = ScholarType.body,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(ScholarDimens.space5))
        Button(
            onClick = onRestart,
            shape = RoundedCornerShape(ScholarDimens.radiusSmall),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = palette.primary)
        ) {
            Text("Review Again")
        }
        Spacer(Modifier.height(ScholarDimens.space2))
        androidx.compose.material3.TextButton(onClick = onBack) {
            Text("Back", color = palette.textSecondary)
        }
    }
}
