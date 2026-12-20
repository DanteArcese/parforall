package app.parforall.domain.course

/** Checks a [CourseDraft] and returns problems in plain words. Empty list = valid. */
object CourseValidator {
    const val MIN_SLOPE = 55
    const val MAX_SLOPE = 155

    fun validate(d: CourseDraft): List<String> = buildList {
        if (d.name.isBlank()) add("Give the course a name.")
        if (d.holeCount != 9 && d.holeCount != 18) add("A course has 9 or 18 holes.")
        d.pars.forEachIndexed { i, par ->
            if (par !in 3..6) add("Hole ${i + 1}: par must be between 3 and 6.")
        }
        validateStrokeIndexes(d)?.let(::add)
        if (d.tees.isEmpty()) add("Add at least one set of tees.")
        val names = d.tees.map { it.name.trim().lowercase() }
        if (names.size != names.toSet().size) add("Each set of tees needs a different name.")
        d.tees.forEach { tee -> addAll(validateTee(tee, d.holeCount)) }
    }

    private fun validateStrokeIndexes(d: CourseDraft): String? {
        val values = d.strokeIndexes.map { parseWhole(it) }
        if (values.any { it == null }) return "Every hole needs a stroke index."
        val ints = values.filterNotNull()
        val expected = (1..d.holeCount).toSet()
        // 9-hole courses may use 1–9, or the odd/even numbers of an 18-hole card.
        val ok = ints.toSet() == expected ||
            (d.holeCount == 9 && ints.toSet().size == 9 && ints.all { it in 1..18 })
        return if (ok) null else "Stroke indexes must use each number 1–${d.holeCount} once."
    }

    private fun validateTee(t: TeeDraft, holeCount: Int): List<String> = buildList {
        val label = t.name.ifBlank { "Unnamed" }
        if (t.name.isBlank()) add("Every set of tees needs a name.")
        val ratingRange = if (holeCount == 9) 20.0..45.0 else 45.0..85.0
        checkRating(t.rating, ratingRange, "$label tees: course rating")?.let(::add)
        checkSlope(t.slope, "$label tees: slope")?.let(::add)
        if (holeCount == 18) {
            checkRating(t.frontRating, 20.0..45.0, "$label tees: front 9 rating")?.let(::add)
            checkSlope(t.frontSlope, "$label tees: front 9 slope")?.let(::add)
            checkRating(t.backRating, 20.0..45.0, "$label tees: back 9 rating")?.let(::add)
            checkSlope(t.backSlope, "$label tees: back 9 slope")?.let(::add)
        }
        val badYards = t.yardages.take(holeCount).withIndex().filter { (_, y) ->
            y.isNotBlank() && (parseWhole(y)?.let { it !in 40..800 } ?: true)
        }.map { it.index + 1 }
        if (badYards.isNotEmpty()) add("$label tees: hole lengths must be 40–800 (holes ${badYards.joinToString()}).")
    }

    private fun checkRating(text: String, range: ClosedFloatingPointRange<Double>, label: String): String? {
        if (text.isBlank()) return null
        val v = parseDecimal(text) ?: return "$label must be a number like 71.2."
        return if (v in range) null else "$label must be between ${range.start.toInt()} and ${range.endInclusive.toInt()}."
    }

    private fun checkSlope(text: String, label: String): String? {
        if (text.isBlank()) return null
        val v = parseWhole(text) ?: return "$label must be a whole number."
        return if (v in MIN_SLOPE..MAX_SLOPE) null else "$label must be $MIN_SLOPE–$MAX_SLOPE."
    }
}
