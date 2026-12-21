package app.parforall.ui

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object CoursesRoute
@Serializable data object HistoryRoute
@Serializable data object StatsRoute
@Serializable data object SettingsRoute
@Serializable data class CourseDetailRoute(val id: Long)
@Serializable data class CourseEditRoute(val id: Long = 0)
@Serializable data class RoundSetupRoute(val courseId: Long = 0)
@Serializable data class PlayRoundRoute(val roundId: Long, val editing: Boolean = false, val startHole: Int = 0)
@Serializable data class RoundSummaryRoute(val roundId: Long)
@Serializable data class FindCourseRoute(val osmType: String = "", val osmId: Long = 0, val name: String = "")
@Serializable data class HoleMapRoute(val roundId: Long, val hole: Int)
@Serializable data object HandicapRoute
@Serializable data object MyBagRoute
@Serializable data object PlayersRoute
@Serializable data object AboutRoute
@Serializable data object PracticeRoute
@Serializable data class PracticeSessionRoute(val id: Long)
