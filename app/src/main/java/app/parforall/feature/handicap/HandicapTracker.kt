package app.parforall.feature.handicap

import app.parforall.data.db.PlayerEntity
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundStatus
import app.parforall.data.repo.PlayerRepository
import app.parforall.data.repo.RoundRepository
import app.parforall.domain.handicap.Handicap
import app.parforall.domain.handicap.HandicapResult
import app.parforall.domain.handicap.HandicapRound
import app.parforall.feature.games.myOwnBall
import app.parforall.feature.round.results
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** Your handicap: calculated from finished rounds that count, or the index you entered. */
data class MyHandicap(
    val result: HandicapResult,
    /** An index you entered yourself; it replaces the calculated one while set. */
    val manualIndex: Double?,
    /** Rounds by id, for listing differentials. */
    val rounds: Map<Long, RoundDetails>,
) {
    val index: Double? get() = manualIndex ?: result.index
}

class HandicapTracker(private val rounds: RoundRepository, private val players: PlayerRepository) {
    fun observe(): Flow<MyHandicap> = combine(rounds.observeFinished(), players.observeMe()) { list, me -> build(list, me) }

    suspend fun current(): MyHandicap = observe().first()

    suspend fun setManualIndex(index: Double?) {
        val me = players.me()
        players.save(me.copy(handicapIndex = index?.coerceIn(-10.0, Handicap.MAX_INDEX)))
    }

    companion object {
        fun build(list: List<RoundDetails>, me: PlayerEntity?): MyHandicap {
            val inputs = list.mapNotNull { it.toHandicapRound() }
            return MyHandicap(Handicap.calculate(inputs), me?.handicapIndex, list.associateBy { it.round.id })
        }

        /** The round as handicap input, or null if it doesn't count or lacks a rating and slope. */
        fun RoundDetails.toHandicapRound(): HandicapRound? {
            if (round.status != RoundStatus.FINISHED || !round.countsForHandicap || !myOwnBall()) return null
            val me = players.firstOrNull { it.player.isMe } ?: return null
            val rating = me.player.courseRating ?: return null
            val slope = me.player.slope ?: return null
            return HandicapRound(round.id, round.startedAt, results(me), rating, slope)
        }
    }
}
