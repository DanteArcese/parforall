package app.parforall.domain.stats

import app.parforall.domain.scoring.Fairway
import app.parforall.domain.scoring.HoleResult

/** Totals for one player's round. Ratios are counts so they can be summed across rounds. */
data class RoundStats(
    val holesPlayed: Int,
    val strokes: Int,
    val par: Int,
    val putts: Int?,
    val puttsHoles: Int,
    val fairwaysHit: Int,
    val fairwayHoles: Int,
    val girs: Int,
    val girHoles: Int,
    val penalties: Int,
) {
    val toPar: Int get() = strokes - par

    companion object {
        fun of(results: List<HoleResult>): RoundStats {
            val played = results.filter { it.played }
            val withPutts = played.filter { it.putts != null }
            val fairwayHoles = played.filter { it.par > 3 && it.fairway != null }
            val girKnown = played.filter { it.gir != null }
            return RoundStats(
                holesPlayed = played.size,
                strokes = played.sumOf { it.strokes!! },
                par = played.sumOf { it.par },
                putts = if (withPutts.isEmpty()) null else withPutts.sumOf { it.putts!! },
                puttsHoles = withPutts.size,
                fairwaysHit = fairwayHoles.count { it.fairway == Fairway.HIT },
                fairwayHoles = fairwayHoles.size,
                girs = girKnown.count { it.gir == true },
                girHoles = girKnown.size,
                penalties = played.sumOf { it.penalties },
            )
        }
    }
}
