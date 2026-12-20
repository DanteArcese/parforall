package app.parforall.data.repo

import app.parforall.data.db.ClubEntity
import app.parforall.data.db.ClubType
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.db.PlayerEntity
import kotlinx.coroutines.flow.Flow

class PlayerRepository(db: ParForAllDatabase) {
    private val dao = db.players()

    fun observePlayers(): Flow<List<PlayerEntity>> = dao.observePlayers()
    fun observeMe(): Flow<PlayerEntity?> = dao.observeMe()

    /** Returns the "me" player, creating it on first use. */
    suspend fun me(): PlayerEntity = dao.me() ?: PlayerEntity(name = "Me", isMe = true).let { it.copy(id = dao.insert(it)) }

    suspend fun save(player: PlayerEntity): Long =
        if (player.id == 0L) dao.insert(player) else player.id.also { dao.update(player) }

    suspend fun delete(player: PlayerEntity) {
        if (!player.isMe) dao.delete(player)
    }
}

class ClubRepository(db: ParForAllDatabase) {
    private val dao = db.clubs()

    fun observeClubs(): Flow<List<ClubEntity>> = dao.observeClubs()
    suspend fun clubs(): List<ClubEntity> = dao.clubs()

    suspend fun seedDefaultsIfEmpty() {
        if (dao.count() == 0) dao.insertAll(DEFAULT_BAG.mapIndexed { i, (name, type) -> ClubEntity(name = name, type = type, sortOrder = i) })
    }

    suspend fun save(club: ClubEntity): Long =
        if (club.id == 0L) dao.insert(club) else club.id.also { dao.update(club) }

    suspend fun reorder(clubs: List<ClubEntity>) = dao.updateAll(clubs.mapIndexed { i, c -> c.copy(sortOrder = i) })

    suspend fun delete(club: ClubEntity) = dao.delete(club)

    companion object {
        val DEFAULT_BAG = listOf(
            "Driver" to ClubType.DRIVER, "3 Wood" to ClubType.WOOD, "5 Wood" to ClubType.WOOD,
            "4 Hybrid" to ClubType.HYBRID, "5 Iron" to ClubType.IRON, "6 Iron" to ClubType.IRON,
            "7 Iron" to ClubType.IRON, "8 Iron" to ClubType.IRON, "9 Iron" to ClubType.IRON,
            "PW" to ClubType.WEDGE, "GW" to ClubType.WEDGE, "SW" to ClubType.WEDGE,
            "LW" to ClubType.WEDGE, "Putter" to ClubType.PUTTER,
        )
    }
}
