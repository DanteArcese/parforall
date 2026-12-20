package app.parforall.feature.round

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.parforall.AppContainer
import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.PlayerEntity
import app.parforall.data.db.RoundEntity
import app.parforall.data.db.RoundPlayerEntity
import app.parforall.data.db.TeeSetEntity
import app.parforall.domain.games.Game
import app.parforall.domain.games.GameCodec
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

/** A playing partner added to the round, with their tee (null = same as yours). */
data class Guest(val playerId: Long, val teeId: Long? = null)

data class RoundSetup(
    val courseId: Long = 0,
    val guests: List<Guest> = emptyList(),
    val teeId: Long? = null,
    val holes: HolesPlayed = HolesPlayed.ALL,
    val countsForHandicap: Boolean = true,
    /** Games, with players by position: 0 = you, then partners in the order added. */
    val games: List<Game> = emptyList(),
    val startedRoundId: Long? = null,
)

/** You play your own ball in every game chosen, so the round may count for handicap. */
val RoundSetup.ownBall: Boolean get() = GameCodec.ownBall(games, 0)
val RoundSetup.counts: Boolean get() = countsForHandicap && ownBall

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

    /** Saved players other than you. */
    val friends: StateFlow<List<PlayerEntity>> = c.players.observePlayers().map { list -> list.filter { !it.isMe } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectCourse(id: Long) = _setup.update {
        it.copy(courseId = id, teeId = null, holes = HolesPlayed.ALL, guests = it.guests.map { g -> g.copy(teeId = null) })
    }
    fun addGuest(playerId: Long) = _setup.update {
        if (it.guests.size >= MAX_GUESTS || it.guests.any { g -> g.playerId == playerId }) it
        else it.copy(guests = it.guests + Guest(playerId))
    }
    /** Removing a partner also drops games that were set up with sides or teams. */
    fun removeGuest(playerId: Long) = _setup.update {
        it.copy(
            guests = it.guests.filter { g -> g.playerId != playerId },
            games = it.games.filter { g -> g is Game.Stableford || g is Game.Skins },
        )
    }
    fun addGame(game: Game) = _setup.update { it.copy(games = it.games + game) }
    fun removeGame(index: Int) = _setup.update { it.copy(games = it.games.filterIndexed { i, _ -> i != index }) }
    fun setGuestTee(playerId: Long, teeId: Long) = _setup.update {
        it.copy(guests = it.guests.map { g -> if (g.playerId == playerId) g.copy(teeId = teeId) else g })
    }

    /** Saves a new friend and adds them to the round. */
    fun createGuest(name: String, index: Double?) {
        viewModelScope.launch {
            val id = c.players.save(PlayerEntity(name = name.trim(), handicapIndex = index))
            addGuest(id)
        }
    }
    fun selectTee(id: Long) = _setup.update { it.copy(teeId = id) }
    fun selectHoles(h: HolesPlayed) = _setup.update { it.copy(holes = h) }
    fun setCounts(v: Boolean) = _setup.update { it.copy(countsForHandicap = v) }

    fun start() {
        val d = course.value ?: return
        val s = _setup.value
        viewModelScope.launch {
            val me = c.players.me()
            val round = buildRound(d, s.holes, s.counts, s.games)
            val player = playerFor(d, s, c.handicap.current().index).copy(playerId = me.id, playerName = me.name)
            val byId = friends.value.associateBy { it.id }
            val others = s.guests.mapNotNull { g ->
                val f = byId[g.playerId] ?: return@mapNotNull null
                guestFor(d, s, g, f)
            }
            val id = c.rounds.start(round, listOf(player) + others)
            _setup.update { it.copy(startedRoundId = id) }
        }
    }

    companion object {
        const val MAX_GUESTS = 3

        /** A partner set up for this course and holes, on their tee (or yours), with their own index. */
        fun guestFor(d: CourseDetails, s: RoundSetup, g: Guest, f: PlayerEntity): RoundPlayerEntity {
            val tee = d.sortedTees.firstOrNull { it.id == g.teeId }
                ?: d.sortedTees.firstOrNull { it.id == s.teeId } ?: d.sortedTees.firstOrNull()
            val round = buildRound(d, s.holes, s.counts, s.games)
            val par = round.holeNumbers.sumOf { round.par(it) }
            return buildPlayer(
                f.id, f.name, isMe = false, tee = tee, holes = round.holesPlayed, courseHoles = d.course.holeCount,
                index = f.handicapIndex, par = par,
            )
        }

        /** "Me" as set up for this course, tee and holes, with the handicap for the round. */
        fun playerFor(d: CourseDetails, s: RoundSetup, index: Double?): RoundPlayerEntity {
            val tee = d.sortedTees.firstOrNull { it.id == s.teeId } ?: d.sortedTees.firstOrNull()
            val round = buildRound(d, s.holes, s.counts, s.games)
            val par = round.holeNumbers.sumOf { round.par(it) }
            return buildPlayer(
                null, "Me", isMe = true, tee = tee, holes = round.holesPlayed, courseHoles = d.course.holeCount,
                index = index, par = par,
            )
        }

        fun buildRound(d: CourseDetails, holes: HolesPlayed, counts: Boolean, games: List<Game> = emptyList()): RoundEntity {
            val sorted = d.sortedHoles
            val range = if (d.course.holeCount <= 9) HolesPlayed.ALL else holes
            val round = RoundEntity(
                courseId = d.course.id,
                courseName = d.course.name,
                courseHoleCount = d.course.holeCount,
                holesPlayed = range,
                pars = sorted.map { it.par },
                strokeIndexes = sorted.map { it.strokeIndex },
                countsForHandicap = counts && GameCodec.ownBall(games, 0),
                gamesJson = GameCodec.encode(games),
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
