package app.parforall.data.backup

import app.parforall.data.db.ClubEntity
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.PlayerEntity
import app.parforall.data.db.PracticeSessionEntity
import app.parforall.data.db.PracticeSetEntity
import app.parforall.data.db.RoundEntity
import app.parforall.data.db.RoundPlayerEntity
import app.parforall.data.db.ShotEntity
import app.parforall.data.db.TeeSetEntity
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything on the phone, as one JSON file. See docs/BACKUP_FORMAT.md. Ids inside the file
 * only link records to each other; they are replaced with new ones on import.
 */
@Serializable
data class Backup(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val exportedAt: Long = 0,
    val appVersion: String = "",
    val players: List<PlayerEntity> = emptyList(),
    val clubs: List<ClubEntity> = emptyList(),
    val courses: List<CourseBackup> = emptyList(),
    val rounds: List<RoundBackup> = emptyList(),
    /** Since version 3. */
    val practice: List<PracticeBackup> = emptyList(),
) {
    companion object {
        const val FORMAT = "parforall-backup"
        const val VERSION = 3
    }
}

@Serializable
data class CourseBackup(
    val course: CourseEntity,
    val holes: List<HoleEntity> = emptyList(),
    val tees: List<TeeSetEntity> = emptyList(),
    val features: List<CourseFeatureEntity> = emptyList(),
)

@Serializable
data class RoundBackup(val round: RoundEntity, val players: List<RoundPlayerBackup> = emptyList())

@Serializable
data class RoundPlayerBackup(
    val player: RoundPlayerEntity,
    val scores: List<HoleScoreEntity> = emptyList(),
    val shots: List<ShotEntity> = emptyList(),
)

@Serializable
data class PracticeBackup(val session: PracticeSessionEntity, val sets: List<PracticeSetEntity> = emptyList())

/** A backup file that can't be used, with a message for the user. */
class BackupException(message: String) : Exception(message)

object BackupCodec {
    private val writer = Json { prettyPrint = true; encodeDefaults = true }

    /** Forgiving reader: unknown fields are ignored, missing ones get defaults, bad enum values too. */
    private val reader = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }

    fun encode(backup: Backup): String = writer.encodeToString(backup)

    fun decode(text: String): Backup {
        if (text.isBlank()) throw BackupException("The file is empty.")
        val b = try {
            reader.decodeFromString<Backup>(text)
        } catch (e: SerializationException) {
            throw BackupException(
                if (text.trimStart().startsWith("{")) "This backup is damaged or was changed by hand and can't be read. (${e.message?.lineSequence()?.firstOrNull()?.take(120)})"
                else "This isn't a Par For All backup file.",
            )
        } catch (e: IllegalArgumentException) {
            throw BackupException("This backup is damaged and can't be read.")
        }
        if (b.format != Backup.FORMAT) throw BackupException("This isn't a Par For All backup file.")
        if (b.version > Backup.VERSION) throw BackupException("This backup was made by a newer version of Par For All. Update the app, then try again.")
        return b
    }
}
