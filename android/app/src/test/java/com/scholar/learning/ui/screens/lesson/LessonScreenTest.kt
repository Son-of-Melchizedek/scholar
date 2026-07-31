package com.scholar.learning.ui.screens.lesson

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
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
class LessonScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository
    private lateinit var prefs: ScholarPrefs
    private lateinit var server: MockWebServer
    private var courseId = 0L
    private var lessonId = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = MockWebServer()
        server.start()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
        prefs = ScholarPrefs(context)
        runBlocking {
            prefs.setProviderSettings("custom", server.url("/").toString(), "sk-test", "mock-model")
            courseId = db.courseDao().upsert(
                CourseEntity(title = "Game Theory", description = "d", topic = "t",
                    difficulty = Difficulty.MEDIUM, totalLessons = 2, completedLessons = 0)
            )
            db.lessonDao().insertAll(
                listOf(
                    LessonEntity(courseId = courseId, moduleIndex = 0, lessonIndex = 0,
                        title = "What Is a Game?", type = NodeType.LESSON, state = NodeState.CURRENT,
                        objective = "Define a strategic game.",
                        contentJson = """[{"kind":"explanation","text":"A game has players, actions, and payoffs."},
                            {"kind":"question","text":"Which is a Nash equilibrium?","options":["A","B","C"],"answer":"B","explanation":"B is the stable outcome."},
                            {"kind":"summary","text":"Games model strategic decisions."}]"""),
                    LessonEntity(courseId = courseId, moduleIndex = 0, lessonIndex = 1,
                        title = "Auctions", type = NodeType.LESSON, state = NodeState.LOCKED,
                        contentJson = "[]")
                )
            )
            lessonId = db.lessonDao().listForCourse(courseId)[0].id
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    @Test
    fun lessonShowsObjectiveBlocksAndQuizVerdict() {
        compose.setContent {
            TestTheme {
                val vm: LessonViewModel = viewModel(factory = LessonViewModel.factory(repo, courseId, lessonId))
                LessonScreen(vm, onBack = {}, onNext = {})
            }
        }
        compose.onNodeWithText("What Is a Game?").assertIsDisplayed()
        compose.onNodeWithText("Define a strategic game.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("A game has players, actions, and payoffs.").performScrollTo().assertIsDisplayed()

        // Answer correctly → optimal verdict shown.
        compose.onNodeWithText("Which is a Nash equilibrium?").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("B")[0].performClick()
        compose.onNodeWithText("✓ Correct — B is the stable outcome.", substring = true).assertIsDisplayed()
    }

    @Test
    fun completeLessonMarksDoneUnlocksNextAndUpdatesProgress() {
        var onNextCalled = false
        compose.setContent {
            TestTheme {
                val vm: LessonViewModel = viewModel(factory = LessonViewModel.factory(repo, courseId, lessonId))
                LessonScreen(vm, onBack = {}, onNext = { onNextCalled = true })
            }
        }
        // Item is lazy — scroll the list until the button is composed.
        compose.onNodeWithTag("lesson-scroll").performScrollToNode(hasText("Complete Lesson"))
        compose.onNodeWithText("Complete Lesson").performClick()

        // Pump paused main looper for the coroutine.
        val deadline = System.currentTimeMillis() + 5_000
        while (!onNextCalled && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        assert(onNextCalled) { "onNext was not called after completing the lesson" }

        runBlocking {
            assertEquals(NodeState.COMPLETED, db.lessonDao().getById(lessonId)!!.state)
            assertEquals(NodeState.CURRENT, db.lessonDao().listForCourse(courseId)[1].state) // next unlocked
            val course = db.courseDao().getById(courseId)!!
            assertEquals(1, course.completedLessons)
            assertEquals(50, course.progressPercent)
            assertEquals(10L, prefs.current().xp) // +10 XP for the lesson
        }
    }

    @Test
    fun aiActionReturnsAnswerFromProvider() {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"role":"assistant","content":"A Nash equilibrium is where no player can improve alone."}}]}"""))
        lateinit var vm: LessonViewModel
        compose.setContent {
            TestTheme {
                vm = viewModel(factory = LessonViewModel.factory(repo, courseId, lessonId))
                LessonScreen(vm, onBack = {}, onNext = {})
            }
        }
        compose.onNodeWithTag("lesson-scroll").performScrollToNode(hasText("Explain simply"))
        compose.onNodeWithText("Explain simply").performClick()

        // Collect the VM's aiAnswer via flow (test reads state directly).
        val deadline = System.currentTimeMillis() + 8_000
        var answer = ""
        while (answer.isEmpty() && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(50)
            answer = vm.state.value.aiAnswer ?: ""
        }
        assert(answer.contains("Nash equilibrium")) { "Expected AI answer, got: '$answer'" }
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
