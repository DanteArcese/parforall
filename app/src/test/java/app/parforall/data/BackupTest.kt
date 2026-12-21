package app.parforall.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.data.backup.Backup
import app.parforall.data.backup.BackupCodec
import app.parforall.data.backup.BackupException
import app.parforall.data.backup.BackupRepository
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.Lie
import app.parforall.data.db.PlayerEntity
import app.parforall.domain.geo.LatLng
import app.parforall.feature.backup.RoundsCsv
import app.parforall.feature.playTestRound
import app.parforall.feature.saveTestCourse
import app.parforall.feature.testContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private fun populated(): AppContainer {
        val c = testContainer()
        runBlocking {
            val course = c.saveTestCourse("Maple Hollow")
            c.courses.replaceFeatures(course, listOf(
                CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.GREEN, points = listOf(LatLng(1.0, 2.0), LatLng(1.1, 2.1), LatLng(1.0, 2.2)), closed = true),
            ))
            c.courses.addTracedFeature(course, 2, FeatureType.BUNKER, listOf(LatLng(1.2, 2.0), LatLng(1.21, 2.0), LatLng(1.21, 2.01)))
            c.players.save(PlayerEntity(name = "Sam", handicapIndex = 12.5))
            c.players.me().let { c.players.save(it.copy(handicapIndex = 3.2)) }
            val round = c.playTestRound(course, strokes = 4, finish = true, startedAt = 1_700_000_000_000)
            val rp = c.rounds.details(round)!!.me!!.player.id
            val driver = c.shots.bag().first()
            c.shots.mark(rp, 1, LatLng(1.0, 2.0), driver, Lie.TEE)
            c.rounds.setScore(HoleScoreEntity(rp, 2, strokes = 5, putts = 2, firstPuttFeet = 12))
            val session = c.practice.startOrContinue(now = 1_700_100_000_000)
            c.practice.addSet(app.parforall.data.db.PracticeSetEntity(sessionId = session, drillId = "short-putts", name = "Short putts",
                area = app.parforall.domain.practice.PracticeArea.PUTTING, distanceMeters = 0.9144, attempts = 10, successes = 8), now = 5)
            c.practice.addSet(app.parforall.data.db.PracticeSetEntity(sessionId = session, drillId = "target", name = "Target practice",
                area = app.parforall.domain.practice.PracticeArea.RANGE, clubName = "7 Iron", attempts = 20, successes = 9), now = 6)
            c.practice.finish(session, now = 1_700_100_900_000)
        }
        return c
    }

    /** The parts of a backup that must survive, without database ids. */
    private fun Backup.comparable() = listOf(
        players.map { Triple(it.name, it.isMe, it.handicapIndex) }.sortedBy { it.first },
        clubs.map { it.name to it.type }.sortedBy { it.first },
        courses.map { cb ->
            listOf(cb.course.copy(id = 0), cb.holes.map { it.copy(courseId = 0) }, cb.tees.map { it.copy(id = 0, courseId = 0) },
                cb.features.map { it.copy(id = 0, courseId = 0) })
        },
        rounds.map { rb ->
            listOf(rb.round.copy(id = 0, courseId = null), rb.players.map { p ->
                listOf(p.player.copy(id = 0, roundId = 0, playerId = null, teeSetId = null), p.scores.map { it.copy(roundPlayerId = 0) },
                    p.shots.map { it.copy(id = 0, roundPlayerId = 0, clubId = null) })
            })
        },
        practice.map { pb -> pb.session.copy(id = 0) to pb.sets.map { it.copy(id = 0, sessionId = 0) } },
    )

    @Test fun roundTripKeepsEverything(): Unit = runBlocking {
        val a = populated()
        val exported = BackupRepository(a.database).export("0.1.test", now = 42)
        val text = BackupCodec.encode(exported)
        assertThat(text).contains("\"format\": \"parforall-backup\"")

        val b = testContainer()
        val repo = BackupRepository(b.database)
        val decoded = BackupCodec.decode(text)
        val plan = repo.plan(decoded)
        assertThat(plan.roundsAdded).isEqualTo(1)
        assertThat(plan.coursesAdded).isEqualTo(1)
        assertThat(plan.playersAdded).isEqualTo(2)
        assertThat(plan.clubsAdded).isEqualTo(14)
        assertThat(plan.practiceAdded).isEqualTo(1)
        assertThat(plan.lines()).contains("Add 1 practice session")
        repo.apply(decoded)

        val again = repo.export("0.1.test", now = 42)
        assertThat(again.comparable()).isEqualTo(exported.comparable())
        // Links were remapped to the new ids.
        val round = b.rounds.allDetailsForTest().single()
        val me = round.me!!
        assertThat(me.player.playerId).isEqualTo(b.players.me().id)
        assertThat(me.player.teeSetId).isEqualTo(b.courses.details(round.round.courseId!!)!!.sortedTees.single().id)
        assertThat(me.shots.single().clubId).isEqualTo(b.clubs.clubs().first { it.name == "Driver" }.id)
    }

    @Test fun importingTwiceReplacesInsteadOfDuplicating(): Unit = runBlocking {
        val a = populated()
        val backup = BackupCodec.decode(BackupCodec.encode(BackupRepository(a.database).export("x")))
        val repo = BackupRepository(a.database)
        val plan = repo.plan(backup)
        assertThat(plan.roundsAdded).isEqualTo(0)
        assertThat(plan.roundsReplaced).isEqualTo(1)
        assertThat(plan.coursesReplaced).isEqualTo(1)
        assertThat(plan.playersUpdated).isEqualTo(2)
        assertThat(plan.clubsAdded).isEqualTo(0)
        assertThat(plan.lines()).contains("Replace 1 round already on this phone")
        assertThat(plan.practiceReplaced).isEqualTo(1)
        repo.apply(backup)
        assertThat(a.database.practice().allSessions().single().sets).hasSize(2)
        assertThat(a.rounds.allDetailsForTest()).hasSize(1)
        assertThat(a.database.courses().allCourses()).hasSize(1)
        assertThat(a.database.players().all()).hasSize(2)
        val features = a.database.courses().features(a.database.courses().allCourses().single().id)
        assertThat(features).hasSize(2)
        assertThat(features.single { it.edited }.type).isEqualTo(FeatureType.BUNKER) // traced shapes keep their mark
    }

    @Test fun plainLanguageErrors() {
        fun err(text: String) = assertThrows(BackupException::class.java) { BackupCodec.decode(text) }.message
        assertThat(err("")).isEqualTo("The file is empty.")
        assertThat(err("hello")).isEqualTo("This isn't a Par For All backup file.")
        assertThat(err("""{"format":"something-else"}""")).isEqualTo("This isn't a Par For All backup file.")
        assertThat(err("""{"format":"parforall-backup","version":99}""")).contains("newer version")
        assertThat(err("""{"format":"parforall-backup","rounds":[{"round": 5}]}""")).startsWith("This backup is damaged")
    }

    @Test fun version1ShapesLoadAsDownloadedShapes() {
        val b = BackupCodec.decode(
            """{"format":"parforall-backup","version":1,"courses":[{"course":{"id":1,"name":"Old","holeCount":9},
               "features":[{"courseId":1,"holeNumber":1,"type":"GREEN","points":[{"lat":1.0,"lon":2.0}],"closed":true}]}]}""",
        )
        assertThat(b.courses.single().features.single().edited).isFalse()
    }

    @Test fun forgivingAboutExtraMissingAndUnknownValues() {
        val b = BackupCodec.decode(
            """{"format":"parforall-backup","newThing":true,
               "clubs":[{"id":1,"name":"Driver","type":"LASER_GUN"}],
               "players":[{"name":"Sam"}]}""",
        )
        assertThat(b.version).isEqualTo(Backup.VERSION)
        assertThat(b.players.single().name).isEqualTo("Sam")
        assertThat(b.clubs.single().name).isEqualTo("Driver")
        assertThat(b.clubs.single().type).isEqualTo(app.parforall.data.db.ClubType.IRON)
        assertThat(b.rounds).isEmpty()
    }

    @Test fun emptyBackupSaysSo(): Unit = runBlocking {
        val plan = BackupRepository(testContainer().database).plan(Backup())
        assertThat(plan.empty).isTrue()
        assertThat(plan.lines()).containsExactly("Nothing to import: the backup is empty.")
    }

    @Test fun csvRows(): Unit = runBlocking {
        val a = populated()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val lines = RoundsCsv.export(a.rounds.allDetailsForTest(), fmt).trim().lines()
        assertThat(lines[0]).startsWith("date,course,holes,tee,player,strokes,to_par")
        assertThat(lines).hasSize(2)
        // 9 holes at 4 except hole 2 at 5 on a par-27 course.
        assertThat(lines[1]).startsWith("2023-11-14,Maple Hollow,9 holes,White,Me,37,10,9,18,")
        assertThat(lines[1]).endsWith(",4,5,4,4,4,4,4,4,4,,,,,,,,,")
        assertThat(RoundsCsv.escape("Pebble, \"Links\"")).isEqualTo("\"Pebble, \"\"Links\"\"\"")
        assertThat(RoundsCsv.escape("=SUM(A1)")).isEqualTo("'=SUM(A1)")
        assertThat(RoundsCsv.escape("-3")).isEqualTo("-3")
    }
}

private suspend fun app.parforall.data.repo.RoundRepository.allDetailsForTest() =
    observeAllDetails().first()
