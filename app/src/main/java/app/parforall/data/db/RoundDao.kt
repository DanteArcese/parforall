package app.parforall.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RoundDao {
    @Insert
    suspend fun insertRound(round: RoundEntity): Long

    @Update
    suspend fun updateRound(round: RoundEntity)

    @Query("DELETE FROM rounds WHERE id = :id")
    suspend fun deleteRound(id: Long)

    @Insert
    suspend fun insertRoundPlayer(player: RoundPlayerEntity): Long

    @Update
    suspend fun updateRoundPlayer(player: RoundPlayerEntity)

    @Query("SELECT * FROM rounds WHERE id = :id")
    suspend fun round(id: Long): RoundEntity?

    @Query("SELECT * FROM rounds ORDER BY startedAt DESC")
    fun observeRounds(): Flow<List<RoundEntity>>

    @Transaction
    @Query("SELECT * FROM rounds WHERE id = :id")
    fun observeDetails(id: Long): Flow<RoundDetails?>

    @Transaction
    @Query("SELECT * FROM rounds WHERE id = :id")
    suspend fun details(id: Long): RoundDetails?

    @Transaction
    @Query("SELECT * FROM rounds ORDER BY startedAt DESC")
    fun observeAllDetails(): Flow<List<RoundDetails>>

    @Transaction
    @Query("SELECT * FROM rounds ORDER BY startedAt")
    suspend fun allDetails(): List<RoundDetails>

    @Transaction
    @Query("SELECT * FROM rounds WHERE status = 'FINISHED' ORDER BY startedAt DESC")
    fun observeFinishedDetails(): Flow<List<RoundDetails>>

    @Query("SELECT * FROM rounds WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeInProgress(): Flow<RoundEntity?>

    @Upsert
    suspend fun upsertScore(score: HoleScoreEntity)

    @Query("SELECT * FROM hole_scores WHERE roundPlayerId = :roundPlayerId AND holeNumber = :hole")
    suspend fun score(roundPlayerId: Long, hole: Int): HoleScoreEntity?

    @Insert
    suspend fun insertShot(shot: ShotEntity): Long

    @Update
    suspend fun updateShot(shot: ShotEntity)

    @Delete
    suspend fun deleteShot(shot: ShotEntity)

    @Query("SELECT * FROM shots WHERE roundPlayerId = :roundPlayerId AND holeNumber = :hole ORDER BY sequence")
    suspend fun shots(roundPlayerId: Long, hole: Int): List<ShotEntity>

    @Query("SELECT * FROM shots ORDER BY roundPlayerId, holeNumber, sequence")
    fun observeAllShots(): Flow<List<ShotEntity>>
}
