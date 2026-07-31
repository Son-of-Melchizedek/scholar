package com.scholar.learning.audit

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.ScholarAppTheme
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.ui.screens.aihelp.AiHelpScreen
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import com.scholar.learning.ui.screens.courses.CoursesScreen
import com.scholar.learning.ui.screens.courses.CoursesViewModel
import com.scholar.learning.ui.screens.create.CreateCourseScreen
import com.scholar.learning.ui.screens.create.CreateCourseViewModel
import com.scholar.learning.ui.screens.home.HomeScreen
import com.scholar.learning.ui.screens.home.HomeViewModel
import com.scholar.learning.ui.screens.profile.ProfileScreen
import com.scholar.learning.ui.screens.profile.ProfileViewModel
import java.io.File
import java.io.FileOutputStream
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders REAL screens (real theme, real ViewModels, real DB) to PNGs for
 * visual QA. Output: /tmp/screen-preview/ (png files). No assertions.
 * Uses view.draw() software rendering (captureToImage hangs in Robolectric).
 * One test per screen: setContent is once-per-test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class ScreenPreviewRendererTest {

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
    }

    private fun pump(ms: Long = 2_500) {
        val deadline = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun capture(name: String) {
        val dir = File("/tmp/screen-preview").apply { mkdirs() }
        val activity = compose.activity
        val decor = activity.window.decorView
        val w = decor.width
        val h = decor.height
        if (w <= 0 || h <= 0) {
            println("CAPTURE $name: skipped, decor not measured ($w x $h)")
            return
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        decor.draw(canvas)
        val out = File(dir, "$name.png")
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("CAPTURE $name: ${w}x${h} -> $out")
    }

    @Test
    fun renderHome() {
        compose.setContent {
            ScholarAppTheme(prefsSnapshot = null) {
                HomeScreen(viewModel = HomeViewModel(repo, prefs), onCreateCourse = {}, onOpenCourse = {})
            }
        }
        pump()
        capture("home")
    }

    @Test
    fun renderCourses() {
        compose.setContent {
            ScholarAppTheme(prefsSnapshot = null) {
                CoursesScreen(viewModel = CoursesViewModel(repo, prefs), onOpenCourse = {})
            }
        }
        pump()
        capture("courses")
    }

    @Test
    fun renderCreate() {
        compose.setContent {
            ScholarAppTheme(prefsSnapshot = null) {
                CreateCourseScreen(viewModel = CreateCourseViewModel(repo), onGenerated = {}, onOpenSettings = {})
            }
        }
        pump()
        capture("create")
    }

    @Test
    fun renderAiHelp() {
        compose.setContent {
            ScholarAppTheme(prefsSnapshot = null) {
                AiHelpScreen(viewModel = AiHelpViewModel(repo), reducedMotion = true)
            }
        }
        pump()
        capture("aihelp")
    }

    @Test
    fun renderProfile() {
        compose.setContent {
            ScholarAppTheme(prefsSnapshot = null) {
                ProfileScreen(viewModel = ProfileViewModel(prefs))
            }
        }
        pump()
        capture("profile")
    }
}
