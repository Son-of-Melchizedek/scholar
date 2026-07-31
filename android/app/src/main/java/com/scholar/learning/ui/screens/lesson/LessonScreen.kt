package com.scholar.learning.ui.screens.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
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
import com.scholar.learning.data.model.GeneratedBlock
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.ScholarCard
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

private val AI_ACTIONS = listOf(
    "Explain simply" to "Explain this more simply, step by step.",
    "Give an example" to "Give me a concrete real-world example.",
    "Quiz me" to "Test my understanding with a practice question.",
    "Ask AI" to "Explain anything from this lesson I ask about."
)

@Composable
fun LessonScreen(
    viewModel: LessonViewModel,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("lesson-scroll"),
        contentPadding = PaddingValues(
            start = ScholarDimens.screenPadding,
            end = ScholarDimens.screenPadding,
            top = ScholarDimens.space2,
            bottom = ScholarDimens.space8
        ),
        verticalArrangement = Arrangement.spacedBy(ScholarDimens.space4)
    ) {
        // Top bar
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                Column {
                    Text(state.lesson?.title ?: "Lesson", style = ScholarType.cardTitle, color = palette.onBackground)
                    Text(state.courseTitle, style = ScholarType.caption, color = palette.textSecondary)
                }
            }
        }

        // Learning objective
        state.lesson?.objective?.takeIf { it.isNotBlank() }?.let { obj ->
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ScholarDimens.radiusCard),
                    tint = palette.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        "🎯 $obj",
                        style = ScholarType.body,
                        color = palette.onPrimaryContainer,
                        modifier = Modifier.padding(ScholarDimens.space4)
                    )
                }
            }
        }

        // Content blocks
        itemsIndexed(state.blocks) { index, block ->
            when (block.kind) {
                "question" -> QuestionBlock(
                    block = block,
                    questionState = state.questionStates[index],
                    onSelect = { option -> viewModel.selectAnswer(index, option) }
                )
                "example" -> ExampleBlock(block)
                "summary" -> SummaryBlock(block)
                else -> ExplanationBlock(block)
            }
        }

        // AI action row (§13)
        item {
            AiActionRow(
                thinking = state.aiThinking,
                onAction = viewModel::askAi
            )
        }

        // AI answer
        state.aiAnswer?.let { answer ->
            item {
                ScholarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(ScholarDimens.space4)) {
                        Text("Scholar AI", style = ScholarType.cardTitle, color = palette.primary)
                        Text(
                            answer,
                            style = ScholarType.bodySmall,
                            color = palette.onBackground,
                            modifier = Modifier.padding(top = ScholarDimens.space2)
                        )
                    }
                }
            }
        }

        // Complete lesson
        if (!state.completed) {
            item {
                Button(
                    onClick = { viewModel.finishLesson(onNext) },
                    shape = RoundedCornerShape(ScholarDimens.radiusSmall),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = palette.positive),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ScholarDimens.touchTarget)
                ) {
                    Text("Complete Lesson", style = ScholarType.buttonLabel)
                }
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = ScholarDimens.space4),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PigeonMascot(state = PigeonState.CELEBRATE, sizeDp = 96)
                        Text(
                            "Lesson complete! +10 XP",
                            style = ScholarType.cardTitle,
                            color = palette.positive,
                            modifier = Modifier.padding(top = ScholarDimens.space2)
                        )
                    }
                }
            }
        }
    }
}

// ─── Blocks ─────────────────────────────────────────────────────────────────

@Composable
private fun ExplanationBlock(block: GeneratedBlock) {
    val palette = ScholarThemeTokens.palette
    Text(block.text, style = ScholarType.body, color = palette.onBackground)
}

@Composable
private fun ExampleBlock(block: GeneratedBlock) {
    val palette = ScholarThemeTokens.palette
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ScholarDimens.radiusCard),
        tint = palette.info.copy(alpha = 0.08f)
    ) {
        Column(modifier = Modifier.padding(ScholarDimens.space4)) {
            Text("Example", style = ScholarType.caption, color = palette.info, fontWeight = FontWeight.SemiBold)
            Text(
                block.text,
                style = ScholarType.bodySmall,
                color = palette.onBackground,
                modifier = Modifier.padding(top = ScholarDimens.space1)
            )
        }
    }
}

