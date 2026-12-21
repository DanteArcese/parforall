package app.parforall.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PracticeDao {
    @Transaction
    @Query("SELECT * FROM practice_sessions ORDER BY startedAt DESC")
    fun observeSessions(): Flow<List<PracticeSessionDetails>>

    @Transaction
    @Query("SELECT * FROM practice_sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<PracticeSessionDetails?>

    @Query("SELECT * FROM practice_sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeInProgress(): Flow<PracticeSessionEntity?>

    @Transaction
    @Query("SELECT * FROM practice_sessions ORDER BY startedAt")
    suspend fun allSessions(): List<PracticeSessionDetails>

    @Query("SELECT * FROM practice_sessions WHERE id = :id")
    suspend fun session(id: Long): PracticeSessionEntity?

    @Insert
    suspend fun insertSession(session: PracticeSessionEntity): Long

    @Update
    suspend fun updateSession(session: PracticeSessionEntity)

    @Query("DELETE FROM practice_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Insert
    suspend fun insertSet(set: PracticeSetEntity): Long

    @Query("DELETE FROM practice_sets WHERE id = :id")
    suspend fun deleteSet(id: Long)
}
