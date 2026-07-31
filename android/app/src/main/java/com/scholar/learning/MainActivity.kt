package com.scholar.learning

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.ui.components.GlassBottomNav
import com.scholar.learning.ui.navigation.ScholarDestination
import com.scholar.learning.ui.navigation.ScholarRoutes
import com.scholar.learning.ui.screens.aihelp.AiHelpScreen
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import com.scholar.learning.ui.screens.course.CourseDetailScreen
import com.scholar.learning.ui.screens.course.CourseDetailViewModel
import com.scholar.learning.ui.screens.courses.CoursesScreen
import com.scholar.learning.ui.screens.courses.CoursesViewModel
import com.scholar.learning.ui.screens.create.CreateCourseScreen
import com.scholar.learning.ui.screens.create.CreateCourseViewModel
import com.scholar.learning.ui.screens.home.HomeScreen
import com.scholar.learning.ui.screens.home.HomeViewModel
import com.scholar.learning.ui.screens.lesson.LessonScreen
import com.scholar.learning.ui.screens.lesson.LessonViewModel
import com.scholar.learning.ui.screens.profile.ProfileScreen
import com.scholar.learning.ui.screens.profile.ProfileViewModel
import com.scholar.learning.ui.screens.review.ReviewScreen
import com.scholar.learning.ui.screens.review.ReviewViewModel
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarTheme
import com.scholar.learning.ui.theme.atmosphereFor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Debug-only: catch crashes and show the stack trace on screen (no adb needed).
        // Skipped under Robolectric: the handler would killProcess the test JVM.
        val isDebuggable = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val underRobolectric = Build.FINGERPRINT.startsWith("robolectric")
        if (isDebuggable && !underRobolectric) {
            Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
                try {
                    openFileOutput("crash.txt", MODE_PRIVATE).use {
                        it.write(android.util.Log.getStackTraceString(throwable).toByteArray())
                    }
                } catch (_: Exception) {
                }
                try {
                    runOnUiThread { CrashDisplayActivity.show(this) }
                } catch (_: Exception) {
                }
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
        enableEdgeToEdge()
        val repository = ScholarRepository(applicationContext)
        val prefs = ScholarPrefs(applicationContext)
        setContent {
            // Explicitly provide the lifecycle owner: activity-compose <1.9.1 only
            // provides the legacy ui.platform local, and collectAsStateWithLifecycle
            // reads the lifecycle.compose one — a real-device crash that Robolectric
            // tests masked (they provided the local manually in their test themes).
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.lifecycle.compose.LocalLifecycleOwner provides this
            ) {
                ScholarApp(repository = repository, prefs = prefs)
            }
        }
    }
}

/** Map the persisted dark-mode pref ("system"|"light"|"dark") to a boolean. */
internal fun resolveDarkMode(mode: String?, systemDefault: Boolean): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> systemDefault // "system" or unset
}

/**
 * App-wide theme wrapper: derives dark mode, atmosphere, and reduced motion from
 * the prefs snapshot and applies them via ScholarTheme. Extracted so tests can
 * assert the actual palette application (not just the derivation).
 */
@Composable
internal fun ScholarAppTheme(
    prefsSnapshot: ScholarPrefs.PrefsSnapshot?,
    content: @Composable () -> Unit
) {
    val darkMode = resolveDarkMode(prefsSnapshot?.darkMode, isSystemInDarkTheme())
    val atmosphere = atmosphereFor(prefsSnapshot?.theme ?: "aurora")
    val reducedMotion = prefsSnapshot?.reducedMotion == true
    ScholarTheme(darkMode = darkMode, atmosphere = atmosphere, reducedMotion = reducedMotion) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            content()
        }
    }
}

@Composable
fun ScholarApp(
    repository: ScholarRepository,
    prefs: ScholarPrefs,
    navController: NavHostController = rememberNavController()
) {
    val prefsSnapshot by prefs.snapshot.collectAsStateWithLifecycle(initialValue = null)
    val reducedMotion = prefsSnapshot?.reducedMotion == true
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    ScholarAppTheme(prefsSnapshot = prefsSnapshot) {
        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ScholarDestination.Home.route,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(ScholarDestination.Home.route) {
                val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository, prefs))
                HomeScreen(
                    viewModel = vm,
                    onCreateCourse = { navController.navigate(ScholarRoutes.CREATE) },
                    onOpenCourse = { id -> navController.navigate(ScholarRoutes.course(id)) }
                )
            }
            composable(ScholarDestination.Courses.route) {
                val vm: CoursesViewModel = viewModel(factory = CoursesViewModel.factory(repository, prefs))
                CoursesScreen(
                    viewModel = vm,
                    onOpenCourse = { id -> navController.navigate(ScholarRoutes.course(id)) }
                )
            }
            composable(ScholarDestination.Create.route) {
                val vm: CreateCourseViewModel = viewModel(factory = CreateCourseViewModel.factory(repository))
                CreateCourseScreen(
                    viewModel = vm,
                    onGenerated = { id -> navController.navigate(ScholarRoutes.course(id)) }
                )
            }
            composable(ScholarDestination.AiHelp.route) {
                val vm: AiHelpViewModel = viewModel(factory = AiHelpViewModel.factory(repository))
                AiHelpScreen(viewModel = vm, reducedMotion = reducedMotion)
            }
            composable(ScholarDestination.Profile.route) {
                val vm: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(prefs))
                ProfileScreen(viewModel = vm)
            }
            composable(ScholarRoutes.REVIEW) {
                val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.factory(repository))
                ReviewScreen(viewModel = vm, onBack = { navController.popBackStack() }, reducedMotion = reducedMotion)
            }
            composable(
                route = ScholarRoutes.COURSE,
                arguments = listOf(androidx.navigation.navArgument("courseId") { type = androidx.navigation.NavType.LongType })
            ) { entry ->
                val courseId = entry.arguments?.getLong("courseId") ?: 0L
                val vm: CourseDetailViewModel = viewModel(factory = CourseDetailViewModel.factory(repository, courseId))
                CourseDetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { cid, lid -> navController.navigate(ScholarRoutes.lesson(cid, lid)) }
                )
            }
            composable(
                route = ScholarRoutes.LESSON,
                arguments = listOf(
                    androidx.navigation.navArgument("courseId") { type = androidx.navigation.NavType.LongType },
                    androidx.navigation.navArgument("lessonId") { type = androidx.navigation.NavType.LongType }
                )
            ) { entry ->
                val courseId = entry.arguments?.getLong("courseId") ?: 0L
                val lessonId = entry.arguments?.getLong("lessonId") ?: 0L
                val vm: LessonViewModel = viewModel(factory = LessonViewModel.factory(repository, courseId, lessonId))
                LessonScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onNext = {
                        navController.popBackStack(ScholarRoutes.course(courseId), inclusive = false)
                    }
                )
            }
        }

        // Floating glass bottom nav — hidden on detail routes
        if (currentRoute in ScholarDestination.topLevel.map { it.route }) {
            GlassBottomNav(
                currentRoute = currentRoute,
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = ScholarDimens.space2)
            )
            }
        }
    }
}
