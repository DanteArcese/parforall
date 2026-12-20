package app.parforall.domain.handicap

import kotlin.math.abs
import kotlin.math.roundToInt

/** A hole for handicap-stroke allocation. */
data class SiHole(val number: Int, val strokeIndex: Int)

object Strokes {
    /**
     * Handicap strokes received on each hole. Strokes go to the hardest holes first (lowest
     * stroke index), wrapping around for handicaps above the number of holes. A plus
     * handicap (negative) gives strokes back on the easiest holes first (shown as negatives).
     * For a nine, holes are ranked by stroke index within the nine.
     */
    fun received(handicap: Int, holes: List<SiHole>): Map<Int, Int> {
        if (holes.isEmpty()) return emptyMap()
        val ranked = holes.sortedWith(compareBy({ it.strokeIndex }, { it.number }))
        val n = ranked.size
        val result = holes.associate { it.number to 0 }.toMutableMap()
        if (handicap >= 0) {
            val base = handicap / n
            val extra = handicap % n
            ranked.forEachIndexed { i, h -> result[h.number] = base + if (i < extra) 1 else 0 }
        } else {
            val back = abs(handicap)
            val base = back / n
            val extra = back % n
            ranked.reversed().forEachIndexed { i, h -> result[h.number] = -(base + if (i < extra) 1 else 0) }
        }
        return result
    }

    /** WHS course handicap: index × slope / 113 + (rating − par), rounded. */
    fun courseHandicap(index: Double, slope: Int, rating: Double, par: Int): Int =
        (index * slope / 113.0 + (rating - par)).roundHalfUp()

    /** Course handicap for nine holes uses half the index. */
    fun nineHoleCourseHandicap(index: Double, slope: Int, rating: Double, par: Int): Int =
        ((index / 2) * slope / 113.0 + (rating - par)).roundHalfUp()

    /** Playing handicap = course handicap × allowance (e.g. 0.95), rounded. */
    fun playingHandicap(courseHandicap: Int, allowance: Double = 1.0): Int = (courseHandicap * allowance).roundHalfUp()

    private fun Double.roundHalfUp(): Int = if (this >= 0) (this + 0.5).toInt() else -((-this) + 0.5).toInt()
}

internal fun Double.round1(): Double = (this * 10).roundToInt() / 10.0
