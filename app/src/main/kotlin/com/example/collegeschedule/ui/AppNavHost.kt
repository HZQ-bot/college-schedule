package com.example.collegeschedule.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.collegeschedule.ui.events.EventEditScreen
import com.example.collegeschedule.ui.events.EventsScreen
import com.example.collegeschedule.ui.events.EventsViewModel
import com.example.collegeschedule.ui.importer.ImportScreen
import com.example.collegeschedule.ui.importer.ImportViewModel
import com.example.collegeschedule.ui.settings.SettingsScreen
import com.example.collegeschedule.ui.settings.SettingsViewModel
import com.example.collegeschedule.ui.timetable.CourseEditScreen
import com.example.collegeschedule.ui.timetable.TimetableScreen
import com.example.collegeschedule.ui.timetable.TimetableViewModel

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
  BottomTab("timetable", "课表", Icons.Default.CalendarMonth),
  BottomTab("events", "日程", Icons.Default.EventNote),
  BottomTab("settings", "设置", Icons.Default.Settings),
)

@Composable
fun AppNavHost(
  onDataChanged: () -> Unit = {},
  sharedText: String? = null,
  onConsumeSharedText: () -> Unit = {},
) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val showBottomBar = TABS.any { it.route == currentRoute }

  val timetableVm = appViewModel { c ->
    TimetableViewModel(c.courseDao, c.settingsRepository, onDataChanged)
  }
  val eventsVm = appViewModel { c ->
    EventsViewModel(c.eventDao, c.pendingScheduleDao, onDataChanged)
  }
  val settingsVm = appViewModel { c ->
    SettingsViewModel(c.settingsRepository, c.courseDao, onDataChanged)
  }

  LaunchedEffect(sharedText) {
    if (!sharedText.isNullOrBlank()) {
      navController.navigate("events") {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  Scaffold(
    bottomBar = {
      if (showBottomBar) {
        NavigationBar {
          TABS.forEach { tab ->
            NavigationBarItem(
              selected = currentRoute == tab.route,
              onClick = {
                navController.navigate(tab.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = { Icon(tab.icon, contentDescription = tab.label) },
              label = { Text(tab.label) },
            )
          }
        }
      }
    },
  ) { innerPadding ->
    NavHost(
      navController = navController,
      startDestination = "timetable",
      modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding()),
    ) {
      composable("timetable") {
        TimetableScreen(
          viewModel = timetableVm,
          onAddCourse = { day, period ->
            navController.navigate("course_edit/-1/$day/$period")
          },
          onEditCourse = { id ->
            navController.navigate("course_edit/$id/1/1")
          },
          onImportJwxt = {
            navController.navigate("import_jwxt")
          },
        )
      }
      composable("events") {
        EventsScreen(
          viewModel = eventsVm,
          onAddEvent = { navController.navigate("event_edit/-1") },
          onEditEvent = { id -> navController.navigate("event_edit/$id") },
          sharedText = sharedText,
          onConsumeSharedText = onConsumeSharedText,
        )
      }
      composable("settings") {
        SettingsScreen(viewModel = settingsVm)
      }
      composable(
        route = "course_edit/{courseId}/{day}/{period}",
        arguments = listOf(
          navArgument("courseId") { type = NavType.LongType },
          navArgument("day") { type = NavType.IntType },
          navArgument("period") { type = NavType.IntType },
        ),
      ) { entry ->
        val courseId = entry.arguments?.getLong("courseId")?.takeIf { it > 0L }
        val day = entry.arguments?.getInt("day") ?: 1
        val period = entry.arguments?.getInt("period") ?: 1
        CourseEditScreen(
          viewModel = timetableVm,
          courseId = courseId,
          defaultDay = day,
          defaultPeriod = period,
          onBack = { navController.popBackStack() },
        )
      }
      composable(
        route = "event_edit/{eventId}",
        arguments = listOf(navArgument("eventId") { type = NavType.LongType }),
      ) { entry ->
        val eventId = entry.arguments?.getLong("eventId")?.takeIf { it > 0L }
        EventEditScreen(
          viewModel = eventsVm,
          eventId = eventId,
          onBack = { navController.popBackStack() },
        )
      }
      composable("import_jwxt") {
        val importVm = appViewModel { c ->
          ImportViewModel(c.courseDao, c.settingsRepository, onDataChanged)
        }
        ImportScreen(
          viewModel = importVm,
          onBack = { navController.popBackStack() },
        )
      }
    }
  }
}
