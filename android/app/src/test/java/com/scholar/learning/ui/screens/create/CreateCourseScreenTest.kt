package com.scholar.learning.ui.screens.create

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertTrue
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
class CreateCourseScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository
    private lateinit var prefs: ScholarPrefs
    private lateinit var server: MockWebServer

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
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    private fun enqueueCourse() {
        val courseJson = """{"title":"Game Theory","description":"Strategy","difficulty":"intermediate",
            "estimatedMinutes":60,"modules":[{"title":"Foundations","lessons":[
            {"title":"What is a game?","type":"lesson","objective":"Define game","blocks":[{"kind":"explanation","text":"Games have players."}]}]}]}"""
        val escaped = Json { ignoreUnknownKeys = true }.encodeToString(courseJson)
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"role":"assistant","content":$escaped}}]}"""))
    }

    @Test
    fun fullWizardGeneratesCourseAndNavigates() {
        enqueueCourse()
        var generatedId: Long? = null
        compose.setContent {
            TestTheme {
                val vm: CreateCourseViewModel = viewModel(factory = CreateCourseViewModel.factory(repo))
                vm.stageDelayMs = 0
                CreateCourseScreen(vm, onGenerated = { generatedId = it })
            }
        }

        // Step 1: Topic
        compose.onNodeWithText("What do you want to master?").assertIsDisplayed()
        compose.onAllNodesWithText("e.g. Game theory for business negotiations")[0].performTextInput("Game Theory")
        compose.onNodeWithText("Continue").performScrollTo().performClick()

        // Step 2: Level
        compose.onNodeWithText("Complete beginner").performScrollTo().performClick()
        compose.onNodeWithText("Continue").performScrollTo().performClick()

        // Step 3: Goal
        compose.onNodeWithText("Apply it professionally").performScrollTo().performClick()
        compose.onNodeWithText("Continue").performScrollTo().performClick()

        // Step 4: Intensity
        compose.onNodeWithText("Practical sprint").performScrollTo().performClick()
        compose.onNodeWithText("Continue").performScrollTo().performClick()

        // Step 5: Commitment
        compose.onNodeWithText("10 minutes/day").performScrollTo().performClick()
        compose.onNodeWithText("Continue").performScrollTo().performClick()

        // Step 6: Style (multi-select)
        compose.onNodeWithText("Quizzes").performScrollTo().performClick()
        compose.onNodeWithText("Practical examples").performScrollTo().performClick()
        compose.onNodeWithText("Generate Course").performScrollTo().performClick()

        // Generation runs with staged labels; completion navigates via callback.
        // Pump Robolectric's paused main looper so coroutine resumptions run.
        val deadline = System.currentTimeMillis() + 15_000
        while (generatedId == null && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        assertTrue("Expected generated course id, got $generatedId", generatedId != null && generatedId!! > 0)
    }

    @Test
    fun cannotAdvanceWithoutTopic() {
        compose.setContent {
            TestTheme {
                val vm: CreateCourseViewModel = viewModel(factory = CreateCourseViewModel.factory(repo))
                CreateCourseScreen(vm, onGenerated = {})
            }
        }
        val continueBtn = compose.onNode(hasText("Continue") and androidx.compose.ui.test.hasClickAction())
        continueBtn.assertIsNotEnabled()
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
