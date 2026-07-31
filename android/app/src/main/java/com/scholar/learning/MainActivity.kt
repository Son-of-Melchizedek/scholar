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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.scholar.learning.ui.components.GlassBottomNav
import com.scholar.learning.ui.navigation.ScholarDestination
import com.scholar.learning.ui.navigation.ScholarRoutes
import com.scholar.learning.ui.screens.PlaceholderScreen
import com.scholar.learning.ui.theme.ScholarDimens
import com.scholar.learning.ui.theme.ScholarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScholarTheme(darkMode = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScholarApp()
                }
            }
        }
    }
}

@Composable
fun ScholarApp(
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
                PlaceholderScreen(title = "Home", subtitle = "Chunk 4 — greeting, hero, continue learning, daily quest")
            }
            composable(ScholarDestination.Courses.route) {
                PlaceholderScreen(title = "Courses", subtitle = "Chunk 5 — tabs, stats, course cards")
            }
            composable(ScholarDestination.Create.route) {
                PlaceholderScreen(title = "Create", subtitle = "Chunk 6 — guided 6-step course wizard")
            }
            composable(ScholarDestination.AiHelp.route) {
                PlaceholderScreen(title = "AI Help", subtitle = "Chunk 10 — learning assistant chat")
            }
            composable(ScholarDestination.Profile.route) {
                PlaceholderScreen(title = "Profile", subtitle = "Chunk 11 — themes, provider settings, mode")
            }
            composable(ScholarRoutes.COURSE) {
                PlaceholderScreen(title = "Course", subtitle = "Chunk 7 — overview hero + learning path")
            }
            composable(ScholarRoutes.LESSON) {
                PlaceholderScreen(title = "Lesson", subtitle = "Chunk 8 — lesson blocks + AI actions")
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
