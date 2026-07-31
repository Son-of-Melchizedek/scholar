package com.scholar.learning.ui.screens.courses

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.CourseStatus
import com.scholar.learning.data.model.Difficulty
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.ScholarCard
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

@Composable
fun CoursesScreen(
    viewModel: CoursesViewModel,
    onOpenCourse: (Long) -> Unit,
    onCreateCourse: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("courses-scroll"),
        contentPadding = PaddingValues(
            start = ScholarDimens.screenPadding,
            end = ScholarDimens.screenPadding,
            top = ScholarDimens.space4,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(ScholarDimens.space4)
    ) {
        // Header + streak pill
        item {
            CoursesHeader(title = "My Courses", subtitle = "Your learning journeys", streak = state.streak)
        }

        // Segmented glass tabs (§10)
        item {
            GlassSurface(
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ScholarDimens.space1),
                    horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space1)
                ) {
                    CourseFilter.entries.forEach { f ->
                        FilterTab(
                            filter = f,
                            selected = state.filter == f,
                            onClick = { viewModel.setFilter(f) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Learning statistics (§10)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
                StatCard("Total", state.totalCount, Icons.Filled.MenuBook, color = violet, modifier = Modifier.weight(1f))
                StatCard("In Progress", state.inProgressCount, Icons.Filled.PlayArrow, color = blue, modifier = Modifier.weight(1f))
                StatCard("Completed", state.completedCount, Icons.Filled.CheckCircle, color = green, modifier = Modifier.weight(1f))
                StatCard("Streak", state.streak, Icons.Filled.LocalFireDepartment, color = gold, modifier = Modifier.weight(1f))
            }
        }

        // Filtered course list
        if (state.filtered.isEmpty()) {
            item {
                EmptyCourses(filter = state.filter, onCreateCourse = onCreateCourse)
            }
        } else {
            items(state.filtered, key = { it.id }) { course ->
                if (course.status == CourseStatus.COMPLETED) {
                    CompletedCourseRow(course, onClick = { onOpenCourse(course.id) })
                } else {
                    InProgressCourseCard(course, onClick = { onOpenCourse(course.id) })
                }
            }
        }
    }
}

// ─── Header ─────────────────────────────────────────────────────────────────

@Composable
private fun CoursesHeader(title: String, subtitle: String, streak: Int) {
    val palette = ScholarThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = ScholarType.pageTitle, color = palette.onBackground)
            Text(subtitle, style = ScholarType.body, color = palette.textSecondary)
        }
        PigeonMascot(state = PigeonState.IDLE, sizeDp = 56)
        Spacer(Modifier.width(ScholarDimens.space2))
        if (streak > 0) {
            GlassSurface(shape = RoundedCornerShape(100.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = ScholarDimens.space3, vertical = ScholarDimens.space1),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LocalFireDepartment, null, tint = palette.warmGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$streak", style = ScholarType.metadata, fontWeight = FontWeight.Bold, color = palette.onBackground)
                }
            }
        }
    }
}

// ─── Filter tab ─────────────────────────────────────────────────────────────

@Composable
private fun FilterTab(filter: CourseFilter, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = ScholarThemeTokens.palette
    val bg = if (selected) palette.primary else Color.Transparent
    val fg = if (selected) Color.White else palette.textSecondary
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = ScholarDimens.space2),
        contentAlignment = Alignment.Center
    ) {
        Text(
            filter.label,
            style = ScholarType.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

// ─── Stat card ──────────────────────────────────────────────────────────────

@Composable
private fun StatCard(label: String, value: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier = Modifier) {
    val palette = ScholarThemeTokens.palette
    ScholarCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScholarDimens.space2),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            Text(
                "$value",
                style = ScholarType.cardTitle,
                fontWeight = FontWeight.Bold,
                color = palette.onBackground,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(label, style = ScholarType.caption, color = palette.textSecondary, maxLines = 1)
        }
    }
}

