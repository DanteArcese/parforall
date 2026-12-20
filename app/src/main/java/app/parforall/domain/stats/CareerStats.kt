package app.parforall.domain.stats

import app.parforall.domain.scoring.Fairway
import app.parforall.domain.scoring.HoleResult

/** One finished round of yours, for stats across rounds. */
data class StatsRound(
    val id: Long,
    val dateMillis: Long,
    val results: List<HoleResult>,
) {
    val complete: Boolean get() = results.isNotEmpty() && results.all { it.played }
    val eighteen: Boolean get() = results.size >= 18
}

/** Which rounds to include: the most recent [last] (null = all), optionally only 18-hole rounds. */
data class StatsFilter(val last: Int? = 10, val eighteenOnly: Boolean = false) {
    fun apply(rounds: List<StatsRound>): List<StatsRound> {
        val newestFirst = rounds.sortedByDescending { it.dateMillis }.filter { !eighteenOnly || it.eighteen }
        return if (last == null) newestFirst else newestFirst.take(last)
    }
}

/** A fraction with its counts, so the UI can show "7/14" and "50%". */
data class Ratio(val hits: Int, val chances: Int) {
    val percent: Double? get() = if (chances == 0) null else hits * 100.0 / chances
}

data class ScoreDistribution(
    val eaglesOrBetter: Int = 0,
    val birdies: Int = 0,
    val pars: Int = 0,
    val bogeys: Int = 0,
    val doublesOrWorse: Int = 0,
) {
    val total: Int get() = eaglesOrBetter + birdies + pars + bogeys + doublesOrWorse
}

data class TrendPoint(val roundId: Long, val dateMillis: Long, val strokes: Int, val toPar: Int, val holes: Int)

data class CareerStats(
    val rounds: Int,
    /** Average score of complete 18-hole rounds. */
    val scoringAverage: Double?,
    /** Average score of complete 9-hole rounds. */
    val nineHoleAverage: Double?,
    /** Average over or under par, per 18 holes. */
    val toParPer18: Double?,
    val fairways: Ratio,
    val greens: Ratio,
    /** Putts per 18 holes. */
    val puttsPer18: Double?,
    val puttsPerGir: Double?,
    /** Par or better after missing the green in regulation. */
    val scrambling: Ratio,
    /** Par or better on holes with a sand shot. */
    val sandSaves: Ratio,
    /** Penalty strokes per 18 holes. */
    val penaltiesPer18: Double?,
    /** Average strokes on par 3s, 4s and 5s. */
    val parAverages: Map<Int, Double>,
    val distribution: ScoreDistribution,
    /** Complete rounds, oldest first. */
    val trend: List<TrendPoint>,
) {
    companion object {
        fun of(rounds: List<StatsRound>): CareerStats {
            val holes = rounds.flatMap { r -> r.results.filter { it.played } }
            val complete = rounds.filter { it.complete }
            fun per18(total: Int, count: Int): Double? = if (count == 0) null else total * 18.0 / count

            val fairwayHoles = holes.filter { it.par > 3 && it.fairway != null }
            val girKnown = holes.filter { it.gir != null }
            val girHoles = girKnown.filter { it.gir == true }
            val missed = girKnown.filter { it.gir == false }
            val withPutts = holes.filter { it.putts != null }
            val sand = holes.filter { it.sandShots > 0 }

            return CareerStats(
                rounds = rounds.size,
                scoringAverage = complete.filter { it.eighteen }.map { r -> r.results.sumOf { it.strokes!! } }
                    .takeIf { it.isNotEmpty() }?.average(),
                nineHoleAverage = complete.filter { !it.eighteen }.map { r -> r.results.sumOf { it.strokes!! } }
                    .takeIf { it.isNotEmpty() }?.average(),
                toParPer18 = per18(holes.sumOf { it.strokes!! - it.par }, holes.size),
                fairways = Ratio(fairwayHoles.count { it.fairway == Fairway.HIT }, fairwayHoles.size),
                greens = Ratio(girHoles.size, girKnown.size),
                puttsPer18 = per18(withPutts.sumOf { it.putts!! }, withPutts.size),
                puttsPerGir = if (girHoles.isEmpty()) null else girHoles.sumOf { it.putts!! }.toDouble() / girHoles.size,
                scrambling = Ratio(missed.count { it.strokes!! <= it.par }, missed.size),
                sandSaves = Ratio(sand.count { it.strokes!! <= it.par }, sand.size),
                penaltiesPer18 = per18(holes.sumOf { it.penalties }, holes.size),
                parAverages = holes.filter { it.par in 3..5 }.groupBy { it.par }
                    .mapValues { (_, hs) -> hs.map { it.strokes!! }.average() }.toSortedMap(),
                distribution = distribution(holes),
                trend = complete.sortedBy { it.dateMillis }.map { r ->
                    val s = r.results.sumOf { it.strokes!! }
                    TrendPoint(r.id, r.dateMillis, s, s - r.results.sumOf { it.par }, r.results.size)
                },
            )
        }

        fun distribution(holes: List<HoleResult>): ScoreDistribution {
            var d = ScoreDistribution()
            holes.forEach { h ->
                val diff = (h.strokes ?: return@forEach) - h.par
                d = when {
                    diff <= -2 -> d.copy(eaglesOrBetter = d.eaglesOrBetter + 1)
                    diff == -1 -> d.copy(birdies = d.birdies + 1)
                    diff == 0 -> d.copy(pars = d.pars + 1)
                    diff == 1 -> d.copy(bogeys = d.bogeys + 1)
                    else -> d.copy(doublesOrWorse = d.doublesOrWorse + 1)
                }
            }
            return d
        }
    }
}
