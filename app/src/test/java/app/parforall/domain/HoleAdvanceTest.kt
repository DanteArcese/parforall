package app.parforall.domain

import app.parforall.domain.geo.HoleAdvance
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.LocalProjection
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HoleAdvanceTest {
    private val proj = LocalProjection(LatLng(45.0, -93.0))
    private val tee2 = proj.fromXY(100.0, 0.0)
    private val tees = mapOf(2 to tee2)
    private val near = proj.fromXY(110.0, 10.0)

    @Test fun suggestsNextHoleNearItsTee() {
        assertThat(HoleAdvance.suggest(near, 5f, 1, listOf(1, 2, 3), true, tees)).isEqualTo(2)
    }

    @Test fun noSuggestionWithoutScoreFarAwayOrPoorFix() {
        assertThat(HoleAdvance.suggest(near, 5f, 1, listOf(1, 2), currentHoleScored = false, tees = tees)).isNull()
        assertThat(HoleAdvance.suggest(proj.fromXY(200.0, 0.0), 5f, 1, listOf(1, 2), true, tees)).isNull()
        assertThat(HoleAdvance.suggest(near, 50f, 1, listOf(1, 2), true, tees)).isNull()
    }

    @Test fun noSuggestionOnLastHoleOrUnknownTee() {
        assertThat(HoleAdvance.suggest(near, 5f, 2, listOf(1, 2), true, tees)).isNull()
        assertThat(HoleAdvance.suggest(near, 5f, 1, listOf(1, 3), true, tees)).isNull()
    }

    @Test fun backNineOrderIsRespected() {
        val t11 = mapOf(11 to tee2)
        assertThat(HoleAdvance.suggest(near, null, 10, (10..18).toList(), true, t11)).isEqualTo(11)
    }

    @Test fun quality() {
        assertThat(HoleAdvance.quality(4f)).isEqualTo(HoleAdvance.Quality.GOOD)
        assertThat(HoleAdvance.quality(20f)).isEqualTo(HoleAdvance.Quality.FAIR)
        assertThat(HoleAdvance.quality(60f)).isEqualTo(HoleAdvance.Quality.POOR)
    }
}
