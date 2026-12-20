package app.parforall.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.parforall.feature.courses.CourseDetailScreen
import app.parforall.feature.courses.CourseEditScreen
import app.parforall.feature.courses.CoursesScreen
import app.parforall.feature.home.HomeScreen
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.feature.round.RoundSetupScreen
import app.parforall.feature.round.RoundSummaryScreen
import app.parforall.feature.settings.SettingsScreen
import app.parforall.ui.components.ComingSoon

@Composable
fun ParForAllNavHost(nav: NavHostController, modifier: Modifier = Modifier) {
    NavHost(nav, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute> {
            HomeScreen(
                onStartRound = { nav.navigate(RoundSetupRoute()) },
                onResume = { nav.navigate(PlayRoundRoute(it)) },
            )
        }
        composable<RoundSetupRoute> { entry ->
            RoundSetupScreen(
                courseId = entry.toRoute<RoundSetupRoute>().courseId,
                onStarted = { id -> nav.navigate(PlayRoundRoute(id)) { popUpTo<HomeRoute>() } },
                onBack = { nav.popBackStack() },
                onAddCourse = { nav.navigate(CourseEditRoute()) },
            )
        }
        composable<PlayRoundRoute> { entry ->
            val id = entry.toRoute<PlayRoundRoute>().roundId
            PlayRoundScreen(
                roundId = id,
                onFinished = { nav.navigate(RoundSummaryRoute(id)) { popUpTo<HomeRoute>() } },
                onExit = { nav.popBackStack<HomeRoute>(inclusive = false) },
            )
        }
        composable<RoundSummaryRoute> { entry ->
            RoundSummaryScreen(roundId = entry.toRoute<RoundSummaryRoute>().roundId, onBack = { nav.popBackStack() })
        }
        composable<CoursesRoute> {
            CoursesScreen(
                onOpen = { nav.navigate(CourseDetailRoute(it)) },
                onAdd = { nav.navigate(CourseEditRoute()) },
            )
        }
        composable<CourseDetailRoute> { entry ->
            val id = entry.toRoute<CourseDetailRoute>().id
            CourseDetailScreen(
                courseId = id,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(CourseEditRoute(id)) },
                onPlay = { nav.navigate(RoundSetupRoute(id)) },
            )
        }
        composable<CourseEditRoute> { entry ->
            val id = entry.toRoute<CourseEditRoute>().id
            CourseEditScreen(
                courseId = id,
                onDone = { savedId ->
                    nav.popBackStack()
                    if (id == 0L) nav.navigate(CourseDetailRoute(savedId))
                },
                onBack = { nav.popBackStack() },
            )
        }
        composable<HistoryRoute> { ComingSoon("History") }
        composable<StatsRoute> { ComingSoon("Stats") }
        composable<SettingsRoute> { SettingsScreen() }
    }
}
