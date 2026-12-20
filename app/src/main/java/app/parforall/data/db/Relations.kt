package app.parforall.data.db

import androidx.room.Embedded
import androidx.room.Relation

data class CourseDetails(
    @Embedded val course: CourseEntity,
    @Relation(parentColumn = "id", entityColumn = "courseId")
    val holes: List<HoleEntity>,
    @Relation(parentColumn = "id", entityColumn = "courseId")
    val tees: List<TeeSetEntity>,
) {
    val sortedHoles: List<HoleEntity> get() = holes.sortedBy { it.number }
    val sortedTees: List<TeeSetEntity> get() = tees.sortedWith(compareBy({ it.sortOrder }, { it.id }))
}

data class RoundPlayerDetails(
    @Embedded val player: RoundPlayerEntity,
    @Relation(parentColumn = "id", entityColumn = "roundPlayerId")
    val scores: List<HoleScoreEntity>,
    @Relation(parentColumn = "id", entityColumn = "roundPlayerId")
    val shots: List<ShotEntity>,
) {
    fun score(hole: Int): HoleScoreEntity? = scores.firstOrNull { it.holeNumber == hole }
}

data class RoundDetails(
    @Embedded val round: RoundEntity,
    @Relation(entity = RoundPlayerEntity::class, parentColumn = "id", entityColumn = "roundId")
    val players: List<RoundPlayerDetails>,
) {
    val sortedPlayers: List<RoundPlayerDetails> get() = players.sortedBy { it.player.position }
    val me: RoundPlayerDetails? get() = players.firstOrNull { it.player.isMe } ?: sortedPlayers.firstOrNull()
}
