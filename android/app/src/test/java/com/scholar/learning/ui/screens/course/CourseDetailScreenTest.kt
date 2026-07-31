package com.scholar.learning.ui.screens.course

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.Difficulty
import com.scholar.learning.data.model.LessonEntity
import com.scholar.learning.data.model.NodeState
import com.scholar.learning.data.model.NodeType
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CourseDetailScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository
    private lateinit var prefs: ScholarPrefs
    private var courseId = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
        prefs = ScholarPrefs(context)
        runBlocking {
            courseId = db.courseDao().upsert(
                CourseEntity(
                    title = "Astrophysics Fundamentals",
                    description = "Life cycle of stars, galaxies, gravity.",
                    topic = "astro", difficulty = Difficulty.MEDIUM,
                    totalLessons = 3, completedLessons = 1, accentId = "violet"
                )
            )
            db.lessonDao().insertAll(
                listOf(
                    LessonEntity(courseId = courseId, moduleIndex = 0, lessonIndex = 0,
                        title = "What Is Astrophysics?", type = NodeType.LESSON, state = NodeState.COMPLETED,
                        contentJson = "[]"),
                    LessonEntity(courseId = courseId, moduleIndex = 0, lessonIndex = 1,
                        title = "Scale of the Universe", type = NodeType.LESSON, state = NodeState.CURRENT,
                        contentJson = "[]"),
                    LessonEntity(courseId = courseId, moduleIndex = 1, lessonIndex = 0,
                        title = "Birth of a Star", type = NodeType.QUIZ, state = NodeState.LOCKED,
                        contentJson = "[]")
                )
            )
        }
    }

    @Test
    fun courseShowsHeroModulesAndNodes() {
        compose.setContent {
            TestTheme {
                val vm: CourseDetailViewModel = viewModel(factory = CourseDetailViewModel.factory(repo, courseId))
                CourseDetailScreen(vm, onBack = {}, onOpenLesson = { _, _ -> })
            }
        }
        compose.onAllNodesWithText("Astrophysics Fundamentals")[0].assertIsDisplayed()
        compose.onNodeWithText("Life cycle of stars, galaxies, gravity.").assertIsDisplayed()
        compose.onNodeWithText("Module 1").assertIsDisplayed()
        compose.onNodeWithText("What Is Astrophysics?").assertIsDisplayed()
        compose.onNodeWithText("Scale of the Universe").assertIsDisplayed()
        compose.onNodeWithTag("course-scroll")
            .performScrollToNode(hasText("Module 2"))
        compose.onNodeWithText("Birth of a Star").assertIsDisplayed()
        compose.onNodeWithText("Quiz").assertIsDisplayed()
    }

    @Test
    fun lockedLessonShowsTypeLabelWithoutStart() {
        compose.setContent {
            TestTheme {
                val vm: CourseDetailViewModel = viewModel(factory = CourseDetailViewModel.factory(repo, courseId))
                CourseDetailScreen(vm, onBack = {}, onOpenLesson = { _, _ -> })
            }
        }
        compose.onNodeWithTag("course-scroll").performScrollToNode(hasText("Birth of a Star"))
        // Locked node renders its type label but no "Start" affordance of its own.
        compose.onNodeWithText("Quiz").assertIsDisplayed()
        // Current node (Scale of the Universe) is the one carrying "Start".
        compose.onNodeWithTag("course-scroll").performScrollToNode(hasText("Scale of the Universe"))
        compose.onNodeWithText("Start").assertIsDisplayed()
    }
}

@androidx.compose.runtime.Composable
private fun TestTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides androidx.compose.ui.platform.LocalContext.current as androidx.lifecycle.LifecycleOwner
    ) {
        com.scholar.learning.ui.theme.ScholarTheme(darkMode = false, content = content)
    }
}
