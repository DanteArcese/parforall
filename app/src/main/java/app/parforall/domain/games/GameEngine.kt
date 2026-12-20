package app.parforall.domain.games

import app.parforall.domain.handicap.SiHole
import app.parforall.domain.handicap.Strokes
import kotlin.math.abs
import kotlin.math.roundToInt

data class GameHole(val number: Int, val par: Int, val strokeIndex: Int)

/** A player as games see them: scores by hole number and the playing handicap for the round. */
data class GamePlayer(val position: Int, val name: String, val scores: Map<Int, Int?>, val playingHandicap: Int? = null)

/** What to show for a game: a one-line headline and detail lines. */
data class GameStatus(val title: String, val headline: String, val lines: List<String> = emptyList())

/** Result of a head-to-head contest over some holes. */
data class Contest(
    /** Positive: side A ahead (holes up, or strokes fewer); negative: side B. */
    val margin: Int,
    val played: Int,
    val remaining: Int,
    val scoring: Scoring,
) {
    val decided: Boolean get() = scoring == Scoring.MATCH && remaining > 0 && abs(margin) > remaining
    val finished: Boolean get() = remaining == 0 || decided
}

object Allowances {
    const val STABLEFORD = 0.95
    const val FOUR_BALL = 0.90
    val SCRAMBLE = mapOf(4 to listOf(0.25, 0.20, 0.15, 0.10), 3 to listOf(0.30, 0.20, 0.10), 2 to listOf(0.35, 0.15))

    /** Team handicap for a scramble: lowest handicap gets the largest share. Null if anyone lacks one. */
    fun scrambleTeam(handicaps: List<Int?>): Int? {
        if (handicaps.any { it == null }) return null
        val shares = SCRAMBLE[handicaps.size] ?: return null
        return handicaps.filterNotNull().sorted().zip(shares) { h, s -> h * s }.sum().roundToInt()
    }
}

object GameEngine {
    fun status(game: Game, holes: List<GameHole>, players: List<GamePlayer>): GameStatus {
        val byPos = players.associateBy { it.position }
        return when (game) {
            is Game.Stableford -> stablefordStatus(game, holes, players)
            is Game.Skins -> skinsStatus(game, holes, players)
            is Game.BestBall -> {
                val (a, b) = sides(game.sideA, game.sideB, byPos, holes, game.net, if (game.sideA.size > 1) Allowances.FOUR_BALL else 1.0)
                val c = contest(a.scores, b.scores, holes, game.scoring)
                GameStatus(game.label, describe(c, a.name, b.name))
            }
            is Game.Nassau -> nassauStatus(game, holes, byPos)
            is Game.Scramble -> scrambleStatus(game, holes, byPos)
        }
    }

    // ---- Stableford ----

    /** Stableford points: 2 for par, one more per stroke better, one fewer per stroke worse, never below 0. */
    fun stablefordPoints(score: Int, par: Int, strokesReceived: Int = 0): Int = maxOf(0, 2 + par + strokesReceived - score)

    fun stablefordTotals(game: Game.Stableford, holes: List<GameHole>, players: List<GamePlayer>): Map<Int, Int> =
        players.associate { p ->
            val strokes = if (game.net) received(p.playingHandicap?.let { (it * Allowances.STABLEFORD).roundToInt() }, holes) else emptyMap()
            p.position to holes.sumOf { h -> p.scores[h.number]?.let { stablefordPoints(it, h.par, strokes[h.number] ?: 0) } ?: 0 }
        }

    private fun stablefordStatus(game: Game.Stableford, holes: List<GameHole>, players: List<GamePlayer>): GameStatus {
        val totals = stablefordTotals(game, holes, players)
        val ranked = players.sortedByDescending { totals[it.position] }
        return GameStatus(game.label, ranked.joinToString(" · ") { "${it.name} ${totals[it.position]}" })
    }

    // ---- Skins ----

    data class Skin(val hole: Int, val position: Int, val value: Int)
    data class SkinsResult(val won: List<Skin>, val carried: Int) {
        fun totals(): Map<Int, Int> = won.groupBy { it.position }.mapValues { (_, s) -> s.sumOf { it.value } }
    }

