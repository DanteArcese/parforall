package app.parforall.data.repo

import androidx.room.withTransaction
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.db.PracticeSessionDetails
import app.parforall.data.db.PracticeSessionEntity
import app.parforall.data.db.PracticeSetEntity
import app.parforall.domain.practice.PracticeResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PracticeRepository(private val db: ParForAllDatabase) {
    private val dao = db.practice()

    fun observeSessions(): Flow<List<PracticeSessionDetails>> = dao.observeSessions()
    fun observeSession(id: Long): Flow<PracticeSessionDetails?> = dao.observeSession(id)
    fun observeInProgress(): Flow<PracticeSessionEntity?> = dao.observeInProgress()

    /** Every set, for progress per drill. */
    fun observeResults(): Flow<List<PracticeResult>> = dao.observeSessions().map { sessions ->
        sessions.flatMap { s ->
            s.sets.map { PracticeResult(s.session.startedAt, it.drillId, it.name, it.area, it.distanceMeters, it.clubName, it.attempts, it.successes) }
        }
    }

    /** The session in progress, or a new one. */
    suspend fun startOrContinue(now: Long = System.currentTimeMillis()): Long = db.withTransaction {
        dao.allSessions().lastOrNull { it.session.finishedAt == null }?.session?.id
            ?: dao.insertSession(PracticeSessionEntity(startedAt = now))
    }

    suspend fun addSet(set: PracticeSetEntity, now: Long = System.currentTimeMillis()): Long =
        dao.insertSet(set.copy(id = 0, createdAt = now, successes = set.successes.coerceIn(0, set.attempts)))

    suspend fun deleteSet(id: Long) = dao.deleteSet(id)

    /** Ends the session; one with no sets is removed instead. */
    suspend fun finish(id: Long, now: Long = System.currentTimeMillis()) = db.withTransaction {
        val s = dao.allSessions().firstOrNull { it.session.id == id } ?: return@withTransaction
        if (s.sets.isEmpty()) dao.deleteSession(id) else dao.updateSession(s.session.copy(finishedAt = now))
    }

    suspend fun setNote(id: Long, note: String) {
        dao.session(id)?.let { dao.updateSession(it.copy(note = note)) }
    }

    suspend fun delete(id: Long) = dao.deleteSession(id)
}
