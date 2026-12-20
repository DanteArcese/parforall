package app.parforall.feature.shots

import app.parforall.data.db.ClubEntity
import app.parforall.data.db.ClubType
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.Lie
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.ShotEntity
import app.parforall.data.repo.ClubRepository
import app.parforall.data.repo.CourseRepository
import app.parforall.data.repo.RoundRepository
import app.parforall.domain.geo.LatLng
import app.parforall.domain.shots.ClubDistance
import app.parforall.domain.shots.ClubStats
import app.parforall.domain.shots.MarkedShot
import app.parforall.domain.shots.MeasuredShot
import app.parforall.domain.shots.ShotDistances
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

fun ShotEntity.toMarked(): MarkedShot = MarkedShot(
    id = id, hole = holeNumber, sequence = sequence, position = LatLng(lat, lon), clubId = clubId,
    clubName = clubName, putt = lie == Lie.GREEN, penalty = penalty, roundKey = roundPlayerId,
)

class ShotTracker(
    private val rounds: RoundRepository,
    private val courses: CourseRepository,
    private val clubs: ClubRepository,
) {
    /** Club distances from every shot you marked, in every round. */
    fun observeClubDistances(): Flow<List<ClubDistance>> =
        combine(rounds.observeAllDetails(), courses.observeAllHoles()) { rs, holes -> ClubStats.of(measureAll(rs, holes)) }

    suspend fun bag(): List<ClubEntity> {
        clubs.seedDefaultsIfEmpty()
        return clubs.clubs().filter { it.active }
    }

    /** Records a shot from [position] as the next shot on the hole. */
    suspend fun mark(roundPlayerId: Long, hole: Int, position: LatLng, club: ClubEntity?, lie: Lie): Long {
        val next = (rounds.shots(roundPlayerId, hole).maxOfOrNull { it.sequence } ?: 0) + 1
        return rounds.addShot(
            ShotEntity(
                roundPlayerId = roundPlayerId, holeNumber = hole, sequence = next, lat = position.lat, lon = position.lon,
                clubId = club?.id, clubName = club?.name.orEmpty(), lie = lie,
            ),
        )
    }

    suspend fun delete(shot: ShotEntity) = rounds.deleteShot(shot)

    companion object {
        /** The lie to suggest for the next shot. */
        fun defaultLie(shotsSoFar: Int, club: ClubEntity?): Lie = when {
            club?.type == ClubType.PUTTER -> Lie.GREEN
            shotsSoFar == 0 -> Lie.TEE
            else -> Lie.FAIRWAY
        }

        fun measureAll(rounds: List<RoundDetails>, holes: List<HoleEntity>): List<MeasuredShot> {
            val greens = holes.associate { (it.courseId to it.number) to it.greenCenter }
            return rounds.flatMap { d ->
                d.players.filter { it.player.isMe }.flatMap { p ->
                    p.shots.groupBy { it.holeNumber }.flatMap { (hole, shots) ->
                        val green = d.round.courseId?.let { greens[it to hole] }
                        ShotDistances.measure(shots.map { it.toMarked() }, green)
                    }
                }
            }
        }
    }
}
