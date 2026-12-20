package app.parforall.domain.course

/** Editable form state for a course. Numbers stay as text until validated. */
data class CourseDraft(
    val id: Long = 0,
    val name: String = "",
    val location: String = "",
    val holeCount: Int = 18,
    val pars: List<Int> = List(18) { 4 },
    val strokeIndexes: List<String> = List(18) { (it + 1).toString() },
    val tees: List<TeeDraft> = listOf(TeeDraft(name = "White")),
) {
    fun withHoleCount(count: Int): CourseDraft {
        fun <T> fit(list: List<T>, default: (Int) -> T) = List(count) { i -> list.getOrElse(i) { default(i) } }
        return copy(
            holeCount = count,
            pars = fit(pars) { 4 },
            strokeIndexes = fit(strokeIndexes) { (it + 1).toString() },
            tees = tees.map { it.copy(yardages = fit(it.yardages) { "" }) },
        )
    }
}

data class TeeDraft(
    val id: Long = 0,
    val name: String = "",
    val color: Long = TeeColors.WHITE,
    val rating: String = "",
    val slope: String = "",
    val frontRating: String = "",
    val frontSlope: String = "",
    val backRating: String = "",
    val backSlope: String = "",
    val yardages: List<String> = List(18) { "" },
)

object TeeColors {
    const val WHITE = 0xFFFFFFFF
    const val YELLOW = 0xFFFDD835
    const val BLUE = 0xFF1E88E5
    const val RED = 0xFFE53935
    const val BLACK = 0xFF212121
    const val GOLD = 0xFFC9A227
    const val GREEN = 0xFF43A047
    const val SILVER = 0xFF9E9E9E

    val all = listOf(WHITE, YELLOW, BLUE, RED, BLACK, GOLD, GREEN, SILVER)

    fun forName(name: String): Long = when (name.trim().lowercase()) {
        "yellow" -> YELLOW
        "blue" -> BLUE
        "red" -> RED
        "black", "championship", "tips" -> BLACK
        "gold" -> GOLD
        "green" -> GREEN
        "silver", "gray", "grey" -> SILVER
        else -> WHITE
    }
}

/** Parses "70.1" or "70,1". Blank → null. */
fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()

fun parseWhole(text: String): Int? = text.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
