package com.scholar.learning.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.scholar.learning.ui.components.GlassSurface
import com.scholar.learning.ui.components.PigeonMascot
import com.scholar.learning.ui.components.PigeonState
import com.scholar.learning.ui.components.ScholarCard
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarThemeTokens
import com.scholar.learning.ui.theme.ScholarType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onCreateCourse: () -> Unit,
    onOpenCourse: (Long) -> Unit,
    onBrowseAll: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = ScholarThemeTokens.palette

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home-scroll"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = ScholarDimens.screenPadding,
            end = ScholarDimens.screenPadding,
            top = ScholarDimens.space4,
            bottom = 120.dp // clearance for floating bottom nav
        ),
        verticalArrangement = Arrangement.spacedBy(ScholarDimens.space4)
    ) {
        // 9.1 Header: greeting + streak pill
        item { Header(greeting = state.greeting, streak = state.streak) }

        // 9.2 Create Course hero
        item {
            CreateCourseHero(onClick = onCreateCourse)
        }

        // 9.3 Continue Learning
        state.continueCourse?.let { course ->
            item {
                SectionHeading("Continue learning", action = "See all", onAction = { })
            }
            item {
                ContinueLearningCard(course = course, onOpen = { onOpenCourse(course.id) })
            }
        }

        // 9.5 Daily Quest
        item {
            DailyQuestCard(
                done = state.questDone,
                progress = state.questProgress,
                goal = state.dailyGoal,
                onGo = onCreateCourse
            )
        }

        // 9.4 My Courses
        if (state.courses.isNotEmpty()) {
            item { SectionHeading("My courses", action = "See all", onAction = { }) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space3)) {
                    items(state.courses) { course ->
                        CourseCard(course = course, onClick = { onOpenCourse(course.id) })
                    }
                }
            }
        }

        // 9.6 Explore Topics
        item { SectionHeading("Explore topics", action = "Browse all", onAction = onBrowseAll) }
        item {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScholarDimens.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(ScholarDimens.space2),
                verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)
            ) {
                TOPICS.forEachIndexed { i, topic ->
                    TopicChip(topic, accentIndex = i)
                }
            }
        }

        // 9.7 Popular sample topics
        item { SectionHeading("Popular sample topics") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(ScholarDimens.space2)) {
                SAMPLE_TOPICS.forEach { sample ->
                    SampleTopicRow(sample, onClick = onCreateCourse)
                }
            }
        }
    }
}

// ─── 9.1 Header ─────────────────────────────────────────────────────────────

@Composable
private fun Header(greeting: String, streak: Int) {
    val palette = ScholarThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting,
                style = ScholarType.displayGreeting,
                color = palette.onBackground
            )
            Text(
                text = "What will you master today?",
                style = ScholarType.body,
                color = palette.textSecondary
            )
        }
        if (streak > 0) {
            GlassSurface(
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.padding(start = ScholarDimens.space2)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = ScholarDimens.space3,
                        vertical = ScholarDimens.space1
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = palette.warmGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(ScholarDimens.space1))
                    Text(
                        text = "$streak",
                        style = ScholarType.metadata,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground
                    )
                }
            }
        }
    }
}

// ─── 9.2 Create Course Hero ─────────────────────────────────────────────────

@Composable
private fun CreateCourseHero(onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    val atmosphere = ScholarThemeTokens.atmosphere

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .height(ScholarDimens.heroMinHeight),
        shape = RoundedCornerShape(ScholarDimens.radiusHero)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Atmospheric gradient wash
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                atmosphere.heroTint,
                                Color.Transparent,
                                palette.primaryContainer.copy(alpha = 0.35f)
                            )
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
                        text = "Create a course",
                        style = ScholarType.cardTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground
                    )
                    Text(
                        text = "Turn any topic into a personalized learning journey.",
                        style = ScholarType.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = ScholarDimens.space1)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PigeonMascot(state = PigeonState.WAVE, sizeDp = 96)
                    Spacer(Modifier.weight(1f))
                    androidx.compose.material3.Button(
                        onClick = onClick,
                        shape = RoundedCornerShape(50),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = palette.primary
                        ),
                        modifier = Modifier.height(ScholarDimens.touchTarget)
                    ) {
                        Text("+ Create Course", style = ScholarType.buttonLabel)
                    }
                }
            }
        }
    }
}

// ─── 9.3 Continue Learning ──────────────────────────────────────────────────

@Composable
private fun ContinueLearningCard(course: CourseEntity, onOpen: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    ScholarCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ScholarDimens.radiusCard))
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScholarDimens.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CourseThumb(color = accentFor(course.accentId), symbol = course.title.firstOrNull()?.uppercase() ?: "?")
            Spacer(Modifier.width(ScholarDimens.space3))
            Column(modifier = Modifier.weight(1f)) {
                Text(course.title, style = ScholarType.cardTitle, color = palette.onBackground)
                Text(
                    text = "${course.completedLessons}/${course.totalLessons} lessons · ${course.progressPercent}%",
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
                    color = palette.primary,
                    trackColor = palette.backgroundAlt
                )
            }
            Spacer(Modifier.width(ScholarDimens.space2))
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Continue ${course.title}",
                tint = palette.primary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

// ─── 9.4 My Courses row card ────────────────────────────────────────────────

