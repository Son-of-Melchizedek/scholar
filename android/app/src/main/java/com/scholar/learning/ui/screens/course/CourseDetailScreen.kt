package com.scholar.learning.ui.screens.course

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scholar.learning.data.model.LessonEntity
import com.scholar.learning.data.model.NodeState
import com.scholar.learning.data.model.NodeType
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.ScholarCard
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

@Composable
fun CourseDetailScreen(
    viewModel: CourseDetailViewModel,
    onBack: () -> Unit,
    onOpenLesson: (Long, Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette
    val course = state.course

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("course-scroll"),
        contentPadding = PaddingValues(
            start = ScholarDimens.screenPadding,
            end = ScholarDimens.screenPadding,
            top = ScholarDimens.space2,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(ScholarDimens.space4)
    ) {
        // Top bar: back + title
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
                Text(
                    course?.title ?: "Course",
                    style = ScholarType.cardTitle,
                    color = palette.onBackground,
                    maxLines = 1
                )
            }
        }

        if (state.loading || course == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Loading…", color = palette.textSecondary) }
            }
            return@LazyColumn
        }

        // Course Overview Hero (§12)
        item { CourseHero(course = course, onContinue = { onOpenLesson(course.id, firstIncomplete(state.lessons)) }) }

        // Learning path: modules + nodes
        state.modules.forEach { module ->
            item {
                Text(
                    "Module ${module.index + 1}",
                    style = ScholarType.sectionTitle,
                    color = palette.onBackground,
                    modifier = Modifier.padding(top = ScholarDimens.space2)
                )
            }
            items(module.lessons, key = { it.id }) { lesson ->
                PathNode(
                    lesson = lesson,
                    isLast = module.lessons.last() == lesson,
                    onClick = { onOpenLesson(course.id, lesson.id) }
                )
            }
        }
    }
}

// ─── Course hero ────────────────────────────────────────────────────────────

@Composable
private fun CourseHero(
    course: com.scholar.learning.data.model.CourseEntity,
    onContinue: () -> Unit
) {
    val palette = ScholarThemeTokens.palette
    val atmosphere = ScholarThemeTokens.atmosphere
    val accent = accentFor(course.accentId)

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp),
        shape = RoundedCornerShape(ScholarDimens.radiusHero)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.22f), atmosphere.heroTint, palette.primaryContainer.copy(alpha = 0.3f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(ScholarDimens.space5),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        course.title,
                        style = ScholarType.pageTitle,
                        color = palette.onBackground
                    )
                    Text(
                        course.description,
                        style = ScholarType.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = ScholarDimens.space1)
                    )
                }
                Column {
                    LinearProgressIndicator(
                        progress = { course.progressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ScholarDimens.progressBarHeight)
                            .clip(CircleShape),
                        color = accent,
                        trackColor = palette.backgroundAlt
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = ScholarDimens.space2),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${course.completedLessons}/${course.totalLessons} lessons · ${course.progressPercent}%",
                            style = ScholarType.caption,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = onContinue,
                            shape = RoundedCornerShape(ScholarDimens.radiusSmall),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = palette.primary)
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(ScholarDimens.space1))
                            Text(if (course.progressPercent > 0) "Continue Lesson" else "Start Course")
                        }
                    }
                }
            }
            PigeonMascot(
                state = if (course.progressPercent > 0) PigeonState.IDLE else PigeonState.WAVE,
                sizeDp = 64,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

// ─── Learning path node (§12) ───────────────────────────────────────────────

@Composable
private fun PathNode(lesson: LessonEntity, isLast: Boolean, onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    val (nodeColor, icon) = when (lesson.state) {
        NodeState.COMPLETED -> palette.positive to Icons.Filled.CheckCircle
        NodeState.CURRENT -> palette.primary to Icons.Filled.PlayArrow
        NodeState.LOCKED -> palette.textSecondary.copy(alpha = 0.4f) to Icons.Filled.Lock
        else -> palette.primary to Icons.Filled.PlayArrow
    }
    val label = when (lesson.type) {
        NodeType.QUIZ -> "Quiz"
        NodeType.PRACTICE -> "Practice"
        NodeType.PROJECT -> "Project"
        NodeType.REVIEW -> "Review"
        NodeType.MILESTONE -> "Milestone"
        NodeType.LESSON -> "Lesson"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ScholarDimens.space1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Node circle + connector line
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(nodeColor.copy(alpha = if (lesson.state == NodeState.LOCKED) 0.12f else 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = nodeColor, modifier = Modifier.size(20.dp))
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(18.dp)
                        .background(palette.border)
                )
            }
        }
        Spacer(Modifier.width(ScholarDimens.space3))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                lesson.title,
                style = ScholarType.body,
                fontWeight = if (lesson.state == NodeState.CURRENT) FontWeight.SemiBold else FontWeight.Normal,
                color = if (lesson.state == NodeState.LOCKED) palette.textSecondary.copy(alpha = 0.6f) else palette.onBackground
            )
            Text(label, style = ScholarType.caption, color = palette.textSecondary)
        }
        if (lesson.state != NodeState.LOCKED) {
            Text(
                if (lesson.state == NodeState.COMPLETED) "✓" else "Start",
                style = ScholarType.caption,
                color = nodeColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                    .clickable(onClick = onClick)
                    .padding(ScholarDimens.space2)
            )
        }
    }
}

private fun firstIncomplete(lessons: List<LessonEntity>): Long =
    lessons.firstOrNull { it.state == NodeState.CURRENT || it.state == NodeState.LOCKED }?.id
        ?: lessons.firstOrNull()?.id ?: 0L

// ─── Accent colors (shared with home/courses) ───────────────────────────────

private fun accentFor(id: String): Color = when (id) {
    "green" -> Color(0xFF25B977)
    "gold" -> Color(0xFFF5A623)
    "blue" -> Color(0xFF4C82F7)
    "magenta" -> Color(0xFFC65FF2)
    "coral" -> Color(0xFFEF5B68)
    else -> Color(0xFF7657F6)
}
