package app.parforall.data.repo

import androidx.room.withTransaction
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundEntity
import app.parforall.data.db.RoundPlayerEntity
import app.parforall.data.db.RoundStatus
import app.parforall.data.db.ShotEntity
import kotlinx.coroutines.flow.Flow

class RoundRepository(private val db: ParForAllDatabase) {
    private val dao = db.rounds()

    fun observeRounds(): Flow<List<RoundEntity>> = dao.observeRounds()
    fun observeAllDetails(): Flow<List<RoundDetails>> = dao.observeAllDetails()
    fun observeFinished(): Flow<List<RoundDetails>> = dao.observeFinishedDetails()
    fun observeDetails(id: Long): Flow<RoundDetails?> = dao.observeDetails(id)
    fun observeInProgress(): Flow<RoundEntity?> = dao.observeInProgress()
    fun observeAllShots(): Flow<List<ShotEntity>> = dao.observeAllShots()
    suspend fun details(id: Long): RoundDetails? = dao.details(id)

    /** Creates a round with its players in one transaction and returns the round id. */
    suspend fun start(round: RoundEntity, players: List<RoundPlayerEntity>): Long = db.withTransaction {
        val id = dao.insertRound(round)
        players.forEachIndexed { i, p -> dao.insertRoundPlayer(p.copy(id = 0, roundId = id, position = i)) }
        id
    }

    suspend fun update(round: RoundEntity) = dao.updateRound(round)
    suspend fun updatePlayer(player: RoundPlayerEntity) = dao.updateRoundPlayer(player)

    suspend fun setCurrentHole(roundId: Long, hole: Int) {
        val round = dao.round(roundId) ?: return
        if (round.currentHole != hole) dao.updateRound(round.copy(currentHole = hole))
    }

    suspend fun setScore(score: HoleScoreEntity) = dao.upsertScore(score)
    suspend fun score(roundPlayerId: Long, hole: Int): HoleScoreEntity? = dao.score(roundPlayerId, hole)

    suspend fun finish(roundId: Long, now: Long = System.currentTimeMillis()) {
        val round = dao.round(roundId) ?: return
        dao.updateRound(round.copy(status = RoundStatus.FINISHED, finishedAt = round.finishedAt ?: now))
    }

    suspend fun delete(roundId: Long) = dao.deleteRound(roundId)

    suspend fun shots(roundPlayerId: Long, hole: Int): List<ShotEntity> = dao.shots(roundPlayerId, hole)
    suspend fun addShot(shot: ShotEntity): Long = dao.insertShot(shot)
    suspend fun updateShot(shot: ShotEntity) = dao.updateShot(shot)
    suspend fun deleteShot(shot: ShotEntity) = dao.deleteShot(shot)
}
