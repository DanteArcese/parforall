package app.parforall.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.parforall.AppContainer
import app.parforall.data.settings.UserSettings
import app.parforall.feature.onboarding.Onboarding
import app.parforall.feature.onboarding.OnboardingScreen
import app.parforall.ui.theme.ParForAllTheme
import kotlin.reflect.KClass

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("No AppContainer") }

private data class Tab(val route: Any, val routeClass: KClass<*>, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, HomeRoute::class, "Play", Icons.Filled.Home),
    Tab(CoursesRoute, CoursesRoute::class, "Courses", Icons.Filled.GolfCourse),
    Tab(HistoryRoute, HistoryRoute::class, "History", Icons.AutoMirrored.Filled.List),
    Tab(StatsRoute, StatsRoute::class, "Stats", Icons.Filled.BarChart),
    Tab(SettingsRoute, SettingsRoute::class, "Settings", Icons.Filled.Settings),
)

@Composable
fun ParForAllRoot(container: AppContainer) {
    val loaded by container.settings.settings.collectAsStateWithLifecycle(null)
    val settings = loaded ?: UserSettings()
    CompositionLocalProvider(LocalAppContainer provides container) {
        ParForAllTheme(mode = settings.theme, highContrast = settings.highContrast) {
            if (loaded == null) return@ParForAllTheme
            if (!settings.onboardingDone) {
                LaunchedEffect(Unit) { if (Onboarding.alreadyInUse(container)) container.settings.setOnboardingDone(true) }
                OnboardingScreen()
                return@ParForAllTheme
            }
            val nav = rememberNavController()
            val backStack by nav.currentBackStackEntryAsState()
            val destination = backStack?.destination
            val showBar = tabs.any { tab -> destination?.hasRoute(tab.routeClass) == true }
            Scaffold(
                bottomBar = {
                    if (showBar) {
                        NavigationBar {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = destination?.hasRoute(tab.routeClass) == true,
                                    onClick = {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = null) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                ParForAllNavHost(nav, Modifier.padding(padding))
            }
        }
    }
}
