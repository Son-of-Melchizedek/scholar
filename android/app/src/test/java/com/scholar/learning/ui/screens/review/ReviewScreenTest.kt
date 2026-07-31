package com.scholar.learning.ui.screens.review

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.model.ReviewItemEntity
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
class ReviewScreenTest {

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
            val courseId = db.courseDao().upsert(
                com.scholar.learning.data.model.CourseEntity(
                    title = "Physics", description = "d", topic = "physics",
                    difficulty = com.scholar.learning.data.model.Difficulty.MEDIUM,
                    totalLessons = 1, completedLessons = 0
                )
            )
            db.reviewDao().upsert(
                ReviewItemEntity(
                    courseId = courseId,
                    concept = "light speed",
                    question = "What is the light speed?",
                    answer = "299,792 km/s",
                    dueAt = System.currentTimeMillis() - 1000 // due now
                )
            )
            db.reviewDao().upsert(
                ReviewItemEntity(
                    courseId = courseId,
                    concept = "entropy",
                    question = "What is entropy?",
                    answer = "A measure of disorder",
                    dueAt = System.currentTimeMillis() - 1000
                )
            )
        }
    }

    @Test
    fun gradeAdvancesStateDirectly() {
        val vm = ReviewViewModel(repo)
        pumpLooper()
        assert(vm.state.value.current?.question == "What is the light speed?") { "load failed: ${vm.state.value.current}" }
        vm.reveal()
        vm.grade(2) // Good
        pumpLooper()
        assert(vm.state.value.current?.question == "What is entropy?") {
            "grade failed: idx=${vm.state.value.currentIndex} q=${vm.state.value.current?.question}"
        }
        vm.reveal()
        vm.grade(3) // Easy
        pumpLooper()
        assert(vm.state.value.done) { "done failed: idx=${vm.state.value.currentIndex}" }
    }

    @Test
    fun reviewFlowShowsRevealGradesAndCompletes() {
        lateinit var vm: ReviewViewModel
        compose.setContent {
            TestTheme {
                vm = viewModel(factory = ReviewViewModel.factory(repo))
                ReviewScreen(vm, onBack = {})
            }
        }
        pumpLooper()
        compose.waitForIdle()
        compose.onNodeWithText("Review · 1/2").assertIsDisplayed()
        compose.onNodeWithText("What is the light speed?").assertIsDisplayed()
        compose.onNodeWithText("Show Answer").performClick()
        compose.onNodeWithText("299,792 km/s").assertIsDisplayed()

        // Grade "Good" → next card. (Buttons sit below the test viewport; scroll first —
        // Robolectric silently drops touch events outside the window.)
        compose.onNodeWithText("Good").performScrollTo().performClick()
        pumpLooper()
        compose.waitForIdle()
        assert(vm.state.value.current?.question == "What is entropy?") {
            "Expected entropy card, got: ${vm.state.value.current?.question} (idx=${vm.state.value.currentIndex}, done=${vm.state.value.done})"
        }
        compose.onNodeWithText("What is entropy?").assertExists()
        compose.onNodeWithText("Show Answer").performClick()
        compose.onNodeWithText("A measure of disorder").performScrollTo().assertIsDisplayed()

        // Grade "Easy" → done screen.
        compose.onNodeWithText("Easy").performScrollTo().performClick()
        pumpLooper()
        compose.waitForIdle()
        assert(vm.state.value.done) { "Expected done=true, got ${vm.state.value.done}" }
        compose.onNodeWithText("Review complete!").assertIsDisplayed()
        compose.onNodeWithText("You reviewed 2 cards. Memory locked in.", substring = true).assertIsDisplayed()
    }

    @Test
    fun emptyQueueShowsCaughtUp() {
        // Delete both cards BEFORE the UI loads.
        runBlocking {
            db.reviewDao().due(System.currentTimeMillis()).forEach { db.reviewDao().delete(it) }
        }
        compose.setContent {
            TestTheme {
                val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.factory(repo))
                ReviewScreen(vm, onBack = {})
            }
        }
        pumpLooper()
        compose.onNodeWithText("All caught up!").assertIsDisplayed()
    }

    @Test
    fun gradingAgainReschedulesToDueNow() {
        compose.setContent {
            TestTheme {
                val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.factory(repo))
                ReviewScreen(vm, onBack = {})
            }
        }
        compose.onNodeWithText("Show Answer").performClick()
        compose.onNodeWithText("Again").performClick()

        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        runBlocking {
            val remaining = db.reviewDao().due(System.currentTimeMillis())
            // The "Again" card stays due now; the second card was never graded (still due).
            assertEquals(2, remaining.size)
        }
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

/** Pump Robolectric's paused main looper so VM coroutines progress, then recompose. */
private fun pumpLooper() {
    val deadline = System.currentTimeMillis() + 3_000
    while (System.currentTimeMillis() < deadline) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(20)
    }
}
