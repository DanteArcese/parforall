package app.parforall.domain

import app.parforall.domain.geo.GpsPace
import app.parforall.domain.geo.LatLng
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GpsPaceTest {
    private val tee = LatLng(40.0, -75.0)
    private fun north(m: Double) = LatLng(tee.lat + m / 111_195.0, tee.lon)

    @Test fun slowsDownWhenStillAndSpeedsUpWhenWalking() {
        val p = GpsPace(fastMillis = 2_000, slowMillis = 10_000, stillAfterMillis = 45_000, moveMeters = 8.0)
        assertThat(p.onFix(tee, 0)).isNull() // already fast
        assertThat(p.onFix(north(3.0), 20_000)).isNull() // jitter, not walking
        assertThat(p.onFix(north(2.0), 44_000)).isNull()
        assertThat(p.onFix(north(4.0), 45_000)).isEqualTo(10_000)
        assertThat(p.interval).isEqualTo(10_000)
        assertThat(p.onFix(north(1.0), 60_000)).isNull() // stays slow without repeating
        assertThat(p.onFix(north(30.0), 70_000)).isEqualTo(2_000)
        assertThat(p.onFix(north(35.0), 72_000)).isNull()
    }

    @Test fun poorAccuracyIsNotMistakenForWalking() {
        val p = GpsPace(stillAfterMillis = 10_000)
        p.onFix(tee, 0, accuracyMeters = 25f)
        assertThat(p.onFix(north(20.0), 5_000, accuracyMeters = 25f)).isNull()
        assertThat(p.onFix(north(15.0), 10_000, accuracyMeters = 25f)).isEqualTo(p.slowMillis)
    }
}