// ─── In-progress full card ──────────────────────────────────────────────────

@Composable
private fun InProgressCourseCard(course: CourseEntity, onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    val accent = accentFor(course.accentId)
    ScholarCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScholarDimens.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(ScholarDimens.radiusCardLarge))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.75f), accent.copy(alpha = 0.4f)))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    course.title.firstOrNull()?.uppercase() ?: "?",
                    style = ScholarType.cardTitle,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(ScholarDimens.space3))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        course.title,
                        style = ScholarType.cardTitle,
                        color = palette.onBackground,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(ScholarDimens.space2))
                    DifficultyBadge(course.difficulty)
                }
                Text(
                    "${course.completedLessons}/${course.totalLessons} lessons",
                    style = ScholarType.caption,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                LinearProgressIndicator(
                    progress = { course.progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ScholarDimens.space2)
                        .height(ScholarDimens.progressBarHeight)
                        .clip(CircleShape),
                    color = accent,
                    trackColor = palette.backgroundAlt
                )
                Text(
                    "${course.progressPercent}%",
                    style = ScholarType.caption,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.End)
                )
            }
            Spacer(Modifier.width(ScholarDimens.space2))
            Icon(Icons.Filled.ChevronRight, "Continue", tint = palette.textSecondary, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun DifficultyBadge(difficulty: Difficulty) {
    val (color, label) = when (difficulty) {
        Difficulty.EASY -> ScholarThemeTokens.palette.difficultyEasy to "Easy"
        Difficulty.MEDIUM -> ScholarThemeTokens.palette.difficultyMedium to "Medium"
        Difficulty.HARD -> ScholarThemeTokens.palette.difficultyHard to "Hard"
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = ScholarDimens.space2, vertical = 2.dp)
    ) {
        Text(label, style = ScholarType.caption, color = color, fontWeight = FontWeight.SemiBold)
    }
}

// ─── Completed compact row ──────────────────────────────────────────────────

@Composable
private fun CompletedCourseRow(course: CourseEntity, onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ScholarDimens.radiusCard))
            .clickable(onClick = onClick)
            .padding(horizontal = ScholarDimens.space4, vertical = ScholarDimens.space3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.CheckCircle, null, tint = palette.positive, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(ScholarDimens.space3))
        Column(modifier = Modifier.weight(1f)) {
            Text(course.title, style = ScholarType.body, fontWeight = FontWeight.SemiBold, color = palette.onBackground)
            Text("Completed", style = ScholarType.caption, color = palette.textSecondary)
        }
    }
}

// ─── Empty state ────────────────────────────────────────────────────────────

@Composable
private fun EmptyCourses(filter: CourseFilter, onCreateCourse: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ScholarDimens.space8),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PigeonMascot(state = PigeonState.IDLE, sizeDp = 96)
        Text(
            if (filter == CourseFilter.ALL) "No courses yet" else "No ${filter.label.lowercase()} yet",
            style = ScholarType.cardTitle,
            color = palette.onBackground,
            modifier = Modifier.padding(top = ScholarDimens.space3)
        )
        Text(
            "Create a course and your journey begins here.",
            style = ScholarType.bodySmall,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(ScholarDimens.space5))
        Button(
            onClick = onCreateCourse,
            shape = RoundedCornerShape(50),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary
            )
        ) {
            Text("Create your first course", style = ScholarType.buttonLabel)
        }
    }
}

// ─── Shared accent palette ──────────────────────────────────────────────────

private val violet = Color(0xFF7657F6)
private val green = Color(0xFF25B977)
private val gold = Color(0xFFF5A623)
private val blue = Color(0xFF4C82F7)
private val magenta = Color(0xFFC65FF2)
private val coral = Color(0xFFEF5B68)

private fun accentFor(id: String): Color = when (id) {
    "green" -> green
    "gold" -> gold
    "blue" -> blue
    "magenta" -> magenta
    "coral" -> coral
    else -> violet
}
