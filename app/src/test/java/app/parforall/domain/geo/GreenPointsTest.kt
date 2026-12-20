package app.parforall.domain.geo

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GreenPointsTest {
    private val origin = LatLng(40.0, -75.0)
    private val proj = LocalProjection(origin)
    private fun at(east: Double, north: Double) = proj.fromXY(east, north)

    // A 30 m deep green centered 150 m north of the player.
    private val center = at(0.0, 150.0)
    private val outline = listOf(at(-12.0, 135.0), at(12.0, 135.0), at(12.0, 165.0), at(-12.0, 165.0))

    @Test fun frontAndBackSitWhereTheLineCrossesTheEdge() {
        val g = Rangefinder.greenPoints(origin, center, outline)
        val (fx, fy) = proj.toXY(g.front!!)
        val (bx, by) = proj.toXY(g.back!!)
        assertThat(fx).isWithin(0.1).of(0.0)
        assertThat(fy).isWithin(0.1).of(135.0)
        assertThat(bx).isWithin(0.1).of(0.0)
        assertThat(by).isWithin(0.1).of(165.0)
        assertThat(g.distances.front!!).isWithin(0.1).of(135.0)
        assertThat(g.distances.back!!).isWithin(0.1).of(165.0)
    }

    @Test fun anAngledApproachMeasuresAlongTheLineOfPlay() {
        val g = Rangefinder.greenPoints(at(60.0, 0.0), center, outline)
        val (fx, fy) = proj.toXY(g.front!!)
        // The line from (60, 0) to (0, 150) enters the green at its front edge, y = 135.
        assertThat(fy).isWithin(0.1).of(135.0)
        assertThat(fx).isWithin(0.1).of(6.0)
    }

    @Test fun withoutAnOutlineOnlyTheCenterIsKnown() {
        val g = Rangefinder.greenPoints(origin, center, null)
        assertThat(g.front).isNull()
        assertThat(g.back).isNull()
        assertThat(g.distances.center).isWithin(0.1).of(150.0)
    }

    @Test fun onTheGreenThereIsNoFront() {
        val g = Rangefinder.greenPoints(at(0.0, 140.0), center, outline)
        assertThat(g.front).isNull()
        assertThat(proj.toXY(g.back!!).second).isWithin(0.1).of(165.0)
    }

    @Test fun closeUpAreaIsTheOutlineOrACircleAroundTheCenter() {
        assertThat(Rangefinder.greenArea(center, outline)).isEqualTo(outline)
        val area = Rangefinder.greenArea(center, null)
        assertThat(area).hasSize(4)
        area.forEach { assertThat(Geo.distance(center, it)).isWithin(0.1).of(25.0) }
    }
}
