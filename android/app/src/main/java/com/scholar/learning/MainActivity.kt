package com.scholar.learning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.scholar.learning.ui.screens.PlaceholderScreen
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
import com.scholar.learning.ui.screens.review.ReviewScreen
import com.scholar.learning.ui.screens.review.ReviewViewModel
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = ScholarRepository(applicationContext)
        val prefs = ScholarPrefs(applicationContext)
        setContent {
            ScholarTheme(darkMode = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScholarApp(repository = repository, prefs = prefs)
                }
            }
        }
    }
}

@Composable
fun ScholarApp(
    repository: ScholarRepository,
    prefs: ScholarPrefs,
    navController: NavHostController = rememberNavController()
) {
    var darkMode by rememberSaveable { mutableStateOf(false) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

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
                PlaceholderScreen(title = "AI Help", subtitle = "Chunk 10 — learning assistant chat")
            }
            composable(ScholarDestination.Profile.route) {
                PlaceholderScreen(title = "Profile", subtitle = "Chunk 11 — themes, provider settings, mode")
            }
            composable(ScholarRoutes.REVIEW) {
                val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.factory(repository))
                ReviewScreen(viewModel = vm, onBack = { navController.popBackStack() })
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
