package app.parforall.feature.sg

import app.parforall.data.db.HoleEntity
import app.parforall.data.db.Lie
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundStatus
import app.parforall.data.db.ShotEntity
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.sg.SgHole
import app.parforall.domain.sg.SgLie
import app.parforall.domain.sg.SgResult
import app.parforall.domain.sg.SgShot
import app.parforall.domain.sg.StrokesGained
import app.parforall.feature.round.holeNumbers
import app.parforall.feature.round.par

fun Lie.toSg(): SgLie = SgLie.valueOf(name)

/** Your holes in this round as strokes-gained input; shots need the hole's green center. */
fun RoundDetails.sgHoles(holes: List<HoleEntity>): List<SgHole> {
    val me = players.firstOrNull { it.player.isMe } ?: return emptyList()
    val greens = holes.filter { it.courseId == round.courseId }.associate { it.number to it.greenCenter }
    return round.holeNumbers.map { n ->
        val s = me.score(n)
        val green = greens[n]
        val shots = if (green == null) emptyList() else me.shots.filter { it.holeNumber == n && !it.penalty }
            .sortedBy { it.sequence }
            .map { SgShot(it.lie.toSg(), Geo.distance(it.position(), green) / 0.9144) }
        SgHole(round.par(n), s?.strokes, s?.putts, s?.firstPuttFeet, s?.penalties ?: 0, shots)
    }
}

private fun ShotEntity.position() = LatLng(lat, lon)

fun RoundDetails.strokesGained(holes: List<HoleEntity>): SgResult = StrokesGained.round(sgHoles(holes))

/** Per-round strokes gained for finished rounds that have any data, newest first. */
fun sgByRound(rounds: List<RoundDetails>, holes: List<HoleEntity>): List<Pair<RoundDetails, SgResult>> =
    rounds.filter { it.round.status == RoundStatus.FINISHED }
        .sortedByDescending { it.round.startedAt }
        .map { it to it.strokesGained(holes) }
        .filter { (_, r) -> r.shots.values.sum() > 0 }
