package app.parforall.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.db.RoundEntity
import app.parforall.data.db.RoundPlayerEntity
import app.parforall.data.db.RoundStatus
import app.parforall.data.db.ShotEntity
import app.parforall.data.db.TeeSetEntity
import app.parforall.data.repo.ClubRepository
import app.parforall.data.repo.CourseRepository
import app.parforall.data.repo.PlayerRepository
import app.parforall.data.repo.RoundRepository
import app.parforall.domain.geo.LatLng
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: ParForAllDatabase
    private lateinit var courses: CourseRepository
    private lateinit var rounds: RoundRepository

    @Before fun setUp() {
        db = inMemoryDb()
        courses = CourseRepository(db)
        rounds = RoundRepository(db)
    }

    @After fun tearDown() = db.close()

    private suspend fun saveCourse(holes: Int = 18): Long = courses.save(
        CourseEntity(name = "Pine Valley Muni", holeCount = holes),
        (1..18).map { HoleEntity(courseId = 0, number = it, par = if (it % 3 == 0) 3 else 4, strokeIndex = it) },
        listOf(
            TeeSetEntity(courseId = 0, name = "White", courseRating = 70.1, slope = 125, yardages = List(18) { 380 }),
            TeeSetEntity(courseId = 0, name = "Red", courseRating = 67.0, slope = 115),
        ),
    )

    @Test fun saveCourseStoresHolesAndTeesInOrder() = runTest {
        val id = saveCourse()
        val d = courses.details(id)!!
        assertThat(d.sortedHoles).hasSize(18)
        assertThat(d.sortedHoles[2].par).isEqualTo(3)
        assertThat(d.sortedTees.map { it.name }).containsExactly("White", "Red").inOrder()
        assertThat(d.sortedTees[0].yardages).hasSize(18)
    }

    @Test fun shrinkingToNineHolesAndDroppingATeeRemovesThem() = runTest {
        val id = saveCourse()
        val d = courses.details(id)!!
        courses.save(d.course.copy(holeCount = 9), d.sortedHoles, d.sortedTees.take(1))
        val after = courses.details(id)!!
        assertThat(after.holes).hasSize(9)
        assertThat(after.tees.map { it.name }).containsExactly("White")
        assertThat(after.tees.single().id).isEqualTo(d.sortedTees[0].id)
    }

    @Test fun deletingCourseCascadesButKeepsRounds() = runTest {
        val courseId = saveCourse()
        courses.replaceFeatures(courseId, listOf(
            CourseFeatureEntity(courseId = 0, holeNumber = 1, type = FeatureType.GREEN, points = listOf(LatLng(1.0, 1.0)), closed = true),
        ))
        val roundId = rounds.start(round(courseId), listOf(RoundPlayerEntity(roundId = 0, playerId = null, playerName = "Me", teeSetId = null)))
        courses.delete(courseId)
        assertThat(courses.details(courseId)).isNull()
        assertThat(courses.features(courseId)).isEmpty()
        val r = rounds.details(roundId)!!
        assertThat(r.round.courseId).isNull()
        assertThat(r.round.courseName).isEqualTo("Pine Valley Muni")
    }

    @Test fun roundScoresShotsAndCascadingDelete() = runTest {
        val roundId = rounds.start(round(null), listOf(
            RoundPlayerEntity(roundId = 0, playerId = null, playerName = "Me", isMe = true, teeSetId = null),
            RoundPlayerEntity(roundId = 0, playerId = null, playerName = "Sam", teeSetId = null),
        ))
        val players = rounds.details(roundId)!!.sortedPlayers
        assertThat(players.map { it.player.playerName }).containsExactly("Me", "Sam").inOrder()
        val me = players[0].player.id
        rounds.setScore(HoleScoreEntity(me, 1, strokes = 5, putts = 2))
        rounds.setScore(HoleScoreEntity(me, 1, strokes = 4, putts = 1)) // upsert replaces
        rounds.addShot(ShotEntity(roundPlayerId = me, holeNumber = 1, sequence = 1, lat = 1.0, lon = 2.0))
        val d = rounds.details(roundId)!!
        assertThat(d.me!!.score(1)!!.strokes).isEqualTo(4)
        assertThat(d.me!!.shots).hasSize(1)

        assertThat(rounds.observeInProgress().first()?.id).isEqualTo(roundId)
        rounds.finish(roundId)
        assertThat(rounds.observeInProgress().first()).isNull()
        assertThat(rounds.observeFinished().first().single().round.status).isEqualTo(RoundStatus.FINISHED)

        rounds.delete(roundId)
        assertThat(rounds.details(roundId)).isNull()
        assertThat(rounds.observeAllShots().first()).isEmpty()
    }

    @Test fun meIsCreatedOnceAndClubsSeedOnce() = runTest {
        val players = PlayerRepository(db)
        val me = players.me()
        assertThat(players.me().id).isEqualTo(me.id)
        players.delete(me) // "me" can't be deleted
        assertThat(players.observePlayers().first()).hasSize(1)

        val clubs = ClubRepository(db)
        clubs.seedDefaultsIfEmpty()
        clubs.seedDefaultsIfEmpty()
        assertThat(clubs.clubs().map { it.name }).isEqualTo(ClubRepository.DEFAULT_BAG.map { it.first })
    }

    private fun round(courseId: Long?) = RoundEntity(
        courseId = courseId, courseName = "Pine Valley Muni", courseHoleCount = 18,
        pars = List(18) { 4 }, strokeIndexes = (1..18).toList(),
    )
}
