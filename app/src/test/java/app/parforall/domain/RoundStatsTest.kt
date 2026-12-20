package app.parforall.domain

import app.parforall.domain.scoring.Fairway
import app.parforall.domain.scoring.HoleResult
import app.parforall.domain.stats.RoundStats
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RoundStatsTest {
    @Test fun countsOnlyKnownValues() {
        val s = RoundStats.of(listOf(
            HoleResult(1, par = 4, strokes = 4, putts = 2, fairway = Fairway.HIT),
            HoleResult(2, par = 3, strokes = 4, putts = 2, fairway = Fairway.HIT), // par 3 fairway ignored
            HoleResult(3, par = 5, strokes = 7, putts = null, fairway = Fairway.LEFT, penalties = 1),
            HoleResult(4, par = 4, strokes = null),
        ))
        assertThat(s.holesPlayed).isEqualTo(3)
        assertThat(s.strokes).isEqualTo(15)
        assertThat(s.toPar).isEqualTo(3)
        assertThat(s.putts).isEqualTo(4)
        assertThat(s.puttsHoles).isEqualTo(2)
        assertThat(s.fairwaysHit).isEqualTo(1)
        assertThat(s.fairwayHoles).isEqualTo(2)
        assertThat(s.girs).isEqualTo(1)
        assertThat(s.girHoles).isEqualTo(2)
        assertThat(s.penalties).isEqualTo(1)
    }

    @Test fun noPuttsEnteredGivesNull() {
        assertThat(RoundStats.of(listOf(HoleResult(1, 4, strokes = 5))).putts).isNull()
    }
}
