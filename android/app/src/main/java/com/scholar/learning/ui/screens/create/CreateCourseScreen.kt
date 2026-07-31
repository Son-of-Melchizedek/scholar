package com.scholar.learning.ui.screens.create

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

private val LEVELS = listOf("Complete beginner", "Some familiarity", "Intermediate", "Advanced")
private val GOALS = listOf(
    "Understand the fundamentals", "Pass an exam", "Apply it professionally",
    "Build a project", "Teach someone else", "Explore for curiosity"
)
private val INTENSITIES = listOf("Quick introduction", "Practical sprint", "Complete course", "Deep mastery")
private val MINUTES = listOf(5, 10, 20, 30)
private val STYLES = listOf(
    "Visual explanations", "Practical examples", "Stories and analogies", "Quizzes",
    "Projects", "Flashcards", "Case studies", "Socratic questions"
)

@Composable
fun CreateCourseScreen(
    viewModel: CreateCourseViewModel,
    onGenerated: (Long) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette

    if (state.generating) {
        GeneratingState(
            stage = state.generationStage,
            error = state.error,
            onRetry = { viewModel.generate(onGenerated) },
            onOpenSettings = onOpenSettings
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = ScholarDimens.screenPadding)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(ScholarDimens.space4))
        StepDots(current = state.step.ordinal, total = CreateStep.entries.size)
        Spacer(Modifier.height(ScholarDimens.space4))

        Text(
            state.step.prompt,
            style = ScholarType.pageTitle,
            color = palette.onBackground
        )
        Spacer(Modifier.height(ScholarDimens.space2))

        when (state.step) {
            CreateStep.TOPIC -> TopicStep(value = state.topic, onChange = viewModel::setTopic)
            CreateStep.LEVEL -> SingleChoiceStep(LEVELS, state.level, viewModel::setLevel)
            CreateStep.GOAL -> SingleChoiceStep(GOALS, state.goal, viewModel::setGoal)
            CreateStep.INTENSITY -> SingleChoiceStep(INTENSITIES, state.intensity, viewModel::setIntensity)
            CreateStep.COMMITMENT -> CommitmentStep(state.dailyMinutes, viewModel::setDailyMinutes)
            CreateStep.STYLE -> MultiChoiceStep(STYLES, state.learningStyles, viewModel::toggleStyle)
        }

        Spacer(Modifier.height(ScholarDimens.space6))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space3)
        ) {
            if (state.step != CreateStep.TOPIC) {
                OutlinedButton(
                    onClick = viewModel::back,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.width(18.dp))
                    Spacer(Modifier.width(ScholarDimens.space1))
                    Text("Back")
                }
            }
            Button(
                onClick = {
                    if (state.step == CreateStep.STYLE) viewModel.generate(onGenerated)
                    else viewModel.next()
                },
                enabled = state.canAdvance,
                shape = RoundedCornerShape(50),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary,
                    disabledContainerColor = palette.border,
                    disabledContentColor = palette.textSecondary
                ),
                modifier = Modifier
                    .weight(2f)
                    .height(ScholarDimens.touchTarget)
            ) {
                Text(
                    if (state.step == CreateStep.STYLE) "Generate Course" else "Continue",
                    style = ScholarType.buttonLabel
                )
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.width(18.dp))
            }
        }
        Spacer(Modifier.height(ScholarDimens.space8))
    }
}

// ─── Step dots ──────────────────────────────────────────────────────────────

@Composable
private fun StepDots(current: Int, total: Int) {
    val palette = ScholarThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { i ->
            Box(
                modifier = Modifier
                    .width(if (i == current) 28.dp else 10.dp)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            i < current -> palette.primary.copy(alpha = 0.45f)
                            i == current -> palette.primary
                            else -> palette.textSecondary.copy(alpha = 0.35f)
                        }
                    )
            )
            if (i < total - 1) Spacer(Modifier.width(ScholarDimens.space1))
        }
    }
}

// ─── Steps ──────────────────────────────────────────────────────────────────

