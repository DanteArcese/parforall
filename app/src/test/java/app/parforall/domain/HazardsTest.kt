package app.parforall.domain

import app.parforall.domain.geo.Hazard
import app.parforall.domain.geo.HazardKind
import app.parforall.domain.geo.Hazards
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.LocalProjection
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HazardsTest {
    private val p = LocalProjection(LatLng(45.0, -93.0))
    private fun box(x: Double, y: Double, w: Double, h: Double) =
        listOf(p.fromXY(x, y), p.fromXY(x + w, y), p.fromXY(x + w, y + h), p.fromXY(x, y + h))

    private val tee = p.fromXY(0.0, 0.0)
    private val green = p.fromXY(0.0, 400.0)

    @Test fun reachAndCarryStraightAhead() {
        val water = Hazard(HazardKind.WATER, box(-20.0, 200.0, 40.0, 30.0))
        val d = Hazards.distances(tee, green, listOf(water)).single()
        assertThat(d.reach).isWithin(0.1).of(200.0)
        assertThat(d.carry).isWithin(0.5).of(Math.hypot(20.0, 230.0))
    }

    @Test fun sortedByReachAndBehindYouDropped() {
        val near = Hazard(HazardKind.BUNKER, box(15.0, 230.0, 10.0, 10.0))
        val far = Hazard(HazardKind.BUNKER, box(-5.0, 380.0, 10.0, 10.0))
        val behind = Hazard(HazardKind.BUNKER, box(-5.0, -60.0, 10.0, 10.0))
        val from = p.fromXY(0.0, 100.0)
        val list = Hazards.distances(from, green, listOf(far, behind, near))
        assertThat(list.map { it.hazard }).containsExactly(near, far).inOrder()
    }

    @Test fun degenerateOutlinesSkipped() {
        assertThat(Hazards.distances(tee, green, listOf(Hazard(HazardKind.WATER, listOf(tee))))).isEmpty()
    }
}
