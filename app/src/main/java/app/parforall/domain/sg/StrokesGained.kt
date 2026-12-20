package app.parforall.domain.sg

import kotlin.math.max

enum class SgCategory(val label: String) {
    OFF_THE_TEE("Off the tee"),
    APPROACH("Approach"),
    AROUND_GREEN("Around the green"),
    PUTTING("Putting"),
}

/** A tracked full shot: its lie and distance to the hole (yards) when played. */
data class SgShot(val lie: SgLie, val yards: Double)

/**
 * One hole for strokes gained. [shots] are the tracked shots before reaching the green, in
 * order. [strokes] and [putts] come from the scorecard; [firstPuttFeet] is optional.
 */
data class SgHole(
    val par: Int,
    val strokes: Int?,
    val putts: Int?,
    val firstPuttFeet: Int? = null,
    val penalties: Int = 0,
    val shots: List<SgShot> = emptyList(),
)

data class SgResult(val totals: Map<SgCategory, Double>, val shots: Map<SgCategory, Int>) {
    val total: Double get() = totals.values.sum()
    operator fun plus(o: SgResult): SgResult {
        val keys = shots.keys + o.shots.keys
        return SgResult(
            keys.associateWith { (totals[it] ?: 0.0) + (o.totals[it] ?: 0.0) },
            keys.associateWith { (shots[it] ?: 0) + (o.shots[it] ?: 0) },
        )
    }

    companion object {
        val EMPTY = SgResult(emptyMap(), emptyMap())
    }
}

object StrokesGained {
    /** Shots this close (yards) and off the green count as "around the green". */
    const val AROUND_GREEN_YARDS = 30.0

    fun category(shot: SgShot, par: Int, first: Boolean): SgCategory = when {
        shot.lie == SgLie.GREEN -> SgCategory.PUTTING
        first && shot.lie == SgLie.TEE && par > 3 -> SgCategory.OFF_THE_TEE
        shot.yards <= AROUND_GREEN_YARDS -> SgCategory.AROUND_GREEN
        else -> SgCategory.APPROACH
    }

    /**
     * Typical first-putt distance (feet) after an approach from [yards], used when you didn't
     * enter it: about 6% of the distance, at least 4 feet.
     */
    fun typicalFirstPutt(yards: Double): Double = max(4.0, yards * 3 * 0.06)

    /**
     * Strokes gained for one hole. Each tracked shot gains (expected before − expected after − 1).
     * The shot that reached the green ends at the first putt (entered, or typical). Putting
     * gains (expected from the first putt − putts). Penalty strokes are charged to the last
     * full shot, since the app doesn't record which shot they followed. Holes without strokes
     * and putts give nothing; shots are only used when the marks match the strokes taken.
     */
    fun hole(h: SgHole): SgResult {
        val strokes = h.strokes ?: return SgResult.EMPTY
        val putts = h.putts ?: return SgResult.EMPTY
        val totals = mutableMapOf<SgCategory, Double>()
        val counts = mutableMapOf<SgCategory, Int>()
        fun add(c: SgCategory, v: Double) {
            totals[c] = (totals[c] ?: 0.0) + v
            counts[c] = (counts[c] ?: 0) + 1
        }

        val full = h.shots.filter { it.lie != SgLie.GREEN }
        val puttFeet: Double? = h.firstPuttFeet?.toDouble()
            ?: full.lastOrNull()?.let { typicalFirstPutt(it.yards) }
        // Shots tracked must match the strokes before putting, or the hole is too uncertain.
        val tracked = full.isNotEmpty() && full.size + h.penalties == strokes - putts
        if (tracked) {
            full.forEachIndexed { i, s ->
                val before = Baseline.expected(s.lie, s.yards)
                val after = when {
                    i + 1 < full.size -> full[i + 1].let { Baseline.expected(it.lie, it.yards) }
                    putts == 0 -> 0.0
                    else -> Baseline.expected(SgLie.GREEN, puttFeet!!)
                }
                val penalty = if (i == full.lastIndex) h.penalties else 0
                add(category(s, h.par, first = i == 0), before - after - 1 - penalty)
            }
        }
        if (putts > 0 && puttFeet != null && (tracked || h.firstPuttFeet != null)) {
            add(SgCategory.PUTTING, Baseline.expected(SgLie.GREEN, puttFeet) - putts)
        }
        return SgResult(totals, counts)
    }

    fun round(holes: List<SgHole>): SgResult = holes.fold(SgResult.EMPTY) { acc, h -> acc + hole(h) }
}
