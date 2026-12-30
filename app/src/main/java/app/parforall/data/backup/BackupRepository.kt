package app.parforall.data.backup

import androidx.room.withTransaction
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.repo.recenterGreens
import app.parforall.data.db.PlayerEntity
import app.parforall.data.db.RoundEntity

/** What an import will do (or did). */
data class ImportPlan(
    val playersAdded: Int = 0,
    val playersUpdated: Int = 0,
    val clubsAdded: Int = 0,
    val coursesAdded: Int = 0,
    val coursesReplaced: Int = 0,
    val roundsAdded: Int = 0,
    val roundsReplaced: Int = 0,
    val practiceAdded: Int = 0,
    val practiceReplaced: Int = 0,
) {
    val empty: Boolean get() = listOf(
        playersAdded, playersUpdated, clubsAdded, coursesAdded, coursesReplaced, roundsAdded, roundsReplaced, practiceAdded, practiceReplaced,
    ).all { it == 0 }

    /** Plain-language summary, one line per kind of change. */
    fun lines(): List<String> = buildList {
        fun n(count: Int, one: String, many: String) = "$count ${if (count == 1) one else many}"
        if (roundsAdded > 0) add("Add ${n(roundsAdded, "round", "rounds")}")
        if (roundsReplaced > 0) add("Replace ${n(roundsReplaced, "round", "rounds")} already on this phone")
        if (coursesAdded > 0) add("Add ${n(coursesAdded, "course", "courses")}")
        if (coursesReplaced > 0) add("Update ${n(coursesReplaced, "course", "courses")} already on this phone")
        if (playersAdded > 0) add("Add ${n(playersAdded, "player", "players")}")
        if (playersUpdated > 0) add("Update ${n(playersUpdated, "player", "players")}")
        if (clubsAdded > 0) add("Add ${n(clubsAdded, "club", "clubs")} to your bag")
        if (practiceAdded > 0) add("Add ${n(practiceAdded, "practice session", "practice sessions")}")
        if (practiceReplaced > 0) add("Replace ${n(practiceReplaced, "practice session", "practice sessions")} already on this phone")
        if (isEmpty()) add("Nothing to import: the backup is empty.")
    }
}

/**
 * Exports everything to a [Backup] and imports one. Importing never deletes anything that
 * isn't in the backup: matching rounds (same start time and course name) are replaced,
 * matching courses (same OpenStreetMap id, or same name and hole count) are updated, matching
 * players (same name, or "you") are updated, and everything else is added.
 */
class BackupRepository(private val db: ParForAllDatabase) {
    private val courses = db.courses()
    private val rounds = db.rounds()
    private val players = db.players()
    private val clubs = db.clubs()
    private val practice = db.practice()

    suspend fun export(appVersion: String, now: Long = System.currentTimeMillis()): Backup = db.withTransaction {
        Backup(
            exportedAt = now,
            appVersion = appVersion,
            players = players.all(),
            clubs = clubs.clubs(),
            courses = courses.allCourses().mapNotNull { c ->
                val d = courses.details(c.id) ?: return@mapNotNull null
                CourseBackup(d.course, d.sortedHoles, d.sortedTees, courses.features(c.id))
            },
            rounds = rounds.allDetails().map { r ->
                RoundBackup(r.round, r.sortedPlayers.map { p -> RoundPlayerBackup(p.player, p.scores, p.shots) })
            },
            practice = practice.allSessions().map { PracticeBackup(it.session, it.sortedSets) },
        )
    }

    suspend fun plan(b: Backup): ImportPlan {
        val m = Matcher(players.all(), courses.allCourses(), rounds.allDetails().map { it.round })
        val existingClubs = clubs.clubs().map { it.name.lowercase() }.toSet()
        val localPractice = practice.allSessions().map { it.session.startedAt }.toSet()
        return ImportPlan(
            playersAdded = b.players.count { m.player(it) == null },
            playersUpdated = b.players.count { m.player(it) != null },
            clubsAdded = b.clubs.map { it.name.lowercase() }.distinct().count { it !in existingClubs },
            coursesAdded = b.courses.count { m.course(it.course) == null },
            coursesReplaced = b.courses.count { m.course(it.course) != null },
            roundsAdded = b.rounds.count { m.round(it.round) == null },
            roundsReplaced = b.rounds.count { m.round(it.round) != null },
            practiceAdded = b.practice.count { it.session.startedAt !in localPractice },
            practiceReplaced = b.practice.count { it.session.startedAt in localPractice },
        )
    }

