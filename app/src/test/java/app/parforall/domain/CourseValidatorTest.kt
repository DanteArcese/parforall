package app.parforall.domain

import app.parforall.domain.course.CourseDraft
import app.parforall.domain.course.CourseValidator
import app.parforall.domain.course.TeeDraft
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CourseValidatorTest {
    private val valid = CourseDraft(
        name = "Lakeside",
        tees = listOf(TeeDraft(name = "White", rating = "70.4", slope = "128", yardages = List(18) { "380" })),
    )

    @Test fun defaultDraftWithNameIsValid() {
        assertThat(CourseValidator.validate(valid)).isEmpty()
    }

    @Test fun nameRequired() {
        assertThat(CourseValidator.validate(valid.copy(name = " "))).contains("Give the course a name.")
    }

    @Test fun duplicateOrMissingStrokeIndex() {
        val dup = valid.copy(strokeIndexes = valid.strokeIndexes.toMutableList().also { it[1] = "1" })
        assertThat(CourseValidator.validate(dup)).contains("Stroke indexes must use each number 1–18 once.")
        val missing = valid.copy(strokeIndexes = valid.strokeIndexes.toMutableList().also { it[1] = "" })
        assertThat(CourseValidator.validate(missing)).contains("Every hole needs a stroke index.")
    }

    @Test fun nineHoleCourseAcceptsOddNumbersFromAnEighteenHoleCard() {
        val nine = valid.withHoleCount(9).copy(
            strokeIndexes = listOf(1, 3, 5, 7, 9, 11, 13, 15, 17).map { it.toString() },
            tees = listOf(TeeDraft(name = "White", rating = "35.2", slope = "120")),
        )
        assertThat(CourseValidator.validate(nine)).isEmpty()
    }

    @Test fun parRange() {
        val bad = valid.copy(pars = valid.pars.toMutableList().also { it[4] = 7 })
        assertThat(CourseValidator.validate(bad)).contains("Hole 5: par must be between 3 and 6.")
    }

    @Test fun slopeAndRatingRanges() {
        val bad = valid.copy(tees = listOf(TeeDraft(name = "Blue", rating = "30", slope = "160")))
        assertThat(CourseValidator.validate(bad)).containsExactly(
            "Blue tees: course rating must be between 45 and 85.",
            "Blue tees: slope must be 55–155.",
        )
    }

    @Test fun commaDecimalRatingAccepted() {
        val t = valid.copy(tees = listOf(TeeDraft(name = "White", rating = "70,4", slope = "128")))
        assertThat(CourseValidator.validate(t)).isEmpty()
    }

    @Test fun teeNamesMustDiffer() {
        val t = valid.copy(tees = listOf(TeeDraft(name = "White"), TeeDraft(name = "white")))
        assertThat(CourseValidator.validate(t)).contains("Each set of tees needs a different name.")
    }

    @Test fun yardageRangeListsHoles() {
        val y = MutableList(18) { "" }.also { it[0] = "20"; it[2] = "abc" }
        val t = valid.copy(tees = listOf(TeeDraft(name = "Red", yardages = y)))
        assertThat(CourseValidator.validate(t)).contains("Red tees: hole lengths must be 40–800 (holes 1, 3).")
    }

    @Test fun withHoleCountResizesEverything() {
        val nine = valid.withHoleCount(9)
        assertThat(nine.pars).hasSize(9)
        assertThat(nine.tees.single().yardages).hasSize(9)
        assertThat(nine.withHoleCount(18).strokeIndexes.last()).isEqualTo("18")
    }
}
