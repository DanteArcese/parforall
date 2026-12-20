package app.parforall.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY isMe DESC, name COLLATE NOCASE")
    fun observePlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE isMe = 1 LIMIT 1")
    suspend fun me(): PlayerEntity?

    @Query("SELECT * FROM players WHERE isMe = 1 LIMIT 1")
    fun observeMe(): Flow<PlayerEntity?>

    @Query("SELECT * FROM players ORDER BY id")
    suspend fun all(): List<PlayerEntity>

    @Query("SELECT * FROM players WHERE id = :id")
    suspend fun player(id: Long): PlayerEntity?

    @Insert
    suspend fun insert(player: PlayerEntity): Long

    @Update
    suspend fun update(player: PlayerEntity)

    @Delete
    suspend fun delete(player: PlayerEntity)
}

@Dao
interface ClubDao {
    @Query("SELECT * FROM clubs ORDER BY sortOrder, id")
    fun observeClubs(): Flow<List<ClubEntity>>

    @Query("SELECT * FROM clubs ORDER BY sortOrder, id")
    suspend fun clubs(): List<ClubEntity>

    @Query("SELECT COUNT(*) FROM clubs")
    suspend fun count(): Int

    @Insert
    suspend fun insert(club: ClubEntity): Long

    @Insert
    suspend fun insertAll(clubs: List<ClubEntity>)

    @Update
    suspend fun update(club: ClubEntity)

    @Update
    suspend fun updateAll(clubs: List<ClubEntity>)

    @Delete
    suspend fun delete(club: ClubEntity)
}
