package app.parforall.domain.stats

import app.parforall.domain.scoring.Fairway
import app.parforall.domain.scoring.HoleResult
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CareerStatsTest {
    private fun h(n: Int, par: Int, strokes: Int?, putts: Int? = null, fw: Fairway? = null, pen: Int = 0, sand: Int = 0) =
        HoleResult(n, par, n, strokes, putts, fw, pen, sand)

    /** 18 holes: 4 par 3s, 10 par 4s, 4 par 5s (par 72), all parred with 2 putts. */
    private fun parRound(id: Long, date: Long = id) = StatsRound(id, date, (1..18).map { n ->
        val par = when { n <= 4 -> 3; n <= 14 -> 4; else -> 5 }
        h(n, par, par, putts = 2, fw = if (par > 3) Fairway.HIT else null)
    })

    private val mixed = StatsRound(1, 1, listOf(
        h(1, 4, 3, putts = 1, fw = Fairway.HIT),          // birdie, GIR
        h(2, 4, 4, putts = 1, fw = Fairway.LEFT),         // par, missed GIR → scramble
        h(3, 3, 5, putts = 2, pen = 1),                   // double, missed GIR, no scramble
        h(4, 5, 3, putts = 1, fw = Fairway.HIT),          // eagle, GIR
        h(5, 4, 5, putts = 2, fw = Fairway.RIGHT, sand = 1), // bogey, sand, no save
        h(6, 4, 4, putts = 1, sand = 1),                  // par, sand save, scramble
        h(7, 3, 3, putts = 2),                            // par, GIR
        h(8, 4, 4),                                       // par, putts unknown
        h(9, 5, null),                                    // not played
    ))

    @Test fun parRoundsGiveCleanNumbers() {
        val s = CareerStats.of(listOf(parRound(1), parRound(2)))
        assertThat(s.rounds).isEqualTo(2)
        assertThat(s.scoringAverage).isEqualTo(72.0)
        assertThat(s.nineHoleAverage).isNull()
        assertThat(s.toParPer18).isEqualTo(0.0)
        assertThat(s.fairways).isEqualTo(Ratio(28, 28))
        assertThat(s.greens.percent).isEqualTo(100.0)
        assertThat(s.puttsPer18).isEqualTo(36.0)
        assertThat(s.puttsPerGir).isEqualTo(2.0)
        assertThat(s.scrambling).isEqualTo(Ratio(0, 0))
        assertThat(s.scrambling.percent).isNull()
        assertThat(s.penaltiesPer18).isEqualTo(0.0)
        assertThat(s.parAverages).containsExactly(3, 3.0, 4, 4.0, 5, 5.0)
        assertThat(s.distribution.pars).isEqualTo(36)
        assertThat(s.trend.map { it.strokes }).containsExactly(72, 72)
    }

    @Test fun eachStatOnAMixedRound() {
        val s = CareerStats.of(listOf(mixed))
        // Incomplete nine: no scoring average, no trend point.
        assertThat(s.scoringAverage).isNull()
        assertThat(s.nineHoleAverage).isNull()
        assertThat(s.trend).isEmpty()
        // 8 holes played: to par = −1 + 0 + 2 − 2 + 1 + 0 + 0 + 0 = 0
        assertThat(s.toParPer18).isEqualTo(0.0)
        // Fairways on par 4/5 with a result: holes 1, 2, 4, 5 → 2 hit.
        assertThat(s.fairways).isEqualTo(Ratio(2, 4))
        assertThat(s.fairways.percent).isEqualTo(50.0)
        // GIR known on holes 1–7: GIR on 1, 4, 7.
        assertThat(s.greens).isEqualTo(Ratio(3, 7))
        // Putts on 7 holes = 10 → 10 × 18 / 7.
        assertThat(s.puttsPer18).isWithin(1e-9).of(10 * 18.0 / 7)
        // Putts on GIR holes 1, 4, 7 = 1 + 1 + 2.
        assertThat(s.puttsPerGir).isWithin(1e-9).of(4 / 3.0)
        // Missed GIR: 2 (par), 3 (double), 5 (bogey), 6 (par) → 2 of 4.
        assertThat(s.scrambling).isEqualTo(Ratio(2, 4))
        assertThat(s.sandSaves).isEqualTo(Ratio(1, 2))
        assertThat(s.penaltiesPer18).isWithin(1e-9).of(18 / 8.0)
        assertThat(s.parAverages[3]).isEqualTo(4.0)
        assertThat(s.parAverages[4]).isEqualTo(4.0)
        assertThat(s.parAverages[5]).isEqualTo(3.0)
        assertThat(s.distribution).isEqualTo(ScoreDistribution(eaglesOrBetter = 1, birdies = 1, pars = 4, bogeys = 1, doublesOrWorse = 1))
    }

    @Test fun nineHoleAverageAndTrendOrder() {
        val nine = StatsRound(5, 50, (1..9).map { h(it, 4, 5) })
        val s = CareerStats.of(listOf(nine, parRound(1, date = 10)))
        assertThat(s.nineHoleAverage).isEqualTo(45.0)
        assertThat(s.scoringAverage).isEqualTo(72.0)
        assertThat(s.trend.map { it.roundId }).containsExactly(1L, 5L).inOrder()
        assertThat(s.trend.last().toPar).isEqualTo(9)
        assertThat(s.trend.last().holes).isEqualTo(9)
    }

    @Test fun emptyHasNoNumbers() {
        val s = CareerStats.of(emptyList())
        assertThat(s.rounds).isEqualTo(0)
        assertThat(s.toParPer18).isNull()
        assertThat(s.puttsPer18).isNull()
        assertThat(s.puttsPerGir).isNull()
        assertThat(s.penaltiesPer18).isNull()
        assertThat(s.parAverages).isEmpty()
        assertThat(s.distribution.total).isEqualTo(0)
    }

    @Test fun filterTakesNewestAndCanRequireEighteen() {
        val nine = StatsRound(9, 100, (1..9).map { h(it, 4, 4) })
        val rounds = listOf(parRound(1, 10), parRound(2, 20), parRound(3, 30), nine)
        assertThat(StatsFilter(last = 2).apply(rounds).map { it.id }).containsExactly(9L, 3L).inOrder()
        assertThat(StatsFilter(last = 2, eighteenOnly = true).apply(rounds).map { it.id }).containsExactly(3L, 2L).inOrder()
        assertThat(StatsFilter(last = null).apply(rounds)).hasSize(4)
    }
}
