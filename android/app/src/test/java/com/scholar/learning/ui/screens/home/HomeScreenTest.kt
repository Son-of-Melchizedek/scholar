package com.scholar.learning.ui.screens.home

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
class HomeScreenTest {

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
            prefs.setOnboardingDone()
            prefs.setProfileName("Scholar") // shared-DataStore hygiene: ProfileScreenTest writes "Timothy"
            db.courseDao().upsert(
                CourseEntity(
                    title = "Astrophysics Fundamentals",
                    description = "Stars and galaxies",
                    topic = "astrophysics",
                    difficulty = Difficulty.MEDIUM,
                    status = CourseStatus.IN_PROGRESS,
                    totalLessons = 24,
                    completedLessons = 16
                )
            )
        }
    }

    @Test
    fun homeShowsGreetingStreakHeroAndContinueCard() {
        compose.setContent {
            ScholarThemeForTest {
                val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repo, prefs))
                HomeScreen(vm, onCreateCourse = {}, onOpenCourse = {})
            }
        }

        compose.onNodeWithText("Hello, Scholar", substring = true).assertIsDisplayed()
        compose.onNodeWithText("What will you master today?", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Create a course", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Continue learning").assertIsDisplayed()
        compose.onNodeWithText("Astrophysics Fundamentals").assertIsDisplayed()
        compose.onNodeWithTag("home-scroll").performScrollToNode(hasText("Daily Quest"))
        compose.onNodeWithText("Daily Quest").assertIsDisplayed()
        compose.onNodeWithTag("home-scroll").performScrollToNode(hasText("Explore topics"))
        compose.onNodeWithText("Explore topics").assertIsDisplayed()
    }

    @Test
    fun homeShowsSampleTopics() {
        compose.setContent {
            ScholarThemeForTest {
                val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repo, prefs))
                HomeScreen(vm, onCreateCourse = {}, onOpenCourse = {})
            }
        }
        compose.onNodeWithTag("home-scroll").performScrollToNode(hasText("Popular sample topics"))
        compose.onNodeWithText("Popular sample topics").assertIsDisplayed()
        compose.onNodeWithTag("home-scroll").performScrollToNode(hasText("Introduction to Theology"))
        compose.onNodeWithText("Introduction to Theology").assertIsDisplayed()
    }
}

@androidx.compose.runtime.Composable
private fun ScholarThemeForTest(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides androidx.compose.ui.platform.LocalContext.current as androidx.lifecycle.LifecycleOwner
    ) {
        com.scholar.learning.ui.theme.ScholarTheme(darkMode = false, content = content)
    }
}
