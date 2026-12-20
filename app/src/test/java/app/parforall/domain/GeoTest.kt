package app.parforall.domain

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.LocalProjection
import app.parforall.domain.geo.Rangefinder
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GeoTest {
    private val center = LatLng(40.0, -75.0)
    private val proj = LocalProjection(center)

    /** A 30 m × 30 m square green centered on [center]. */
    private val square = listOf(
        proj.fromXY(-15.0, -15.0), proj.fromXY(15.0, -15.0), proj.fromXY(15.0, 15.0), proj.fromXY(-15.0, 15.0),
    )

    @Test fun haversineMatchesKnownDistance() {
        // One degree of latitude ≈ 111.2 km.
        assertThat(Geo.distance(LatLng(0.0, 0.0), LatLng(1.0, 0.0))).isWithin(100.0).of(111_195.0)
        assertThat(Geo.distance(center, proj.fromXY(0.0, 150.0))).isWithin(0.05).of(150.0)
    }

    @Test fun bearingNorthAndEast() {
        assertThat(Geo.bearing(center, proj.fromXY(0.0, 100.0))).isWithin(0.1).of(0.0)
        assertThat(Geo.bearing(center, proj.fromXY(100.0, 0.0))).isWithin(0.1).of(90.0)
    }

    @Test fun centroidOfSquareIsCenter() {
        val c = Geo.centroid(square)!!
        assertThat(Geo.distance(c, center)).isLessThan(0.01)
        assertThat(Geo.distance(Geo.centroid(Geo.closeRing(square))!!, center)).isLessThan(0.01)
    }

    @Test fun containsAndDistanceToArea() {
        assertThat(Geo.contains(square, center)).isTrue()
        assertThat(Geo.contains(square, proj.fromXY(20.0, 0.0))).isFalse()
        assertThat(Geo.distanceToArea(proj.fromXY(25.0, 0.0), square)).isWithin(0.05).of(10.0)
        assertThat(Geo.distanceToArea(center, square)).isEqualTo(0.0)
    }

    @Test fun distanceToLine() {
        val line = listOf(proj.fromXY(0.0, 0.0), proj.fromXY(0.0, 200.0))
        assertThat(Geo.distanceToLine(proj.fromXY(30.0, 100.0), line)).isWithin(0.05).of(30.0)
        assertThat(Geo.distanceToLine(proj.fromXY(0.0, -40.0), line)).isWithin(0.05).of(40.0)
    }

    @Test fun frontCenterBackFromStraightBehind() {
        val player = proj.fromXY(0.0, -150.0)
        val d = Rangefinder.green(player, center, square)
        assertThat(d.front!!).isWithin(0.1).of(135.0)
        assertThat(d.center).isWithin(0.1).of(150.0)
        assertThat(d.back!!).isWithin(0.1).of(165.0)
    }

    @Test fun frontAndBackFollowTheLineOfPlay() {
        // From the south-west corner direction the line crosses the square diagonally.
        val player = proj.fromXY(-100.0, -100.0)
        val d = Rangefinder.green(player, center, square)
        val diag = Math.sqrt(2.0) * 15
        assertThat(d.front!!).isWithin(0.2).of(d.center - diag)
        assertThat(d.back!!).isWithin(0.2).of(d.center + diag)
    }

    @Test fun onTheGreenHasNoFront() {
        val d = Rangefinder.green(proj.fromXY(0.0, -5.0), center, square)
        assertThat(d.front).isNull()
        assertThat(d.back!!).isWithin(0.1).of(20.0)
    }

    @Test fun noOutlineGivesCenterOnly() {
        val d = Rangefinder.green(proj.fromXY(0.0, -100.0), center, null)
        assertThat(d.front).isNull()
        assertThat(d.back).isNull()
        assertThat(d.center).isWithin(0.05).of(100.0)
    }

    @Test fun unitConversion() {
        assertThat(Rangefinder.toUnits(100.0, yards = true)).isEqualTo(109)
        assertThat(Rangefinder.toUnits(100.0, yards = false)).isEqualTo(100)
    }

    @Test fun interpolateAlongLine() {
        val p = Geo.interpolate(center, proj.fromXY(0.0, 300.0), 120.0)
        assertThat(Geo.distance(center, p)).isWithin(0.05).of(120.0)
    }

    @Test fun areaOfARectangleInSquareMeters() {
        val rect = listOf(proj.fromXY(0.0, 0.0), proj.fromXY(40.0, 0.0), proj.fromXY(40.0, 25.0), proj.fromXY(0.0, 25.0))
        assertThat(Geo.area(rect)).isWithin(1.0).of(1000.0)
        assertThat(Geo.area(rect + rect.first())).isWithin(1.0).of(1000.0) // closed ring
        assertThat(Geo.area(rect.reversed())).isWithin(1.0).of(1000.0)     // either winding
        assertThat(Geo.area(rect.take(2))).isEqualTo(0.0)
    }
}
