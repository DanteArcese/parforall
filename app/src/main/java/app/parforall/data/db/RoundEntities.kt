package app.parforall.data.db

import androidx.room.Entity
import kotlinx.serialization.Serializable
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Which holes of the course a round covers. */
enum class HolesPlayed { ALL, FRONT_NINE, BACK_NINE }

enum class RoundStatus { IN_PROGRESS, FINISHED }

enum class FairwayResult { HIT, LEFT, RIGHT, SHORT, LONG }

enum class Lie { TEE, FAIRWAY, ROUGH, SAND, RECOVERY, GREEN }

enum class ClubType { DRIVER, WOOD, HYBRID, IRON, WEDGE, PUTTER }

@Serializable
@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Handicap index entered by hand (friends). For "me" the app computes it unless this overrides it. */
    val handicapIndex: Double? = null,
    val isMe: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A round. Pars and stroke indexes are copied from the course when the round starts, so
 * later course edits never rewrite history.
 */
@Serializable
@Entity(
    tableName = "rounds",
    foreignKeys = [ForeignKey(CourseEntity::class, ["id"], ["courseId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("courseId"), Index("startedAt")],
)
data class RoundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long?,
    val courseName: String,
    /** Number of holes on the course (9 or 18). */
    val courseHoleCount: Int,
    val holesPlayed: HolesPlayed = HolesPlayed.ALL,
    /** Par per course hole, index 0 = hole 1. */
    val pars: List<Int>,
    /** Stroke index per course hole, index 0 = hole 1. */
    val strokeIndexes: List<Int>,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val status: RoundStatus = RoundStatus.IN_PROGRESS,
    val currentHole: Int = 1,
    val countsForHandicap: Boolean = true,
    /** Side games configuration, JSON (see domain/games). Empty = none. */
    val gamesJson: String = "",
    val notes: String = "",
)

@Serializable
@Entity(
    tableName = "round_players",
    foreignKeys = [
        ForeignKey(RoundEntity::class, ["id"], ["roundId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(PlayerEntity::class, ["id"], ["playerId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(TeeSetEntity::class, ["id"], ["teeSetId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("roundId"), Index("playerId"), Index("teeSetId")],
)
data class RoundPlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roundId: Long,
    val playerId: Long?,
    val playerName: String,
    val isMe: Boolean = false,
    val position: Int = 0,
    val teeSetId: Long?,
    val teeName: String = "",
    val teeColor: Long = 0xFFFFFFFF,
    /** Rating/slope for the holes played (9-hole values for 9-hole rounds when known). */
    val courseRating: Double? = null,
    val slope: Int? = null,
    /** Hole lengths in yards for the course, index 0 = hole 1. */
    val yardages: List<Int> = emptyList(),
    val handicapIndex: Double? = null,
    val courseHandicap: Int? = null,
    val playingHandicap: Int? = null,
)

@Serializable
@Entity(
    tableName = "hole_scores",
    primaryKeys = ["roundPlayerId", "holeNumber"],
    foreignKeys = [ForeignKey(RoundPlayerEntity::class, ["id"], ["roundPlayerId"], onDelete = ForeignKey.CASCADE)],
)
data class HoleScoreEntity(
    val roundPlayerId: Long,
    val holeNumber: Int,
    val strokes: Int? = null,
    val putts: Int? = null,
    val fairway: FairwayResult? = null,
    val penalties: Int = 0,
    val sandShots: Int = 0,
    /** Length of the first putt in feet, for strokes gained putting. */
    val firstPuttFeet: Int? = null,
)

@Serializable
@Entity(tableName = "clubs")
data class ClubEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: ClubType = ClubType.IRON,
    val sortOrder: Int = 0,
    val active: Boolean = true,
)

@Serializable
@Entity(
    tableName = "shots",
    foreignKeys = [
        ForeignKey(RoundPlayerEntity::class, ["id"], ["roundPlayerId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ClubEntity::class, ["id"], ["clubId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("roundPlayerId"), Index("clubId")],
)
data class ShotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roundPlayerId: Long,
    val holeNumber: Int,
    /** Order of the shot on the hole, starting at 1. */
    val sequence: Int,
    val lat: Double,
    val lon: Double,
    val clubId: Long? = null,
    val clubName: String = "",
    val lie: Lie = Lie.FAIRWAY,
    val penalty: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