@Composable
private fun TopicStep(value: String, onChange: (String) -> Unit) {
    val palette = ScholarThemeTokens.palette
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text("e.g. Game theory for business negotiations", color = palette.textSecondary) },
            singleLine = false,
            minLines = 2,
            shape = RoundedCornerShape(ScholarDimens.radiusCard),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.textSecondary.copy(alpha = 0.45f),
                focusedContainerColor = palette.surfaceSolid,
                unfocusedContainerColor = palette.surfaceSolid,
                cursorColor = palette.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("topic-input")
        )
        Spacer(Modifier.height(ScholarDimens.space3))
        Text("Try a suggestion:", style = ScholarType.caption, color = palette.textSecondary)
        Spacer(Modifier.height(ScholarDimens.space2))
        listOf("The Psychology of Habits", "Biblical Greek", "Game Theory").forEach { s ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                    .clickable { onChange(s) }
                    .padding(vertical = ScholarDimens.space3, horizontal = ScholarDimens.space1),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s,
                    style = ScholarType.bodySmall,
                    color = palette.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Text("+ Add", style = ScholarType.monoLabel, color = palette.primary)
            }
        }
    }
}

@Composable
private fun SingleChoiceStep(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
        options.forEach { option ->
            val chosen = option == selected
            val palette = ScholarThemeTokens.palette
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ScholarDimens.radiusCard))
                    .clickable { onSelect(option) },
                shape = RoundedCornerShape(ScholarDimens.radiusCard),
                tint = if (chosen) palette.primary.copy(alpha = 0.18f) else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ScholarDimens.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(20.dp)
                            .clip(CircleShape)
                            .background(if (chosen) palette.primary else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (chosen) {
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                    Spacer(Modifier.width(ScholarDimens.space3))
                    Text(option, style = ScholarType.body, color = palette.onBackground)
                }
            }
        }
    }
}

@Composable
private fun CommitmentStep(minutes: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
        MINUTES.forEach { m ->
            val chosen = minutes == m
            val palette = ScholarThemeTokens.palette
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ScholarDimens.radiusCard))
                    .clickable { onSelect(m) },
                shape = RoundedCornerShape(ScholarDimens.radiusCard),
                tint = if (chosen) palette.primary.copy(alpha = 0.18f) else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ScholarDimens.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$m minutes/day", style = ScholarType.body, color = palette.onBackground)
                }
            }
        }
    }
}

@Composable
private fun MultiChoiceStep(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
        options.forEach { option ->
            val chosen = option in selected
            val palette = ScholarThemeTokens.palette
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ScholarDimens.radiusCard))
                    .clickable { onToggle(option) },
                shape = RoundedCornerShape(ScholarDimens.radiusCard),
                tint = if (chosen) palette.primary.copy(alpha = 0.18f) else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ScholarDimens.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (chosen) palette.primary else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        if (chosen) {
                            Text("✓", color = Color.White, style = ScholarType.caption, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(ScholarDimens.space3))
                    Text(option, style = ScholarType.body, color = palette.onBackground)
                }
            }
        }
    }
}

// ─── Generation state (§11) ─────────────────────────────────────────────────

@Composable
private fun GeneratingState(stage: String, error: String?, onRetry: () -> Unit, onOpenSettings: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScholarDimens.screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PigeonMascot(state = if (error != null) PigeonState.IDLE else PigeonState.THINKING, sizeDp = 160)
        Spacer(Modifier.height(ScholarDimens.space6))
        Text(
            if (error != null) "Something went wrong" else "Building your course",
            style = ScholarType.pageTitle,
            color = palette.onBackground
        )
        Spacer(Modifier.height(ScholarDimens.space2))
        Text(
            if (error != null) error else stage,
            style = ScholarType.body,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        if (error != null) {
            Spacer(Modifier.height(ScholarDimens.space4))
            Button(onClick = onRetry, shape = RoundedCornerShape(50)) {
                Text("Try Again")
            }
            Spacer(Modifier.height(ScholarDimens.space2))
            TextButton(onClick = onOpenSettings) {
                Text("Open Settings — check your AI provider", color = palette.primary)
            }
        }
    }
}