@Composable
private fun CourseCard(course: CourseEntity, onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    val accent = accentFor(course.accentId)
    ScholarCard(
        modifier = Modifier
            .width(180.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(ScholarDimens.space3)) {
            CourseThumb(color = accent, symbol = course.title.firstOrNull()?.uppercase() ?: "?")
            Text(
                course.title,
                style = ScholarType.cardTitle,
                color = palette.onBackground,
                maxLines = 2,
                modifier = Modifier.padding(top = ScholarDimens.space2)
            )
            Text(
                "${course.completedLessons}/${course.totalLessons} lessons · ${course.progressPercent}%",
                style = ScholarType.caption,
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )
            LinearProgressIndicator(
                progress = { course.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ScholarDimens.space2)
                    .height(ScholarDimens.progressBarThin)
                    .clip(CircleShape),
                color = accent,
                trackColor = palette.backgroundAlt
            )
        }
    }
}

// ─── 9.5 Daily Quest ────────────────────────────────────────────────────────

@Composable
private fun DailyQuestCard(done: Boolean, progress: Int, goal: Int, onGo: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ScholarDimens.radiusCard),
        tint = palette.positive.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScholarDimens.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PigeonMascot(
                state = if (done) PigeonState.CELEBRATE else PigeonState.IDLE,
                sizeDp = 72
            )
            Spacer(Modifier.width(ScholarDimens.space3))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Daily Quest",
                    style = ScholarType.cardTitle,
                    fontWeight = FontWeight.Bold,
                    color = palette.onBackground
                )
                Text(
                    if (done) "Quest complete! See you tomorrow. 🎉"
                    else "Complete $goal lessons today · $progress/$goal",
                    style = ScholarType.bodySmall,
                    color = palette.textSecondary
                )
                LinearProgressIndicator(
                    progress = { progress.toFloat() / goal.coerceAtLeast(1) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ScholarDimens.space2)
                        .height(10.dp)
                        .clip(CircleShape),
                    color = palette.positive,
                    trackColor = Color.White.copy(alpha = 0.45f)
                )
            }
            if (!done) {
                Spacer(Modifier.width(ScholarDimens.space2))
                androidx.compose.material3.Button(
                    onClick = onGo,
                    shape = RoundedCornerShape(50),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    )
                ) {
                    Text("Let's go!", style = ScholarType.buttonLabel)
                }
            }
        }
    }
}

// ─── Section heading ────────────────────────────────────────────────────────

@Composable
private fun SectionHeading(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val palette = ScholarThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = ScholarType.sectionTitle,
            color = palette.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Text(
                text = action,
                style = ScholarType.metadata,
                color = palette.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                    .clickable(onClick = onAction)
                    .padding(ScholarDimens.space2)
            )
        }
    }
}

// ─── 9.6 Topic chips ────────────────────────────────────────────────────────

@Composable
private fun TopicChip(topic: String, accentIndex: Int) {
    val palette = ScholarThemeTokens.palette
    // Deterministic accent order (no hash collisions between neighbours).
    val accent = ACCENTS[accentIndex % ACCENTS.size]
    GlassSurface(
        shape = RoundedCornerShape(100.dp),
        tint = accent.copy(alpha = 0.14f)
    ) {
        Text(
            text = topic,
            style = ScholarType.metadata,
            color = palette.onBackground,
            modifier = Modifier.padding(
                horizontal = ScholarDimens.space4,
                vertical = ScholarDimens.space2
            )
        )
    }
}

// ─── 9.7 Sample topics ──────────────────────────────────────────────────────

@Composable
private fun SampleTopicRow(topic: String, onClick: () -> Unit) {
    val palette = ScholarThemeTokens.palette
    val hash = topic.hashCode()
    val accent = ACCENTS[Math.floorMod(hash, ACCENTS.size)]
    ScholarCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScholarDimens.space4, vertical = ScholarDimens.space3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(ScholarDimens.radiusSmall))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(topic.first().uppercase(), style = ScholarType.metadata, color = accent, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(ScholarDimens.space3))
            Text(
                topic,
                style = ScholarType.body,
                color = palette.onBackground,
                modifier = Modifier.weight(1f)
            )
            Text("+", style = ScholarType.sectionTitle, color = palette.textSecondary)
        }
    }
}

// ─── Shared bits ────────────────────────────────────────────────────────────

@Composable
private fun CourseThumb(color: Color, symbol: String) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(ScholarDimens.radiusCardLarge))
            .background(
                Brush.linearGradient(listOf(color.copy(alpha = 0.75f), color.copy(alpha = 0.45f)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, style = ScholarType.cardTitle, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

private val ACCENTS = listOf(
    Color(0xFF7C5CF6), // violet
    Color(0xFF2E9E63), // green
    Color(0xFFD99A2B), // amber
    Color(0xFF4C82F7), // blue
    Color(0xFFC65FF2), // magenta
    Color(0xFFE0564E), // coral
    Color(0xFF2E9B9B), // teal
    Color(0xFF8A6FD1), // lilac
    Color(0xFFE08A3C), // bronze
    Color(0xFFD96A8B)  // rose
)

private fun accentFor(id: String): Color = when (id) {
    "green" -> ACCENTS[1]
    "gold" -> ACCENTS[2]
    "blue" -> ACCENTS[3]
    "magenta" -> ACCENTS[4]
    "coral" -> ACCENTS[5]
    else -> ACCENTS[0]
}

private val TOPICS = listOf(
    "Science", "Technology", "Humanities", "Business", "Arts",
    "Health", "Languages", "Theology", "Mathematics", "Personal Development"
)

private val SAMPLE_TOPICS = listOf(
    "The Psychology of Habits",
    "Artificial Intelligence",
    "Stock Market Investing",
    "World History",
    "Personal Finance",
    "Quantum Physics",
    "Creative Writing",
    "Nutrition and Wellness",
    "Productivity Mastery",
    "Public Speaking",
    "Introduction to Theology",
    "Biblical Greek",
    "Game Theory",
    "Entrepreneurship",
    "Web Development",
    "Philosophy of Mind"
)
