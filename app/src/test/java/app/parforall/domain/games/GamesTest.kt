package app.parforall.domain.games

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GamesTest {
    private val holes = (1..18).map { GameHole(it, 4, strokeIndex = it) }
    private val nine = holes.take(9)

    private fun p(pos: Int, name: String, scores: List<Int?>, hcp: Int? = null) =
        GamePlayer(pos, name, scores.mapIndexed { i, s -> i + 1 to s }.toMap(), hcp)

    private fun all(score: Int, n: Int = 18) = List(n) { score }

    @Test fun codecRoundTripsEveryGameAndToleratesJunk() {
        val games = listOf(
            Game.Stableford(net = false), Game.Skins(carryOver = false),
            Game.BestBall(listOf(0, 1), listOf(2, 3), scoring = Scoring.STROKE),
            Game.Nassau(listOf(0), listOf(1)),
            Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(0, 1, 2), listOf(3), scoring = Scoring.MATCH),
        )
        assertThat(GameCodec.decode(GameCodec.encode(games))).isEqualTo(games)
        assertThat(GameCodec.encode(emptyList())).isEmpty()
        assertThat(GameCodec.decode("")).isEmpty()
        assertThat(GameCodec.decode("{not json")).isEmpty()
    }

    @Test fun onlyOwnBallRoundsCount() {
        val four = Game.Scramble(ScrambleFormat.FOUR_PERSON, listOf(0, 1, 2, 3))
        val threeVOne = Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(1, 2, 3), listOf(0))
        val twoVTwo = Game.Scramble(ScrambleFormat.TWO_V_TWO, listOf(0, 1), listOf(2, 3))
        assertThat(GameCodec.ownBall(listOf(Game.Stableford(), Game.Skins()), 0)).isTrue()
        assertThat(GameCodec.ownBall(listOf(four), 0)).isFalse()
        assertThat(GameCodec.ownBall(listOf(twoVTwo), 3)).isFalse()
        // In 3 v 1 the single player plays their own ball the whole time.
        assertThat(GameCodec.ownBall(listOf(threeVOne), 0)).isTrue()
        assertThat(GameCodec.ownBall(listOf(threeVOne), 1)).isFalse()
    }

    @Test fun stablefordPoints() {
        assertThat(GameEngine.stablefordPoints(4, 4)).isEqualTo(2)
        assertThat(GameEngine.stablefordPoints(3, 4)).isEqualTo(3)
        assertThat(GameEngine.stablefordPoints(2, 4)).isEqualTo(4)
        assertThat(GameEngine.stablefordPoints(6, 4)).isEqualTo(0)
        assertThat(GameEngine.stablefordPoints(9, 4)).isEqualTo(0)
        assertThat(GameEngine.stablefordPoints(5, 4, strokesReceived = 1)).isEqualTo(2)
    }

    @Test fun stablefordGrossAndNet() {
        val players = listOf(p(0, "Ann", all(4)), p(1, "Bo", all(5), hcp = 19))
        assertThat(GameEngine.stablefordTotals(Game.Stableford(net = false), holes, players)).containsExactly(0, 36, 1, 18)
        // 19 × 0.95 = 18.05 → 18 strokes: one per hole → net par everywhere.
        assertThat(GameEngine.stablefordTotals(Game.Stableford(net = true), holes, players)).containsExactly(0, 36, 1, 36)
        val s = GameEngine.status(Game.Stableford(net = false), holes, players)
        assertThat(s.headline).isEqualTo("Ann 36 · Bo 18")
    }

    @Test fun skinsWithCarryOver() {
        val a = p(0, "Ann", listOf(4, 4, 3, 5) + all(4, 14))
        val b = p(1, "Bo", listOf(4, 5, 4, 4) + all(4, 14))
        val c = p(2, "Cy", listOf(4, 4, 5, 5) + all(4, 14))
        val r = GameEngine.skins(Game.Skins(net = false), holes.take(4), listOf(a, b, c))
        // Hole 1 tie (carry), hole 2 Ann & Cy tie (carry), hole 3 Ann wins 3, hole 4 Bo wins 1.
        assertThat(r.won).containsExactly(GameEngine.Skin(3, 0, 3), GameEngine.Skin(4, 1, 1)).inOrder()
        assertThat(r.totals()).containsExactly(0, 3, 1, 1)
        assertThat(r.carried).isEqualTo(0)
        val noCarry = GameEngine.skins(Game.Skins(net = false, carryOver = false), holes.take(4), listOf(a, b, c))
        assertThat(noCarry.won.map { it.value }).containsExactly(1, 1)
    }

    @Test fun skinsStopAtFirstIncompleteHoleAndUseNetOffTheLow() {
        val a = p(0, "Ann", listOf(4, null, 3) + all(4, 15), hcp = 2)
        val b = p(1, "Bo", listOf(5, 4, 3) + all(4, 15), hcp = 3)
        // Bo gets 1 stroke (3 − 2) on stroke index 1: net 4 ties Ann.
        val r = GameEngine.skins(Game.Skins(net = true), holes, listOf(a, b))
        assertThat(r.won).isEmpty()
        assertThat(r.carried).isEqualTo(1)
        assertThat(GameEngine.status(Game.Skins(), holes, listOf(a, b)).lines).contains("1 carried over")
    }

    @Test fun matchPlayStatusLines() {
        fun c(m: Int, played: Int, rem: Int) = GameEngine.describe(Contest(m, played, rem, Scoring.MATCH), "Ann", "Bo")
        assertThat(c(0, 0, 18)).isEqualTo("Not started")
        assertThat(c(2, 7, 11)).isEqualTo("Ann 2 up thru 7")
        assertThat(c(-1, 5, 13)).isEqualTo("Bo 1 up thru 5")
        assertThat(c(0, 9, 9)).isEqualTo("All square thru 9")
        assertThat(c(3, 15, 3)).isEqualTo("Ann 3 up (dormie)")
        assertThat(c(4, 15, 3)).isEqualTo("Ann won 4 & 3")
        assertThat(c(1, 18, 0)).isEqualTo("Ann won 1 up")
        assertThat(c(0, 18, 0)).isEqualTo("Halved")
        fun s(m: Int, played: Int, rem: Int) = GameEngine.describe(Contest(m, played, rem, Scoring.STROKE), "Ann", "Bo")
        assertThat(s(-3, 18, 0)).isEqualTo("Bo won by 3")
        assertThat(s(2, 9, 9)).isEqualTo("Ann by 2 thru 9")
        assertThat(s(0, 18, 0)).isEqualTo("Tied")
    }

    @Test fun singlesMatchNetOffTheLow() {
        val a = p(0, "Ann", all(4), hcp = 4)
        val b = p(1, "Bo", all(5), hcp = 22) // gets 18 strokes off Ann: net 4 everywhere
        assertThat(GameEngine.status(Game.BestBall(listOf(0), listOf(1)), holes, listOf(a, b)).headline).isEqualTo("Halved")
        assertThat(GameEngine.status(Game.BestBall(listOf(0), listOf(1), net = false), holes, listOf(a, b)).headline)
            .isEqualTo("Ann won 10 & 8")
    }

    @Test fun bestBallTwoVTwoMatchAndStroke() {
        val ann = p(0, "Ann", listOf(4, 5, 4) + all(4, 15))
        val sam = p(1, "Sam", listOf(5, 4, 5) + all(4, 15))
        val bo = p(2, "Bo", listOf(4, 4, 3) + all(5, 15))
        val cy = p(3, "Cy", listOf(5, 5, 5) + all(5, 15))
        val g = Game.BestBall(listOf(0, 1), listOf(2, 3), net = false)
        // Best balls: A 4,4,4,4… B 4,4,3,5…: holes 1-2 halved, 3 B, 4-18 A → A wins 14 & … decided early.
        val (a, b) = GameEngine.sides(g.sideA, g.sideB, listOf(ann, sam, bo, cy).associateBy { it.position }, holes, false, 1.0)
        assertThat(a.name).isEqualTo("Ann & Sam")
        assertThat(a.scores[2]).isEqualTo(4)
        val first5 = GameEngine.contest(a.scores, b.scores, holes.take(5), Scoring.MATCH)
        assertThat(first5.margin).isEqualTo(1) // −1 on 3, +1 on 4, +1 on 5
        val stroke = GameEngine.contest(a.scores, b.scores, holes, Scoring.STROKE)
        assertThat(stroke.margin).isEqualTo(15 - 1)
        // A side's hole counts only when both partners have finished it.
        val partial = GameEngine.sides(listOf(0, 1), listOf(2, 3), mapOf(0 to ann, 1 to sam.copy(scores = mapOf(1 to 4)), 2 to bo, 3 to cy), holes, false, 1.0)
        assertThat(partial.first.scores[2]).isNull()
    }

    @Test fun nassauHasThreeBets() {
        val a = p(0, "Ann", all(4, 9) + all(5, 9))
        val b = p(1, "Bo", all(5, 9) + all(4, 9))
        val s = GameEngine.status(Game.Nassau(listOf(0), listOf(1), net = false), holes, listOf(a, b))
        assertThat(s.lines).containsExactly("Front: Ann won 5 & 4", "Back: Bo won 5 & 4", "Overall: Halved").inOrder()
        val nineOnly = GameEngine.status(Game.Nassau(listOf(0), listOf(1), net = false), nine, listOf(a, b))
        assertThat(nineOnly.lines).hasSize(2)
    }

    @Test fun scrambleTeamHandicaps() {
        assertThat(Allowances.scrambleTeam(listOf(20, 4, 12, 8))).isEqualTo(6) // 4×.25 + 8×.2 + 12×.15 + 20×.1 = 6.4
        assertThat(Allowances.scrambleTeam(listOf(10, 20, 30))).isEqualTo(10)    // 10×.3 + 20×.2 + 30×.1
        assertThat(Allowances.scrambleTeam(listOf(10, 20))).isEqualTo(7)         // 10×.35 + 20×.15 = 6.5 → 7
        assertThat(Allowances.scrambleTeam(listOf(10, null))).isNull()
    }

    @Test fun fourPersonScrambleAgainstTheCourse() {
        val team = (0..3).map { i -> p(i, "P$i", if (i == 0) listOf(3, 4, 3) + List(15) { null } else List(18) { null }, hcp = 10) }
        val s = GameEngine.status(Game.Scramble(ScrambleFormat.FOUR_PERSON, listOf(0, 1, 2, 3)), holes, team)
        assertThat(s.headline).isEqualTo("−2 thru 3")
        // Net: team handicap 10×(.25+.2+.15+.1) = 7 → 1 stroke on each of holes 1–3 played.
        val net = GameEngine.status(Game.Scramble(ScrambleFormat.FOUR_PERSON, listOf(0, 1, 2, 3), net = true), holes, team)
        assertThat(net.headline).isEqualTo("−5 thru 3")
        assertThat(net.lines).containsExactly("Team handicap 7")
    }

    @Test fun twoVTwoAndThreeVOneScrambles() {
        val ann = p(0, "Ann", all(4)); val sam = p(1, "Sam", List(18) { null })
        val bo = p(2, "Bo", all(5)); val cy = p(3, "Cy", List(18) { null })
        val ps = listOf(ann, sam, bo, cy)
        val two = Game.Scramble(ScrambleFormat.TWO_V_TWO, listOf(0, 1), listOf(2, 3), scoring = Scoring.STROKE)
        assertThat(GameEngine.status(two, holes, ps).headline).isEqualTo("Ann & Sam won by 18")
        val match = two.copy(scoring = Scoring.MATCH)
        assertThat(GameEngine.status(match, holes, ps).headline).isEqualTo("Ann & Sam won 10 & 8")
        // 3 v 1: team Ann/Sam/Bo share Ann's entered score; Cy plays alone.
        val solo = p(3, "Cy", all(4))
        val threeVOne = Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(0, 1, 2), listOf(3))
        assertThat(GameEngine.status(threeVOne, holes, listOf(ann, sam, bo.copy(scores = emptyMap()), solo)).headline).isEqualTo("Tied")
    }

    @Test fun threeVOneNetUsesTeamAllowanceAgainstPlayersHandicap() {
        val team = listOf(p(0, "A", all(4), 12), p(1, "B", List(18) { null }, 18), p(2, "C", List(18) { null }, 24))
        val solo = p(3, "D", all(5), hcp = 18)
        // Team: 12×.3+18×.2+24×.1 = 9.6 → 10; solo 18 → solo gets 8 strokes.
        val g = Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(0, 1, 2), listOf(3), net = true, scoring = Scoring.STROKE)
        val s = GameEngine.status(g, holes, team + solo)
        assertThat(s.lines).containsExactly("Handicaps: A & B & C 10, D 18")
        assertThat(s.headline).isEqualTo("A & B & C won by 10") // 18 − 8
    }
}
