package app.parforall.feature.round

import app.parforall.data.db.FairwayResult
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundEntity
import app.parforall.data.db.RoundPlayerDetails
import app.parforall.domain.scoring.Fairway
import app.parforall.domain.scoring.HoleRange
import app.parforall.domain.scoring.HoleResult
import app.parforall.domain.scoring.Scoring

fun HolesPlayed.toRange(): HoleRange = when (this) {
    HolesPlayed.ALL -> HoleRange.ALL
    HolesPlayed.FRONT_NINE -> HoleRange.FRONT_NINE
    HolesPlayed.BACK_NINE -> HoleRange.BACK_NINE
}

fun FairwayResult.toDomain(): Fairway = Fairway.valueOf(name)
fun Fairway.toEntity(): FairwayResult = FairwayResult.valueOf(name)

/** Hole numbers this round covers. */
val RoundEntity.holeNumbers: List<Int> get() = Scoring.holes(holesPlayed.toRange(), courseHoleCount)

fun RoundEntity.par(hole: Int): Int = pars.getOrElse(hole - 1) { 4 }
fun RoundEntity.strokeIndex(hole: Int): Int = strokeIndexes.getOrElse(hole - 1) { hole }

/** A player's results for every hole of the round, including holes not yet scored. */
fun RoundDetails.results(player: RoundPlayerDetails): List<HoleResult> = round.holeNumbers.map { n ->
    val s = player.score(n)
    HoleResult(
        number = n,
        par = round.par(n),
        strokeIndex = round.strokeIndex(n),
        strokes = s?.strokes,
        putts = s?.putts,
        fairway = s?.fairway?.toDomain(),
        penalties = s?.penalties ?: 0,
        sandShots = s?.sandShots ?: 0,
    )
}

fun RoundDetails.myResults(): List<HoleResult> = me?.let { results(it) }.orEmpty()

fun RoundDetails.holesLabel(): String = when {
    round.courseHoleCount <= 9 -> "9 holes"
    round.holesPlayed == HolesPlayed.FRONT_NINE -> "Front 9"
    round.holesPlayed == HolesPlayed.BACK_NINE -> "Back 9"
    else -> "18 holes"
}
