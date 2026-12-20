package app.parforall.domain

import app.parforall.domain.scoring.HoleRange
import app.parforall.domain.scoring.HoleResult
import app.parforall.domain.scoring.Scoring
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ScoringTest {
    @Test fun holeRanges() {
        assertThat(Scoring.holes(HoleRange.ALL, 18)).hasSize(18)
        assertThat(Scoring.holes(HoleRange.FRONT_NINE, 18)).containsExactlyElementsIn(1..9).inOrder()
        assertThat(Scoring.holes(HoleRange.BACK_NINE, 18)).containsExactlyElementsIn(10..18).inOrder()
        assertThat(Scoring.holes(HoleRange.BACK_NINE, 9)).containsExactlyElementsIn(1..9).inOrder()
    }

    @Test fun toParCountsOnlyPlayedHoles() {
        val r = listOf(
            HoleResult(1, par = 4, strokes = 5),
            HoleResult(2, par = 3, strokes = 2),
            HoleResult(3, par = 5, strokes = null),
        )
        assertThat(Scoring.toPar(r)).isEqualTo(0)
        assertThat(Scoring.strokes(r)).isEqualTo(7)
        assertThat(Scoring.par(r)).isEqualTo(12)
        assertThat(Scoring.isComplete(r)).isFalse()
    }

    @Test fun outInSplit() {
        val r = (1..18).map { HoleResult(it, par = 4, strokes = if (it <= 9) 4 else 5) }
        assertThat(Scoring.strokes(Scoring.out(r))).isEqualTo(36)
        assertThat(Scoring.strokes(Scoring.inn(r))).isEqualTo(45)
        assertThat(Scoring.isComplete(r)).isTrue()
    }

    @Test fun greenInRegulation() {
        assertThat(HoleResult(1, par = 4, strokes = 4, putts = 2).gir).isTrue()   // on in 2
        assertThat(HoleResult(1, par = 4, strokes = 5, putts = 2).gir).isFalse()  // on in 3
        assertThat(HoleResult(1, par = 3, strokes = 3, putts = 2).gir).isTrue()   // on in 1
        assertThat(HoleResult(1, par = 5, strokes = 4, putts = 1).gir).isTrue()   // on in 3
    }

    @Test fun chipInIsNotGirWhenGreenMissed() {
        assertThat(HoleResult(1, par = 4, strokes = 3, putts = 0).gir).isFalse()
        assertThat(HoleResult(1, par = 4, strokes = 4, putts = null).gir).isNull()
    }

    @Test fun formatting() {
        assertThat(Scoring.formatToPar(0)).isEqualTo("E")
        assertThat(Scoring.formatToPar(3)).isEqualTo("+3")
        assertThat(Scoring.formatToPar(-2)).isEqualTo("−2")
        assertThat(Scoring.scoreName(3, 4)).isEqualTo("Birdie")
        assertThat(Scoring.scoreName(1, 3)).isEqualTo("Hole in one")
        assertThat(Scoring.scoreName(8, 4)).isEqualTo("+4")
    }

    @Test fun steppers() {
        assertThat(Scoring.stepStrokes(null, 4, +1)).isEqualTo(4)
        assertThat(Scoring.stepStrokes(null, 4, -1)).isEqualTo(3)
        assertThat(Scoring.stepStrokes(1, 4, -1)).isEqualTo(1)
        assertThat(Scoring.stepPutts(null, 4, +1)).isEqualTo(2)
        assertThat(Scoring.stepPutts(3, 3, +1)).isEqualTo(3)
        assertThat(Scoring.stepPutts(0, 3, -1)).isEqualTo(0)
    }
}
