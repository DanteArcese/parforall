package app.parforall.domain

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.MapFraming
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

class MapFramingTest {
    private val tee = LatLng(33.5, -82.0)
    private fun at(north: Double, east: Double = 0.0) =
        LatLng(tee.lat + north / 111_195.0, tee.lon + east / (111_195.0 * cos(tee.lat * PI / 180)))
    private fun mpp(zoom: Double, lat: Double, scale: Double) = 156_543.03392 * cos(lat * PI / 180) / (2.0.pow(zoom) * scale)

    @Test fun northHoleFillsTheHeight() {
        val green = at(400.0)
        val f = MapFraming.fit(listOf(tee, green), 0.0, 1080, 1600, 2.625, paddingPx = 50)!!
        assertThat(Geo.distance(f.center, at(200.0))).isLessThan(0.5)
        // 400 m over 1500 px.
        assertThat(mpp(f.zoom, f.center.lat, 2.625)).isWithin(0.002).of(400.0 / 1500)
    }

    @Test fun rotatedHoleUsesItsOwnAxis() {
        // Hole running due east: with east turned up, its length still goes up the screen.
        val green = at(0.0, 400.0)
        val bearing = Geo.bearing(tee, green)
        val f = MapFraming.fit(listOf(tee, green), bearing, 1080, 1600, 1.0, paddingPx = 50)!!
        assertThat(mpp(f.zoom, f.center.lat, 1.0)).isWithin(0.005).of(400.0 / 1500)
        assertThat(Geo.distance(f.center, at(0.0, 200.0))).isLessThan(0.5)
        // Unrotated, the same hole is limited by the narrower width instead.
        val flat = MapFraming.fit(listOf(tee, green), 0.0, 1080, 1600, 1.0, paddingPx = 50)!!
        assertThat(mpp(flat.zoom, flat.center.lat, 1.0)).isWithin(0.005).of(400.0 / 980)
    }

    @Test fun wideFeaturesAndLimits() {
        val f = MapFraming.fit(listOf(tee, at(300.0), at(150.0, -200.0), at(150.0, 200.0)), 0.0, 1000, 1000, 1.0, paddingPx = 0)!!
        assertThat(mpp(f.zoom, f.center.lat, 1.0)).isWithin(0.005).of(400.0 / 1000)
        assertThat(MapFraming.fit(listOf(tee), 0.0, 1000, 1000, 1.0, maxZoom = 19.0)!!.zoom).isEqualTo(19.0)
        assertThat(MapFraming.fit(emptyList(), 0.0, 1000, 1000, 1.0)).isNull()
        assertThat(MapFraming.fit(listOf(tee), 0.0, 0, 1000, 1.0)).isNull()
    }
}