@Composable
private fun SummaryBlock(block: GeneratedBlock) {
    val palette = ScholarThemeTokens.palette
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ScholarDimens.radiusCard),
        tint = palette.positive.copy(alpha = 0.08f)
    ) {
        Column(modifier = Modifier.padding(ScholarDimens.space4)) {
            Text("Summary", style = ScholarType.caption, color = palette.positive, fontWeight = FontWeight.SemiBold)
            Text(
                block.text,
                style = ScholarType.bodySmall,
                color = palette.onBackground,
                modifier = Modifier.padding(top = ScholarDimens.space1)
            )
        }
    }
}

@Composable
private fun QuestionBlock(
    block: GeneratedBlock,
    questionState: QuestionState?,
    onSelect: (Int) -> Unit
) {
    val palette = ScholarThemeTokens.palette
    val verdict = questionState?.verdict
    ScholarCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ScholarDimens.space4)) {
            Text(block.text, style = ScholarType.body, fontWeight = FontWeight.SemiBold, color = palette.onBackground)
            Spacer(Modifier.height(ScholarDimens.space3))
            block.options.forEachIndexed { i, option ->
                val selected = questionState?.selected == i
                val isCorrect = option == block.answer
                val bg = when {
                    verdict == null && selected -> palette.primary.copy(alpha = 0.14f)
                    verdict != null && isCorrect -> palette.positive.copy(alpha = 0.16f)
                    verdict != null && selected && !isCorrect -> palette.error.copy(alpha = 0.16f)
                    else -> Color.Transparent
                }
                val fg = when {
                    verdict != null && isCorrect -> palette.positive
                    verdict != null && selected && !isCorrect -> palette.error
                    selected -> palette.primary
                    else -> palette.onBackground
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ScholarDimens.radiusCard))
                        .background(bg)
                        .clickable(enabled = verdict == null) { onSelect(i) }
                        .padding(ScholarDimens.space3),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (selected) palette.primary else palette.backgroundAlt),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White))
                    }
                    Spacer(Modifier.width(ScholarDimens.space3))
                    Text(option, style = ScholarType.bodySmall, color = fg)
                }
                Spacer(Modifier.height(ScholarDimens.space1))
            }
            when (verdict) {
                Verdict.OPTIMAL -> Text(
                    "✓ Correct — ${block.explanation.ifBlank { "Great job!" }}",
                    style = ScholarType.caption, color = palette.positive,
                    modifier = Modifier.padding(top = ScholarDimens.space2)
                )
                Verdict.ADEQUATE -> Text(
                    "~ Good — ${block.explanation.ifBlank { "You're on track." }}",
                    style = ScholarType.caption, color = palette.warmGold,
                    modifier = Modifier.padding(top = ScholarDimens.space2)
                )
                Verdict.POOR -> Text(
                    "✗ Not quite — ${block.explanation.ifBlank { "Review the section above." }}",
                    style = ScholarType.caption, color = palette.error,
                    modifier = Modifier.padding(top = ScholarDimens.space2)
                )
                null -> {}
            }
        }
    }
}

// ─── AI actions ─────────────────────────────────────────────────────────────

@Composable
private fun AiActionRow(thinking: Boolean, onAction: (String) -> Unit) {
    val palette = ScholarThemeTokens.palette
    Column {
        Text("Scholar AI", style = ScholarType.sectionTitle, color = palette.onBackground)
        Spacer(Modifier.height(ScholarDimens.space2))
        Row(horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
            AI_ACTIONS.take(2).forEach { (label, prompt) ->
                AiChip(label, prompt, thinking, onAction, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(ScholarDimens.space2))
        Row(horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
            AI_ACTIONS.takeLast(2).forEach { (label, prompt) ->
                AiChip(label, prompt, thinking, onAction, Modifier.weight(1f))
            }
        }
        if (thinking) {
            Spacer(Modifier.height(ScholarDimens.space2))
            Text("Pigeon is thinking…", style = ScholarType.caption, color = palette.textSecondary)
        }
    }
}

@Composable
private fun AiChip(label: String, prompt: String, disabled: Boolean, onAction: (String) -> Unit, modifier: Modifier = Modifier) {
    val palette = ScholarThemeTokens.palette
    GlassSurface(
        modifier = modifier
            .clip(RoundedCornerShape(ScholarDimens.radiusCard))
            .clickable(enabled = !disabled) { onAction(prompt) },
        shape = RoundedCornerShape(ScholarDimens.radiusCard),
        tint = palette.primaryContainer.copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScholarDimens.space3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.AutoAwesome, null, tint = palette.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(ScholarDimens.space1))
            Text(label, style = ScholarType.caption, color = palette.onBackground)
        }
    }
}
