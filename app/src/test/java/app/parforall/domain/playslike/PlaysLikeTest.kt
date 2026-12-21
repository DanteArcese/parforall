package app.parforall.domain.playslike

import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaysLikeTest {
    private val calm70 = Weather(temperatureC = 21.111, windSpeedMs = 0.0, windFromDeg = 0.0)

    @Test fun uphillAddsTheRiseAndDownhillTakesItOff() {
        assertThat(PlaysLike.distance(150.0, 0.0, 8.0, null).total).isWithin(1e-9).of(158.0)
        assertThat(PlaysLike.distance(150.0, 0.0, -10.0, null).total).isWithin(1e-9).of(140.0)
    }

    @Test fun headwindHurtsTwiceAsMuchAsTailwindHelps() {
        val tenMph = 10 / PlaysLike.MPH_PER_MS
        // Shot to the north; wind from the north blows in the golfer's face.
        val into = PlaysLike.distance(150.0, 0.0, null, calm70.copy(windSpeedMs = tenMph, windFromDeg = 0.0))
        val behind = PlaysLike.distance(150.0, 0.0, null, calm70.copy(windSpeedMs = tenMph, windFromDeg = 180.0))
        assertThat(into.wind!!).isWithin(0.01).of(15.0)    // +10%
        assertThat(behind.wind!!).isWithin(0.01).of(-7.5)  // -5%
    }

    @Test fun crosswindDoesNotChangeTheLength() {
        val w = calm70.copy(windSpeedMs = 8.0, windFromDeg = 90.0)
        assertThat(PlaysLike.distance(150.0, 0.0, null, w).wind!!).isWithin(1e-6).of(0.0)
        // Shot to the east into that wind: full headwind.
        assertThat(PlaysLike.headwindMph(90.0, w)).isWithin(0.01).of(8 * PlaysLike.MPH_PER_MS)
    }

    @Test fun coldAirPlaysLongerAndWarmShorter() {
        val cold = PlaysLike.distance(150.0, 0.0, null, calm70.copy(temperatureC = 4.444)) // 40 °F
        val hot = PlaysLike.distance(150.0, 0.0, null, calm70.copy(temperatureC = 32.222)) // 90 °F
        assertThat(cold.temperature!!).isWithin(0.01).of(150 * 30 * 0.0013)
        assertThat(hot.temperature!!).isWithin(0.01).of(-150 * 20 * 0.0013)
        assertThat(PlaysLike.distance(150.0, 0.0, null, calm70).temperature!!).isWithin(0.01).of(0.0)
    }

    @Test fun shortShotsOnlyCountTheSlope() {
        val d = PlaysLike.distance(20.0, 0.0, 1.0, calm70.copy(windSpeedMs = 10.0, temperatureC = 0.0))
        assertThat(d.wind).isNull()
        assertThat(d.temperature).isNull()
        assertThat(d.total).isWithin(1e-9).of(21.0)
    }

    @Test fun nothingKnownMeansNoDifference() {
        val d = PlaysLike.distance(150.0, 0.0, null, null)
        assertThat(d.hasData).isFalse()
        assertThat(PlaysLike.differs(d)).isFalse()
        assertThat(PlaysLike.differs(PlaysLike.distance(150.0, 0.0, 0.3, calm70))).isFalse()
        assertThat(PlaysLike.differs(PlaysLike.distance(150.0, 0.0, 3.0, calm70))).isTrue()
    }

    @Test fun compassPoints() {
        assertThat(PlaysLike.compass(0.0)).isEqualTo("N")
        assertThat(PlaysLike.compass(225.0)).isEqualTo("SW")
        assertThat(PlaysLike.compass(350.0)).isEqualTo("N")
        assertThat(PlaysLike.compass(100.0)).isEqualTo("E")
    }
}

class ElevationGridTest {
    private val b = Bounds(south = 42.0, west = -71.0, north = 42.01, east = -70.99)

    @Test fun interpolatesBetweenGridPoints() {
        // 2×2: south-west 10, south-east 20, north-west 30, north-east 40.
        val g = ElevationGrid(b, 2, 2, listOf(10.0, 20.0, 30.0, 40.0))
        assertThat(g.at(LatLng(42.0, -71.0))!!).isWithin(1e-9).of(10.0)
        assertThat(g.at(LatLng(42.01, -70.99))!!).isWithin(1e-9).of(40.0)
        assertThat(g.at(LatLng(42.005, -70.995))!!).isWithin(1e-6).of(25.0)
        assertThat(g.rise(LatLng(42.0, -71.0), LatLng(42.01, -71.0))!!).isWithin(1e-9).of(20.0)
    }

    @Test fun offTheGridIsUnknown() {
        val g = ElevationGrid(b, 2, 2, listOf(10.0, 20.0, 30.0, 40.0))
        assertThat(g.at(LatLng(41.99, -71.0))).isNull()
        assertThat(g.rise(LatLng(41.99, -71.0), LatLng(42.0, -71.0))).isNull()
    }

    @Test fun pointsAreRowByRowFromSouthWest() {
        val pts = ElevationGrid.points(b, 3, 2)
        assertThat(pts).hasSize(6)
        assertThat(pts[0]).isEqualTo(LatLng(42.0, -71.0))
        assertThat(pts[1]).isEqualTo(LatLng(42.0, -70.99))
        assertThat(pts[5].lat).isWithin(1e-12).of(42.01)
        // Every grid point gets back its own height.
        val g = ElevationGrid(b, 3, 2, pts.indices.map { it.toDouble() })
        pts.forEachIndexed { i, p -> assertThat(g.at(p)!!).isWithin(1e-6).of(i.toDouble()) }
    }

    @Test fun sizeFollowsTheModelResolutionWithinLimits() {
        // About 1.1 km north-south and 0.83 km east-west.
        val (rows, cols) = ElevationGrid.size(b)
        assertThat(rows).isEqualTo(14)
        assertThat(cols).isEqualTo(11)
        val huge = Bounds(42.0, -71.0, 42.1, -70.9)
        assertThat(ElevationGrid.size(huge)).isEqualTo(20 to 20)
        val tiny = Bounds(42.0, -71.0, 42.0001, -70.9999)
        assertThat(ElevationGrid.size(tiny)).isEqualTo(2 to 2)
    }
}
