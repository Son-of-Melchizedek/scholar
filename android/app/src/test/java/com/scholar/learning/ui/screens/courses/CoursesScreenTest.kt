package com.scholar.learning.ui.screens.courses

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.CourseStatus
import com.scholar.learning.data.model.Difficulty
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
class CoursesScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository
    private lateinit var prefs: ScholarPrefs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
        prefs = ScholarPrefs(context)
        runBlocking {
            db.courseDao().upsert(
                CourseEntity(
                    title = "Astrophysics Fundamentals", description = "d", topic = "t",
                    difficulty = Difficulty.MEDIUM, status = CourseStatus.IN_PROGRESS,
                    totalLessons = 24, completedLessons = 16, accentId = "violet"
                )
            )
            db.courseDao().upsert(
                CourseEntity(
                    title = "Philosophy of Morality", description = "d", topic = "t",
                    difficulty = Difficulty.HARD, status = CourseStatus.IN_PROGRESS,
                    totalLessons = 18, completedLessons = 13, accentId = "gold"
                )
            )
            db.courseDao().upsert(
                CourseEntity(
                    title = "Introduction to Psychology", description = "d", topic = "t",
                    difficulty = Difficulty.EASY, status = CourseStatus.COMPLETED,
                    totalLessons = 10, completedLessons = 10, accentId = "green"
                )
            )
        }
    }

    @Test
    fun coursesShowsStatsAndAllCourses() {
        compose.setContent {
            TestTheme {
                val vm: CoursesViewModel = viewModel(factory = CoursesViewModel.factory(repo, prefs))
                CoursesScreen(vm, onOpenCourse = {})
            }
        }
        compose.onNodeWithText("My Courses").assertIsDisplayed()
        compose.onNodeWithText("3").assertExists() // total stat (exact text)
        compose.onNodeWithText("Astrophysics Fundamentals").assertIsDisplayed()
        compose.onNodeWithText("Philosophy of Morality").assertIsDisplayed()
        compose.onNodeWithTag("courses-scroll")
            .performScrollToNode(androidx.compose.ui.test.hasText("Introduction to Psychology"))
        compose.onNodeWithText("Introduction to Psychology").assertIsDisplayed()
    }

    @Test
    fun completedTabFiltersToCompletedOnly() {
        compose.setContent {
            TestTheme {
                val vm: CoursesViewModel = viewModel(factory = CoursesViewModel.factory(repo, prefs))
                CoursesScreen(vm, onOpenCourse = {})
            }
        }
        // First "Completed" node in composition = the tab (stat card + row captions follow).
        compose.onAllNodesWithText("Completed")[0].performClick()
        compose.onNodeWithText("Introduction to Psychology").assertIsDisplayed()
        compose.onNodeWithText("Astrophysics Fundamentals").assertDoesNotExist()
    }

    @Test
    fun inProgressTabShowsOnlyInProgress() {
        compose.setContent {
            TestTheme {
                val vm: CoursesViewModel = viewModel(factory = CoursesViewModel.factory(repo, prefs))
                CoursesScreen(vm, onOpenCourse = {})
            }
        }
        // First "In Progress" node = the tab (stat card follows).
        compose.onAllNodesWithText("In Progress")[0].performClick()
        compose.onNodeWithText("Astrophysics Fundamentals").assertIsDisplayed()
        compose.onNodeWithText("Introduction to Psychology").assertDoesNotExist()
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
