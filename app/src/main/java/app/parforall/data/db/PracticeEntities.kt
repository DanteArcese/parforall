package app.parforall.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.parforall.domain.practice.PracticeArea
import kotlinx.serialization.Serializable

/** One trip to the range or practice green. [finishedAt] is null while it's going on. */
@Serializable
@Entity(tableName = "practice_sessions")
data class PracticeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String = "",
)

/**
 * One drill in a session: [successes] out of [attempts]. [drillId] is a built-in drill or
 * "custom"; [name] keeps the name as shown then. [distanceMeters] and [clubName] are optional.
 */
@Serializable
@Entity(
    tableName = "practice_sets",
    foreignKeys = [ForeignKey(PracticeSessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")],
)
data class PracticeSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val drillId: String,
    val name: String,
    val area: PracticeArea,
    val distanceMeters: Double? = null,
    val clubName: String = "",
    val attempts: Int,
    val successes: Int,
    val createdAt: Long = 0,
)

data class PracticeSessionDetails(
    @Embedded val session: PracticeSessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val sets: List<PracticeSetEntity>,
) {
    val sortedSets: List<PracticeSetEntity> get() = sets.sortedBy { it.id }
    val attempts: Int get() = sets.sumOf { it.attempts }
    val successes: Int get() = sets.sumOf { it.successes }
}
