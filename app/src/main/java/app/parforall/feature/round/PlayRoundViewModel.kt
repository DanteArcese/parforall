package app.parforall.feature.round

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.parforall.AppContainer
import app.parforall.data.db.FairwayResult
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.RoundDetails
import app.parforall.domain.scoring.Scoring
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
class PlayRoundViewModel(val roundId: Long, private val c: AppContainer) : ViewModel() {
    val details: StateFlow<RoundDetails?> =
        c.rounds.observeDetails(roundId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Course holes and map shapes for GPS distances; null when the course was deleted. */
    val geo: StateFlow<CourseGeo?> = details.map { it?.round?.courseId }.distinctUntilChanged()
        .flatMapLatest { id ->
            if (id == null) flowOf(null)
            else combine(c.courses.observeDetails(id), c.courses.observeFeatures(id)) { d, f ->
                d?.let { CourseGeo(it.holes.associateBy { h -> h.number }, f) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val writes = Mutex()

    /** Read-modify-write of one score, serialized so quick taps never lose an update. */
    fun updateScore(roundPlayerId: Long, hole: Int, transform: (HoleScoreEntity) -> HoleScoreEntity) {
        viewModelScope.launch {
            writes.withLock {
                val current = c.rounds.score(roundPlayerId, hole) ?: HoleScoreEntity(roundPlayerId, hole)
                c.rounds.setScore(transform(current))
            }
        }
    }

    fun stepStrokes(rp: Long, hole: Int, par: Int, delta: Int) = updateScore(rp, hole) { s ->
        val strokes = Scoring.stepStrokes(s.strokes, par, delta)
        s.copy(strokes = strokes, putts = s.putts?.coerceAtMost(strokes))
    }

    /** A scramble team shares one score: step the first member's and copy it to everyone. */
    fun stepTeamStrokes(members: List<Long>, hole: Int, par: Int, delta: Int) {
        if (members.isEmpty()) return
        viewModelScope.launch {
            writes.withLock {
                val first = c.rounds.score(members.first(), hole)
                val strokes = Scoring.stepStrokes(first?.strokes, par, delta)
                members.forEach { rp ->
                    val cur = c.rounds.score(rp, hole) ?: HoleScoreEntity(rp, hole)
                    c.rounds.setScore(cur.copy(strokes = strokes, putts = cur.putts?.coerceAtMost(strokes)))
                }
            }
        }
    }

    fun clearStrokes(rp: Long, hole: Int) = updateScore(rp, hole) { it.copy(strokes = null, putts = null) }

    fun stepPutts(rp: Long, hole: Int, delta: Int) = updateScore(rp, hole) { s ->
        s.copy(putts = Scoring.stepPutts(s.putts, s.strokes, delta))
    }

    /**
     * Steps the first-putt distance through common values (feet). From empty, + starts at
     * 10 ft; − below the shortest value clears it.
     */
    fun stepFirstPutt(rp: Long, hole: Int, delta: Int) = updateScore(rp, hole) { s ->
        s.copy(firstPuttFeet = nextFirstPutt(s.firstPuttFeet, delta))
    }

    fun setFairway(rp: Long, hole: Int, f: FairwayResult?) = updateScore(rp, hole) { it.copy(fairway = f) }
    fun stepPenalties(rp: Long, hole: Int, delta: Int) = updateScore(rp, hole) { it.copy(penalties = (it.penalties + delta).coerceIn(0, 9)) }
    fun stepSand(rp: Long, hole: Int, delta: Int) = updateScore(rp, hole) { it.copy(sandShots = (it.sandShots + delta).coerceIn(0, 9)) }

    fun setCurrentHole(hole: Int) {
        viewModelScope.launch { c.rounds.setCurrentHole(roundId, hole) }
    }

    fun finish(then: () -> Unit) {
        viewModelScope.launch { c.rounds.finish(roundId); then() }
    }

    fun discard(then: () -> Unit) {
        viewModelScope.launch { c.rounds.delete(roundId); then() }
    }

    companion object {
        val FIRST_PUTT_FEET = listOf(2, 3, 4, 5, 6, 8, 10, 12, 15, 20, 25, 30, 40, 50, 60, 80)

        fun nextFirstPutt(current: Int?, delta: Int): Int? {
            if (current == null) return if (delta > 0) 10 else null
            val i = FIRST_PUTT_FEET.indexOfFirst { it >= current }.takeIf { it >= 0 } ?: FIRST_PUTT_FEET.lastIndex
            return FIRST_PUTT_FEET.getOrNull((i + delta).coerceAtMost(FIRST_PUTT_FEET.lastIndex))
        }
    }
}
