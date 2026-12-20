package app.parforall.domain.scoring

/** Which holes of the course a round covers (mirrors the stored enum without Android deps). */
enum class HoleRange { ALL, FRONT_NINE, BACK_NINE }

enum class Fairway { HIT, LEFT, RIGHT, SHORT, LONG }

/** One player's result on one hole, as entered. */
data class HoleResult(
    val number: Int,
    val par: Int,
    val strokeIndex: Int = number,
    val strokes: Int? = null,
    val putts: Int? = null,
    val fairway: Fairway? = null,
    val penalties: Int = 0,
    val sandShots: Int = 0,
) {
    val played: Boolean get() = strokes != null
    val toPar: Int? get() = strokes?.let { it - par }

    /** Green in regulation: on the green in par − 2 strokes or fewer. Needs strokes and putts. */
    val gir: Boolean? get() {
        val s = strokes ?: return null
        val p = putts ?: return null
        return s - p <= par - 2
    }
}

object Scoring {
    /** Hole numbers played for [range] on a course with [courseHoles] holes. */
    fun holes(range: HoleRange, courseHoles: Int): List<Int> = when {
        courseHoles <= 9 -> (1..courseHoles).toList()
        range == HoleRange.FRONT_NINE -> (1..9).toList()
        range == HoleRange.BACK_NINE -> (10..18).toList()
        else -> (1..courseHoles).toList()
    }

    fun strokes(results: List<HoleResult>): Int = results.sumOf { it.strokes ?: 0 }

    /** Score relative to par over the holes that have a score. */
    fun toPar(results: List<HoleResult>): Int = results.filter { it.played }.sumOf { it.strokes!! - it.par }

    fun par(results: List<HoleResult>): Int = results.sumOf { it.par }

    fun out(results: List<HoleResult>) = results.filter { it.number in 1..9 }
    fun inn(results: List<HoleResult>) = results.filter { it.number in 10..18 }

    fun isComplete(results: List<HoleResult>): Boolean = results.isNotEmpty() && results.all { it.played }

    /** "E", "+3", "−2". */
    fun formatToPar(value: Int): String = when {
        value == 0 -> "E"
        value > 0 -> "+$value"
        else -> "−${-value}"
    }

    fun scoreName(strokes: Int, par: Int): String = when {
        strokes == 1 -> "Hole in one"
        strokes - par <= -3 -> "Albatross"
        strokes - par == -2 -> "Eagle"
        strokes - par == -1 -> "Birdie"
        strokes - par == 0 -> "Par"
        strokes - par == 1 -> "Bogey"
        strokes - par == 2 -> "Double bogey"
        strokes - par == 3 -> "Triple bogey"
        else -> "+${strokes - par}"
    }

    /** First tap on an empty score fills in par; later taps step by one (minimum 1). */
    fun stepStrokes(current: Int?, par: Int, delta: Int): Int =
        if (current == null) (if (delta < 0) par - 1 else par).coerceAtLeast(1)
        else (current + delta).coerceIn(1, 20)

    /** Putts can't exceed strokes. */
    fun stepPutts(current: Int?, strokes: Int?, delta: Int): Int {
        val max = strokes ?: 10
        return if (current == null) (if (delta < 0) 1 else 2).coerceAtMost(max).coerceAtLeast(0)
        else (current + delta).coerceIn(0, max)
    }
}
