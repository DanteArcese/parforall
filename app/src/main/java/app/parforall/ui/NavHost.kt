package app.parforall.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import app.parforall.feature.practice.PracticeCard
import app.parforall.feature.practice.PracticeScreen
import app.parforall.feature.practice.PracticeSessionScreen
import androidx.navigation.toRoute
import app.parforall.feature.about.AboutScreen
import app.parforall.feature.courses.CourseDetailScreen
import app.parforall.feature.courses.CourseEditScreen
import app.parforall.feature.courses.CoursesScreen
import app.parforall.data.db.RoundStatus
import app.parforall.feature.history.HistoryScreen
import app.parforall.feature.history.LastRoundCard
import app.parforall.feature.history.RoundActions
import app.parforall.feature.findcourse.FindCourseScreen
import app.parforall.feature.home.HomeScreen
import app.parforall.feature.shots.MyBagScreen
import app.parforall.feature.players.PlayersScreen
import app.parforall.feature.sg.RoundSgCard
import app.parforall.feature.stats.StatsScreen
import app.parforall.feature.handicap.HandicapCard
import app.parforall.feature.handicap.HandicapScreen
import app.parforall.feature.handicap.RoundHandicapPanel
import app.parforall.feature.map.HoleMapScreen
import app.parforall.domain.osm.CourseSearchResult
import app.parforall.data.db.CourseSource
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.feature.round.RoundSetupScreen
import app.parforall.feature.round.RoundSummaryScreen
import app.parforall.feature.settings.SettingsScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Saved-state key: the hole the hole map was left on. */
private const val MAP_HOLE = "mapHole"

@Composable
fun ParForAllNavHost(nav: NavHostController, modifier: Modifier = Modifier) {
    NavHost(nav, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute> {
            HomeScreen(
                onStartRound = { nav.navigate(RoundSetupRoute()) },
                onResume = { nav.navigate(PlayRoundRoute(it)) },
                cards = {
                    HandicapCard(onOpen = { nav.navigate(HandicapRoute) })
                    PracticeCard(onOpen = { nav.navigate(PracticeRoute) }, onContinue = { nav.navigate(PracticeSessionRoute(it)) })
                    LastRoundCard(onOpen = { nav.navigate(RoundSummaryRoute(it)) })
                },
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
            val route = entry.toRoute<PlayRoundRoute>()
            val id = route.roundId
            PlayRoundScreen(
                roundId = id,
                onFinished = { nav.navigate(RoundSummaryRoute(id)) { popUpTo<HomeRoute>() } },
                onExit = { if (route.editing) nav.popBackStack() else nav.popBackStack<HomeRoute>(inclusive = false) },
                editing = route.editing,
                startHole = route.startHole.takeIf { it > 0 },
                onOpenMap = { hole -> nav.navigate(HoleMapRoute(id, hole)) },
                // The hole the map was left on, so scoring follows holes changed on the map.
                returnHole = entry.savedStateHandle.getStateFlow(MAP_HOLE, 0).collectAsStateWithLifecycle().value.takeIf { it > 0 },
                onReturnHoleShown = { entry.savedStateHandle[MAP_HOLE] = 0 },
            )
        }
        composable<HoleMapRoute> { entry ->
            val r = entry.toRoute<HoleMapRoute>()
            HoleMapScreen(roundId = r.roundId, startHole = r.hole, onBack = { hole ->
                nav.previousBackStackEntry?.savedStateHandle?.set(MAP_HOLE, hole)
                nav.popBackStack()
            })
        }
        composable<HandicapRoute> {
            HandicapScreen(onBack = { nav.popBackStack() }, onOpenRound = { nav.navigate(RoundSummaryRoute(it)) })
        }
        composable<RoundSummaryRoute> { entry ->
            val id = entry.toRoute<RoundSummaryRoute>().roundId
            RoundSummaryScreen(
                roundId = id,
                onBack = { nav.popBackStack() },
                actions = { d ->
                    RoundActions(d, onEdit = { nav.navigate(PlayRoundRoute(id, editing = true)) }, onDeleted = { nav.popBackStack() })
                },
                onHoleClick = { hole -> nav.navigate(PlayRoundRoute(id, editing = true, startHole = hole)) },
                extraContent = { d ->
                    RoundHandicapPanel(d)
                    RoundSgCard(d)
                },
            )
        }
        composable<CoursesRoute> {
            CoursesScreen(
                onOpen = { nav.navigate(CourseDetailRoute(it)) },
                onAdd = { nav.navigate(CourseEditRoute()) },
                onFindOnline = { nav.navigate(FindCourseRoute()) },
            )
        }
        composable<CourseDetailRoute> { entry ->
            val id = entry.toRoute<CourseDetailRoute>().id
            CourseDetailScreen(
                courseId = id,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(CourseEditRoute(id)) },
                onPlay = { nav.navigate(RoundSetupRoute(id)) },
                extraActions = { d ->
                    val type = d.course.osmType
                    val osmId = d.course.osmId
                    if (d.course.source == CourseSource.OSM && type != null && osmId != null) {
                        OutlinedButton(
                            onClick = { nav.navigate(FindCourseRoute(type, osmId, d.course.name)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Update from OpenStreetMap") }
                    }
                },
            )
        }
        composable<FindCourseRoute> { entry ->
            val r = entry.toRoute<FindCourseRoute>()
            FindCourseScreen(
                onSaved = { id ->
                    nav.popBackStack()
                    if (r.osmId == 0L) nav.navigate(CourseDetailRoute(id))
                },
                onBack = { nav.popBackStack() },
                redownload = if (r.osmId != 0L) CourseSearchResult(r.osmType, r.osmId, r.name, "", null) else null,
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
        composable<HistoryRoute> {
            HistoryScreen(onOpen = { d ->
                if (d.round.status == RoundStatus.IN_PROGRESS) nav.navigate(PlayRoundRoute(d.round.id))
                else nav.navigate(RoundSummaryRoute(d.round.id))
            })
        }
        composable<StatsRoute> { StatsScreen(onOpenBag = { nav.navigate(MyBagRoute) }) }
        composable<SettingsRoute> {
            SettingsScreen(
                onOpenBag = { nav.navigate(MyBagRoute) },
                onOpenPlayers = { nav.navigate(PlayersRoute) },
                onOpenAbout = { nav.navigate(AboutRoute) },
            )
        }
        composable<PlayersRoute> { PlayersScreen(onBack = { nav.popBackStack() }) }
        composable<MyBagRoute> { MyBagScreen(onBack = { nav.popBackStack() }) }
        composable<AboutRoute> { AboutScreen(onBack = { nav.popBackStack() }) }
        composable<PracticeRoute> {
            PracticeScreen(onOpenSession = { nav.navigate(PracticeSessionRoute(it)) }, onBack = { nav.popBackStack() })
        }
        composable<PracticeSessionRoute> { entry ->
            PracticeSessionScreen(entry.toRoute<PracticeSessionRoute>().id, onBack = { nav.popBackStack() })
        }
    }
}