    /**
     * The lowest score on a hole wins a skin; a tie carries the skin to the next hole (or is
     * dropped without carry-over). Holes are settled in order, once everyone has a score.
     */
    fun skins(game: Game.Skins, holes: List<GameHole>, players: List<GamePlayer>): SkinsResult {
        val strokes = players.associate { p -> p.position to if (game.net) received(p.playingHandicap?.let { it - lowest(players) }, holes) else emptyMap() }
        val won = mutableListOf<Skin>()
        var pot = 1
        for (h in holes) {
            val scores = players.map { p -> p.position to p.scores[h.number]?.let { it - (strokes[p.position]?.get(h.number) ?: 0) } }
            if (scores.any { it.second == null }) break
            val best = scores.minOf { it.second!! }
            val winners = scores.filter { it.second == best }
            if (winners.size == 1) {
                won += Skin(h.number, winners.single().first, pot)
                pot = 1
            } else if (game.carryOver) pot++
        }
        return SkinsResult(won, pot - 1)
    }

    private fun skinsStatus(game: Game.Skins, holes: List<GameHole>, players: List<GamePlayer>): GameStatus {
        val r = skins(game, holes, players)
        val t = r.totals()
        val headline = players.sortedByDescending { t[it.position] ?: 0 }.joinToString(" · ") { "${it.name} ${t[it.position] ?: 0}" }
        val lines = r.won.map { s -> "Hole ${s.hole}: ${players.first { it.position == s.position }.name}" + if (s.value > 1) " (${s.value} skins)" else "" }
        return GameStatus(game.label, headline, lines + listOfNotNull(if (r.carried > 0) "${r.carried} carried over" else null))
    }

    // ---- Head to head ----

    /** A side's score per hole (null until every member needed has scored). */
    data class Side(val name: String, val scores: Map<Int, Int?>)

    /**
     * Best-ball sides. With [net], each player gets strokes off the lowest handicap in the game
     * (after [allowance]), by stroke index.
     */
    fun sides(
        a: List<Int>, b: List<Int>, byPos: Map<Int, GamePlayer>, holes: List<GameHole>, net: Boolean, allowance: Double,
    ): Pair<Side, Side> {
        val all = (a + b).mapNotNull { byPos[it] }
        val adjusted = all.associate { it.position to it.playingHandicap?.let { h -> (h * allowance).roundToInt() } }
        val low = adjusted.values.filterNotNull().minOrNull() ?: 0
        val strokes = all.associate { p -> p.position to if (net) received(adjusted[p.position]?.let { it - low }, holes) else emptyMap() }
        fun side(members: List<Int>): Side {
            val ps = members.mapNotNull { byPos[it] }
            return Side(
                ps.joinToString(" & ") { it.name },
                holes.associate { h ->
                    val nets = ps.map { p -> p.scores[h.number]?.let { it - (strokes[p.position]?.get(h.number) ?: 0) } }
                    // Best ball: the hole counts once every member has finished it.
                    h.number to if (nets.any { it == null }) null else nets.minOf { it!! }
                },
            )
        }
        return side(a) to side(b)
    }

    /** Head-to-head over [holes]: holes won (match play) or total strokes (stroke play). */
    fun contest(a: Map<Int, Int?>, b: Map<Int, Int?>, holes: List<GameHole>, scoring: Scoring): Contest {
        var margin = 0
        var played = 0
        for (h in holes) {
            val sa = a[h.number] ?: continue
            val sb = b[h.number] ?: continue
            played++
            margin += if (scoring == Scoring.MATCH) sa.compareTo(sb).let { -it.coerceIn(-1, 1) } else sb - sa
            // A match ends as soon as one side is up by more holes than are left.
            if (scoring == Scoring.MATCH && abs(margin) > holes.size - played) break
        }
        return Contest(margin, played, holes.size - played, scoring)
    }

    /** "Ann 2 up thru 7", "Ann won 3 & 2", "All square", "Bo by 3 strokes"… */
    fun describe(c: Contest, a: String, b: String): String {
        val leader = if (c.margin > 0) a else b
        val m = abs(c.margin)
        if (c.played == 0) return "Not started"
        return when (c.scoring) {
            Scoring.MATCH -> when {
                c.decided -> "$leader won $m & ${c.remaining}"
                c.remaining == 0 && m == 0 -> "Halved"
                c.remaining == 0 -> "$leader won $m up"
                m == 0 -> "All square thru ${c.played}"
                m == c.remaining -> "$leader $m up (dormie)"
                else -> "$leader $m up thru ${c.played}"
            }
            Scoring.STROKE -> when {
                m == 0 -> if (c.remaining == 0) "Tied" else "Level thru ${c.played}"
                c.remaining == 0 -> "$leader won by $m"
                else -> "$leader by $m thru ${c.played}"
            }
        }
    }

