package app.parforall.domain.handicap

import app.parforall.domain.scoring.HoleResult

/** A finished round, as the handicap calculation needs it. */
data class HandicapRound(
    val id: Long,
    val dateMillis: Long,
    /** The holes of the round (9 or 18), with par, stroke index and strokes (null = not played). */
    val holes: List<HoleResult>,
    val courseRating: Double,
    val slope: Int,
)

data class Differential(
    val roundIds: List<Long>,
    val dateMillis: Long,
    val value: Double,
    val adjustedGross: Int,
    val nineHole: Boolean,
)

data class IndexPoint(val dateMillis: Long, val index: Double)

data class HandicapResult(
    /** Current handicap index, or null with fewer than 3 scores. */
    val index: Double?,
    /** The (up to) 20 most recent differentials, newest first. */
    val recent: List<Differential>,
    /** Every differential, newest first. */
    val all: List<Differential>,
    /** Positions in [recent] of the differentials that count toward the index. */
    val used: Set<Int>,
    val history: List<IndexPoint>,
    val lowIndex: Double?,
    val capped: Boolean,
    val skipped: List<Long>,
    /** A 9-hole round waiting for a second nine to pair with (before an index exists). */
    val waitingNine: Long? = null,
)

/**
 * World Handicap System calculation (unofficial estimate): net double bogey adjustment,
 * score differentials, best-of-20 table with adjustments for fewer scores, 9-hole scores via
 * the expected 9-hole differential (or paired when there's no index yet), and soft/hard caps.
 */
object Handicap {
    const val MAX_INDEX = 54.0
    private const val DAY = 24L * 60 * 60 * 1000

    /** How many of the lowest differentials count, and the adjustment, for [n] scores. */
    fun table(n: Int): Pair<Int, Double>? = when {
        n < 3 -> null
        n == 3 -> 1 to -2.0
        n == 4 -> 1 to -1.0
        n == 5 -> 1 to 0.0
        n == 6 -> 2 to -1.0
        n <= 8 -> 2 to 0.0
        n <= 11 -> 3 to 0.0
        n <= 14 -> 4 to 0.0
        n <= 16 -> 5 to 0.0
        n <= 18 -> 6 to 0.0
        n == 19 -> 7 to 0.0
        else -> 8 to 0.0
    }

    /** Index from differentials (newest first; only the 20 most recent are considered). */
    fun indexFrom(differentials: List<Double>): Double? {
        val recent = differentials.take(20)
        val (count, adj) = table(recent.size) ?: return null
        val avg = recent.sorted().take(count).average()
        return (avg + adj).round1().coerceAtMost(MAX_INDEX)
    }

    /**
     * Adjusted gross score: each hole is capped at net double bogey (par + 2 + strokes
     * received), or par + 5 without an index. Unplayed holes count as net par. Returns null
     * if too few holes were played (fewer than 14 of 18, or 7 of 9).
     */
    fun adjustedGross(holes: List<HoleResult>, courseHandicap: Int?): Int? {
        val played = holes.count { it.played }
        val needed = if (holes.size >= 18) 14 else 7
        if (played < needed) return null
        val strokes = courseHandicap?.let { ch -> Strokes.received(ch, holes.map { SiHole(it.number, it.strokeIndex) }) }
        return holes.sumOf { h ->
            val received = strokes?.get(h.number) ?: 0
            val s = h.strokes
            when {
                s == null -> h.par + received
                strokes == null -> minOf(s, h.par + 5)
                else -> minOf(s, h.par + 2 + received)
            }
        }
    }

    fun differential(adjustedGross: Int, rating: Double, slope: Int): Double =
        (113.0 / slope * (adjustedGross - rating)).round1()

    /** Expected 9-hole differential for an index (WHS 2024). */
    fun expectedNine(index: Double): Double = (index * 0.52 + 1.2).round1()

    fun calculate(rounds: List<HandicapRound>, startingIndex: Double? = null): HandicapResult {
        val diffs = mutableListOf<Differential>() // oldest first
        val history = mutableListOf<IndexPoint>()
        // Indexes calculated from 20+ scores: the low handicap index is taken from these.
        val established = mutableListOf<IndexPoint>()
        val skipped = mutableListOf<Long>()
        var index: Double? = null
        var pendingNine: Pair<HandicapRound, Pair<Int, Double>>? = null
        var capped = false

        for (r in rounds.sortedBy { it.dateMillis }) {
            val nine = r.holes.size <= 9
            val par = r.holes.sumOf { it.par }
            val before = index ?: startingIndex
            val ch = before?.let {
                if (nine) Strokes.nineHoleCourseHandicap(it, r.slope, r.courseRating, par)
                else Strokes.courseHandicap(it, r.slope, r.courseRating, par)
            }
            val ags = adjustedGross(r.holes, ch)
            if (ags == null || r.slope !in 55..155) { skipped += r.id; continue }

            val diff: Differential = if (!nine) {
                Differential(listOf(r.id), r.dateMillis, differential(ags, r.courseRating, r.slope), ags, false)
            } else {
                val nineDiff = (113.0 / r.slope * (ags - r.courseRating))
                if (before != null) {
                    Differential(listOf(r.id), r.dateMillis, (nineDiff + expectedNine(before)).round1(), ags, true)
                } else {
                    val p = pendingNine
                    if (p == null) { pendingNine = r to (ags to nineDiff); continue }
                    pendingNine = null
                    Differential(listOf(p.first.id, r.id), r.dateMillis, (p.second.second + nineDiff).round1(), p.second.first + ags, true)
                }
            }
            diffs += diff

            val newest = diffs.asReversed().map { it.value }
            var raw = indexFrom(newest)
            capped = false
            if (raw != null && diffs.size >= 20) {
                val low = established.filter { it.dateMillis >= r.dateMillis - 365 * DAY }.minOfOrNull { it.index }
                if (low != null) {
                    val (cappedValue, wasCapped) = applyCaps(raw, low)
                    raw = cappedValue
                    capped = wasCapped
                }
                established += IndexPoint(r.dateMillis, raw)
            }
            index = raw
            raw?.let { history += IndexPoint(r.dateMillis, it) }
        }

        val recent = diffs.asReversed().take(20)
        val used = table(recent.size)?.let { (count, _) ->
            recent.indices.sortedBy { recent[it].value }.take(count).toSet()
        }.orEmpty()
        val lastDate = rounds.maxOfOrNull { it.dateMillis } ?: 0
        val low = established.filter { it.dateMillis >= lastDate - 365 * DAY }.minOfOrNull { it.index }
        return HandicapResult(index, recent, diffs.asReversed().toList(), used, history, low, capped, skipped, pendingNine?.first?.id)
    }

    /**
     * Soft cap: the part of an increase above 3.0 over the low index is halved.
     * Hard cap: the index never rises more than 5.0 above the low index.
     */
    fun applyCaps(index: Double, low: Double): Pair<Double, Boolean> {
        val rise = index - low
        if (rise <= 3.0) return index to false
        val soft = low + 3.0 + (rise - 3.0) / 2
        return minOf(soft, low + 5.0).round1() to true
    }
}
