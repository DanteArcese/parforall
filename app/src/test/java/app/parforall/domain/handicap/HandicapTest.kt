package app.parforall.domain.handicap

import app.parforall.domain.scoring.HoleResult
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HandicapTest {
    private val day = 24L * 60 * 60 * 1000

    /** 18 par-4 holes: [bogeys] holes get a 5, the rest a 4. */
    private fun holes(bogeys: Int = 0, count: Int = 18, scores: Map<Int, Int?> = emptyMap()) = (1..count).map { n ->
        HoleResult(n, 4, strokeIndex = n, strokes = if (n in scores) scores[n] else 4 + if (n <= bogeys) 1 else 0)
    }

    /** An 18-hole round with the given differential (rating moves, gross stays within net double bogey). */
    private fun round(id: Long, diff: Double, dayNo: Int = id.toInt()) =
        HandicapRound(id, dayNo * day, holes(), courseRating = 72.0 - diff, slope = 113)

    @Test
    fun tableMatchesWhsForEveryCount() {
        val expected = mapOf(
            3 to (1 to -2.0), 4 to (1 to -1.0), 5 to (1 to 0.0), 6 to (2 to -1.0), 7 to (2 to 0.0), 8 to (2 to 0.0),
            9 to (3 to 0.0), 10 to (3 to 0.0), 11 to (3 to 0.0), 12 to (4 to 0.0), 13 to (4 to 0.0), 14 to (4 to 0.0),
            15 to (5 to 0.0), 16 to (5 to 0.0), 17 to (6 to 0.0), 18 to (6 to 0.0), 19 to (7 to 0.0), 20 to (8 to 0.0),
        )
        assertThat(Handicap.table(0)).isNull()
        assertThat(Handicap.table(2)).isNull()
        for ((n, row) in expected) assertThat(Handicap.table(n)).isEqualTo(row)
        assertThat(Handicap.table(25)).isEqualTo(8 to 0.0)
    }

    @Test
    fun indexUsesLowestDifferentialsWithAdjustment() {
        for (n in 3..20) {
            val diffs = (0 until n).map { 10.0 + it * 0.7 }.shuffled(java.util.Random(n.toLong()))
            val (count, adj) = Handicap.table(n)!!
            val want = (0 until count).map { 10.0 + it * 0.7 }.average() + adj
            assertThat(Handicap.indexFrom(diffs)).isWithin(0.051).of(want)
        }
        assertThat(Handicap.indexFrom(listOf(10.0, 12.0))).isNull()
    }

    @Test
    fun onlyTwentyMostRecentCount() {
        // Newest first: twenty 20.0s, then very good old scores that must be ignored.
        val diffs = List(20) { 20.0 } + List(5) { 0.0 }
        assertThat(Handicap.indexFrom(diffs)).isEqualTo(20.0)
    }

    @Test
    fun indexIsCappedAt54() {
        assertThat(Handicap.indexFrom(List(20) { 70.0 })).isEqualTo(54.0)
    }

    @Test
    fun differentialFormula() {
        assertThat(Handicap.differential(85, 71.2, 130)).isEqualTo(12.0) // 113/130 × 13.8 = 11.995
        assertThat(Handicap.differential(72, 72.0, 113)).isEqualTo(0.0)
    }

    @Test
    fun adjustedGrossCapsAtParPlusFiveWithoutIndex() {
        val h = holes(scores = mapOf(1 to 12))
        assertThat(Handicap.adjustedGross(h, courseHandicap = null)).isEqualTo(72 + 5)
    }

    @Test
    fun adjustedGrossUsesNetDoubleBogey() {
        val h = holes(scores = mapOf(1 to 10, 18 to 10))
        // Course handicap 1: hole 1 (stroke index 1) gets a stroke → max 7; hole 18 max 6.
        assertThat(Handicap.adjustedGross(h, courseHandicap = 1)).isEqualTo(64 + 7 + 6)
        // Plus handicap gives a stroke back on the easiest hole (18) → max 5 there.
        assertThat(Handicap.adjustedGross(h, courseHandicap = -1)).isEqualTo(64 + 6 + 5)
    }

    @Test
    fun unplayedHolesCountAsNetParAndTooFewHolesIsRejected() {
        val four = holes(scores = (15..18).associateWith { null })
        assertThat(Handicap.adjustedGross(four, courseHandicap = 18)).isEqualTo(72 + 4) // 4 × (par + 1 stroke)
        val five = holes(scores = (14..18).associateWith { null })
        assertThat(Handicap.adjustedGross(five, courseHandicap = 18)).isNull()
        val nine = holes(count = 9, scores = (8..9).associateWith { null })
        assertThat(Handicap.adjustedGross(nine, 0)).isEqualTo(36)
        assertThat(Handicap.adjustedGross(holes(count = 9, scores = (7..9).associateWith { null }), 0)).isNull()
    }

    @Test
    fun calculateGivesIndexFromThirdScore() {
        val r = Handicap.calculate(listOf(round(1, 10.0), round(2, 12.0)))
        assertThat(r.index).isNull()
        val r3 = Handicap.calculate(listOf(round(1, 10.0), round(2, 12.0), round(3, 14.0)))
        assertThat(r3.index).isEqualTo(8.0)
        assertThat(r3.history.map { it.index }).containsExactly(8.0)
        assertThat(r3.recent.map { it.value }).containsExactly(14.0, 12.0, 10.0).inOrder()
        assertThat(r3.used).containsExactly(2)
    }

    @Test
    fun ninesArePairedBeforeAnIndexExists() {
        val nine = { id: Long -> HandicapRound(id, id * day, holes(bogeys = 3, count = 9), courseRating = 36.0, slope = 113) }
        val r = Handicap.calculate(listOf(nine(1)))
        assertThat(r.all).isEmpty()
        assertThat(r.waitingNine).isEqualTo(1)
        val r2 = Handicap.calculate(listOf(nine(1), nine(2)))
        assertThat(r2.all.single().value).isEqualTo(6.0)
        assertThat(r2.all.single().roundIds).containsExactly(1L, 2L)
        assertThat(r2.all.single().adjustedGross).isEqualTo(78)
    }

    @Test
    fun nineUsesExpectedDifferentialOnceIndexExists() {
        val eighteen = listOf(round(1, 10.0), round(2, 10.0), round(3, 10.0)) // index 8.0
        val nine = HandicapRound(4, 4 * day, holes(bogeys = 2, count = 9), courseRating = 36.0, slope = 113)
        val r = Handicap.calculate(eighteen + nine)
        val d = r.all.first()
        assertThat(d.nineHole).isTrue()
        // 9-hole differential 2.0 + expected (8.0 × 0.52 + 1.2 = 5.36 → 5.4)
        assertThat(d.value).isEqualTo(7.4)
        assertThat(Handicap.expectedNine(8.0)).isEqualTo(5.4)
    }

    @Test
    fun softAndHardCaps() {
        assertThat(Handicap.applyCaps(12.0, 10.0)).isEqualTo(12.0 to false)
        assertThat(Handicap.applyCaps(13.0, 10.0)).isEqualTo(13.0 to false)
        assertThat(Handicap.applyCaps(14.0, 10.0)).isEqualTo(13.5 to true)
        assertThat(Handicap.applyCaps(17.0, 10.0)).isEqualTo(15.0 to true) // soft 15.0 = hard
        assertThat(Handicap.applyCaps(25.0, 10.0)).isEqualTo(15.0 to true)
    }

    @Test
    fun capsApplyAfterTwentyScoresUsingLowIndex() {
        val good = (1..20).map { round(it.toLong(), 10.0) } // index 10.0, the low
        val bad = (21..40).map { round(it.toLong(), 40.0) }
        val r = Handicap.calculate(good + bad)
        assertThat(r.lowIndex).isEqualTo(10.0)
        assertThat(r.index).isEqualTo(15.0)
        assertThat(r.capped).isTrue()
        assertThat(r.history.maxOf { it.index }).isAtMost(15.0)
    }

    @Test
    fun lowIndexOnlyLooksBackOneYear() {
        fun scenario(gapDays: Int): HandicapResult {
            val best = (1..20).map { round(it.toLong(), 5.0, dayNo = it) }
            val middle = (21..40).map { round(it.toLong(), 9.0, dayNo = 10 + it) }
            val worse = (41..60).map { round(it.toLong(), 20.0, dayNo = 10 + gapDays + it) }
            return Handicap.calculate(best + middle + worse)
        }
        assertThat(scenario(gapDays = 0).lowIndex).isEqualTo(5.0)
        // With a long break, the 5.0 is more than a year old and no longer the low.
        assertThat(scenario(gapDays = 400).lowIndex).isGreaterThan(5.0)
        assertThat(scenario(gapDays = 400).index!!).isGreaterThan(scenario(gapDays = 0).index!!)
    }

    @Test
    fun courseAndPlayingHandicap() {
        assertThat(Strokes.courseHandicap(12.4, 128, 71.3, 72)).isEqualTo(13) // 14.05 − 0.7 = 13.35
        assertThat(Strokes.nineHoleCourseHandicap(12.4, 128, 35.6, 36)).isEqualTo(7) // 7.02 − 0.4
        assertThat(Strokes.playingHandicap(13, 0.95)).isEqualTo(12)
        assertThat(Strokes.courseHandicap(-2.0, 113, 72.0, 72)).isEqualTo(-2)
    }

    @Test
    fun strokesGoToHardestHolesAndWrap() {
        val holes = (1..18).map { SiHole(it, 19 - it) } // hole 18 is the hardest
        val s = Strokes.received(20, holes)
        assertThat(s[18]).isEqualTo(2)
        assertThat(s[17]).isEqualTo(2)
        assertThat(s[16]).isEqualTo(1)
        assertThat(s.values.sum()).isEqualTo(20)
        val nine = (1..9).map { SiHole(it, it * 2) }
        assertThat(Strokes.received(3, nine).filterValues { it == 1 }.keys).containsExactly(1, 2, 3)
    }
}