    private fun nassauStatus(game: Game.Nassau, holes: List<GameHole>, byPos: Map<Int, GamePlayer>): GameStatus {
        val (a, b) = sides(game.sideA, game.sideB, byPos, holes, game.net, if (game.sideA.size > 1) Allowances.FOUR_BALL else 1.0)
        val front = holes.filter { it.number <= 9 }
        val back = holes.filter { it.number > 9 }
        val parts = listOfNotNull(
            front.takeIf { it.isNotEmpty() }?.let { "Front: " + describe(contest(a.scores, b.scores, it, game.scoring), a.name, b.name) },
            back.takeIf { it.isNotEmpty() }?.let { "Back: " + describe(contest(a.scores, b.scores, it, game.scoring), a.name, b.name) },
            "Overall: " + describe(contest(a.scores, b.scores, holes, game.scoring), a.name, b.name),
        )
        return GameStatus(game.label, parts.last(), parts)
    }

    // ---- Scramble ----

    /** A scramble team's score per hole: the score entered for any member. */
    fun teamScores(members: List<GamePlayer>, holes: List<GameHole>): Map<Int, Int?> =
        holes.associate { h -> h.number to members.firstNotNullOfOrNull { it.scores[h.number] } }

    private fun scrambleStatus(game: Game.Scramble, holes: List<GameHole>, byPos: Map<Int, GamePlayer>): GameStatus {
        val teamA = game.sideA.mapNotNull { byPos[it] }
        val nameA = teamA.joinToString(" & ") { it.name }
        val hcpA = Allowances.scrambleTeam(teamA.map { it.playingHandicap })
        val par = holes.associate { it.number to it.par }
        if (game.format == ScrambleFormat.FOUR_PERSON) {
            val scores = teamScores(teamA, holes)
            val played = scores.filterValues { it != null }
            val gross = played.values.sumOf { it!! }
            val toPar = gross - played.keys.sumOf { par.getValue(it) }
            val netStrokes = if (game.net && hcpA != null) received(hcpA, holes).filterKeys { it in played }.values.sum() else 0
            val headline = if (played.isEmpty()) "Not started" else "${signed(toPar - netStrokes)} thru ${played.size}"
            return GameStatus(game.label, headline, listOfNotNull(hcpA?.takeIf { game.net }?.let { "Team handicap $it" }))
        }
        val sideB = game.sideB.mapNotNull { byPos[it] }
        val nameB = sideB.joinToString(" & ") { it.name }
        val hcpB = if (game.format == ScrambleFormat.TWO_V_TWO) Allowances.scrambleTeam(sideB.map { it.playingHandicap }) else sideB.singleOrNull()?.playingHandicap
        val scoresA = teamScores(teamA, holes)
        val scoresB = if (game.format == ScrambleFormat.TWO_V_TWO) teamScores(sideB, holes) else holes.associate { h -> h.number to sideB.singleOrNull()?.scores?.get(h.number) }
        val (adjA, adjB) = if (game.net && hcpA != null && hcpB != null) {
            val low = minOf(hcpA, hcpB)
            received(hcpA - low, holes) to received(hcpB - low, holes)
        } else emptyMap<Int, Int>() to emptyMap()
        val c = contest(
            scoresA.mapValues { (n, s) -> s?.minus(adjA[n] ?: 0) },
            scoresB.mapValues { (n, s) -> s?.minus(adjB[n] ?: 0) },
            holes, game.scoring,
        )
        val lines = listOfNotNull(
            if (game.net && hcpA != null && hcpB != null) "Handicaps: $nameA $hcpA, $nameB $hcpB" else null,
        )
        return GameStatus(game.label, describe(c, nameA, nameB), lines)
    }

    // ---- helpers ----

    private fun lowest(players: List<GamePlayer>): Int = players.mapNotNull { it.playingHandicap }.minOrNull() ?: 0

    fun received(handicap: Int?, holes: List<GameHole>): Map<Int, Int> =
        if (handicap == null || handicap == 0) emptyMap() else Strokes.received(handicap, holes.map { SiHole(it.number, it.strokeIndex) })

    private fun signed(v: Int) = when {
        v > 0 -> "+$v"
        v < 0 -> "−${-v}"
        else -> "E"
    }
}
