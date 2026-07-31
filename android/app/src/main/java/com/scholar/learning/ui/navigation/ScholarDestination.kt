package com.scholar.learning.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Five-destination nav (§8): Home · Courses · Create · AI Help · Profile */
enum class ScholarDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Home("home", "Home", Icons.Filled.Home),
    Courses("courses", "Courses", Icons.Filled.MenuBook),
    Create("create", "Create", Icons.Filled.Add),
    AiHelp("ai_help", "AI Help", Icons.Filled.AutoAwesome),
    Profile("profile", "Settings", Icons.Filled.Settings);

    companion object {
        val topLevel = entries.toList()
    }
}

object ScholarRoutes {
    const val HOME = "home"
    const val COURSES = "courses"
    const val CREATE = "create"

    const val COURSE = "course/{courseId}"
    const val LESSON = "lesson/{courseId}/{lessonId}"
    const val REVIEW = "review"

    fun course(courseId: Long) = "course/$courseId"
    fun lesson(courseId: Long, lessonId: Long) = "lesson/$courseId/$lessonId"
}
