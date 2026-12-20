package app.parforall.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import app.parforall.feature.home.HomeScreen
import app.parforall.feature.settings.SettingsScreen
import app.parforall.ui.components.ComingSoon

@Composable
fun ParForAllNavHost(nav: NavHostController, modifier: Modifier = Modifier) {
    NavHost(nav, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute> { HomeScreen() }
        composable<CoursesRoute> { ComingSoon("Courses") }
        composable<HistoryRoute> { ComingSoon("History") }
        composable<StatsRoute> { ComingSoon("Stats") }
        composable<SettingsRoute> { SettingsScreen() }
    }
}
