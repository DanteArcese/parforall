package app.parforall.feature.round

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.parforall.AppContainer
import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.RoundEntity
import app.parforall.data.db.RoundPlayerEntity
import app.parforall.data.db.TeeSetEntity
import app.parforall.domain.handicap.Strokes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoundSetup(
    val courseId: Long = 0,
    val teeId: Long? = null,
    val holes: HolesPlayed = HolesPlayed.ALL,
    val countsForHandicap: Boolean = true,
    val startedRoundId: Long? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RoundSetupViewModel(initialCourseId: Long, private val c: AppContainer) : ViewModel() {
    private val _setup = MutableStateFlow(RoundSetup(courseId = initialCourseId))
    val setup: StateFlow<RoundSetup> = _setup

    val courses: StateFlow<List<CourseEntity>> =
        c.courses.observeCourses().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val course: StateFlow<CourseDetails?> = _setup
        .flatMapLatest { s -> if (s.courseId == 0L) flowOf(null) else c.courses.observeDetails(s.courseId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Your current handicap index (calculated or entered), if any. */
    val index: StateFlow<Double?> = c.handicap.observe().map { it.index }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectCourse(id: Long) = _setup.update { it.copy(courseId = id, teeId = null, holes = HolesPlayed.ALL) }
    fun selectTee(id: Long) = _setup.update { it.copy(teeId = id) }
    fun selectHoles(h: HolesPlayed) = _setup.update { it.copy(holes = h) }
    fun setCounts(v: Boolean) = _setup.update { it.copy(countsForHandicap = v) }

    fun start() {
        val d = course.value ?: return
        val s = _setup.value
        viewModelScope.launch {
            val me = c.players.me()
            val round = buildRound(d, s.holes, s.countsForHandicap)
            val player = playerFor(d, s, c.handicap.current().index).copy(playerId = me.id, playerName = me.name)
            val id = c.rounds.start(round, listOf(player))
            _setup.update { it.copy(startedRoundId = id) }
        }
    }

    companion object {
        /** "Me" as set up for this course, tee and holes, with the handicap for the round. */
        fun playerFor(d: CourseDetails, s: RoundSetup, index: Double?): RoundPlayerEntity {
            val tee = d.sortedTees.firstOrNull { it.id == s.teeId } ?: d.sortedTees.firstOrNull()
            val round = buildRound(d, s.holes, s.countsForHandicap)
            val par = round.holeNumbers.sumOf { round.par(it) }
            return buildPlayer(
                null, "Me", isMe = true, tee = tee, holes = round.holesPlayed, courseHoles = d.course.holeCount,
                index = index, par = par,
            )
        }

        fun buildRound(d: CourseDetails, holes: HolesPlayed, counts: Boolean): RoundEntity {
            val sorted = d.sortedHoles
            val range = if (d.course.holeCount <= 9) HolesPlayed.ALL else holes
            val round = RoundEntity(
                courseId = d.course.id,
                courseName = d.course.name,
                courseHoleCount = d.course.holeCount,
                holesPlayed = range,
                pars = sorted.map { it.par },
                strokeIndexes = sorted.map { it.strokeIndex },
                countsForHandicap = counts,
            )
            return round.copy(currentHole = round.holeNumbers.first())
        }

        /**
         * Copies the tee's data into the round, using 9-hole ratings for 9-hole rounds, and
         * fixes the player's handicap for the round: index, course and playing handicap.
         */
        fun buildPlayer(
            playerId: Long?, name: String, isMe: Boolean, tee: TeeSetEntity?, holes: HolesPlayed, courseHoles: Int,
            index: Double? = null, par: Int? = null, allowance: Double = 1.0,
        ): RoundPlayerEntity {
            val (rating, slope) = teeRating(tee, holes, courseHoles)
            val nine = courseHoles <= 9 || holes != HolesPlayed.ALL
            val ch = if (index != null && par != null) {
                // Without a rating, treat the course as par with a standard slope.
                val r = rating ?: par.toDouble()
                val sl = slope ?: 113
                if (nine) Strokes.nineHoleCourseHandicap(index, sl, r, par) else Strokes.courseHandicap(index, sl, r, par)
            } else null
            return RoundPlayerEntity(
                roundId = 0, playerId = playerId, playerName = name, isMe = isMe,
                teeSetId = tee?.id, teeName = tee?.name.orEmpty(), teeColor = tee?.color ?: 0xFFFFFFFF,
                courseRating = rating, slope = slope, yardages = tee?.yardages.orEmpty(),
                handicapIndex = index, courseHandicap = ch,
                playingHandicap = ch?.let { Strokes.playingHandicap(it, allowance) },
            )
        }

        /**
         * Rating and slope for the holes played. For a nine played on an 18-hole course, the
         * nine's own rating is used when known; otherwise half the 18-hole rating with its slope.
         */
        fun teeRating(tee: TeeSetEntity?, holes: HolesPlayed, courseHoles: Int): Pair<Double?, Int?> {
            tee ?: return null to null
            if (courseHoles <= 9 || holes == HolesPlayed.ALL) return tee.courseRating to tee.slope
            val (r, s) = if (holes == HolesPlayed.FRONT_NINE) tee.frontRating to tee.frontSlope else tee.backRating to tee.backSlope
            val rating = r ?: tee.courseRating?.let { Math.round(it / 2 * 10) / 10.0 }
            return rating to (s ?: tee.slope)
        }
    }
}