    suspend fun apply(b: Backup): ImportPlan {
        val plan = plan(b)
        db.withTransaction {
            val m = Matcher(players.all(), courses.allCourses(), rounds.allDetails().map { it.round })

            val playerIds = b.players.associate { p ->
                val existing = m.player(p)
                p.id to if (existing != null) {
                    players.update(existing.copy(handicapIndex = p.handicapIndex ?: existing.handicapIndex, name = if (existing.isMe) existing.name else p.name))
                    existing.id
                } else players.insert(p.copy(id = 0))
            }

            val clubIds = mutableMapOf<Long, Long>()
            val local = clubs.clubs().associateBy { it.name.lowercase() }.toMutableMap()
            b.clubs.forEach { c ->
                val e = local[c.name.lowercase()]
                clubIds[c.id] = e?.id ?: clubs.insert(c.copy(id = 0, sortOrder = local.size)).also { id -> local[c.name.lowercase()] = c.copy(id = id) }
            }

            val courseIds = mutableMapOf<Long, Long>()
            val teeIds = mutableMapOf<Long, Long>()
            b.courses.forEach { cb ->
                val existing = m.course(cb.course)
                val id = if (existing != null) {
                    courses.updateCourse(cb.course.copy(id = existing.id, createdAt = existing.createdAt))
                    existing.id
                } else courses.insertCourse(cb.course.copy(id = 0))
                courseIds[cb.course.id] = id
                courses.upsertHoles(cb.holes.map { it.copy(courseId = id) })
                val localTees = courses.tees(id).associateBy { it.name.lowercase() }
                cb.tees.forEach { t ->
                    val keep = localTees[t.name.lowercase()]?.id ?: 0
                    val newId = courses.upsertTee(t.copy(id = keep, courseId = id))
                    teeIds[t.id] = if (keep != 0L) keep else newId
                }
                if (cb.features.isNotEmpty()) {
                    courses.deleteFeatures(id)
                    courses.insertFeatures(cb.features.map { it.copy(id = 0, courseId = id) })
                }
            }
            courses.recenterGreens() // backups from earlier versions can hold flag positions

            b.rounds.forEach { rb ->
                m.round(rb.round)?.let { rounds.deleteRound(it.id) }
                val roundId = rounds.insertRound(rb.round.copy(id = 0, courseId = rb.round.courseId?.let { courseIds[it] }))
                rb.players.forEach { pb ->
                    val rp = pb.player
                    val rpId = rounds.insertRoundPlayer(
                        rp.copy(id = 0, roundId = roundId, playerId = rp.playerId?.let { playerIds[it] }, teeSetId = rp.teeSetId?.let { teeIds[it] }),
                    )
                    pb.scores.forEach { rounds.upsertScore(it.copy(roundPlayerId = rpId)) }
                    pb.shots.forEach { rounds.insertShot(it.copy(id = 0, roundPlayerId = rpId, clubId = it.clubId?.let { c -> clubIds[c] })) }
                }
            }

            // Practice sessions match by start time: the same session is replaced, not doubled.
            val localPractice = practice.allSessions().associateBy { it.session.startedAt }
            b.practice.forEach { pb ->
                localPractice[pb.session.startedAt]?.let { practice.deleteSession(it.session.id) }
                val id = practice.insertSession(pb.session.copy(id = 0))
                pb.sets.forEach { practice.insertSet(it.copy(id = 0, sessionId = id)) }
            }
        }
        return plan
    }

    /** Finds what on the phone a backup record corresponds to. */
    private class Matcher(localPlayers: List<PlayerEntity>, localCourses: List<CourseEntity>, localRounds: List<RoundEntity>) {
        private val me = localPlayers.firstOrNull { it.isMe }
        private val byName = localPlayers.filter { !it.isMe }.associateBy { it.name.trim().lowercase() }
        private val byOsm = localCourses.filter { it.osmType != null && it.osmId != null }.associateBy { it.osmType to it.osmId }
        private val byCourseName = localCourses.associateBy { it.name.trim().lowercase() to it.holeCount }
        private val byRound = localRounds.associateBy { it.startedAt to it.courseName }

        fun player(p: PlayerEntity): PlayerEntity? = if (p.isMe) me else byName[p.name.trim().lowercase()]
        fun course(c: CourseEntity): CourseEntity? =
            (if (c.osmType != null && c.osmId != null) byOsm[c.osmType to c.osmId] else null) ?: byCourseName[c.name.trim().lowercase() to c.holeCount]
        fun round(r: RoundEntity): RoundEntity? = byRound[r.startedAt to r.courseName]
    }
}
