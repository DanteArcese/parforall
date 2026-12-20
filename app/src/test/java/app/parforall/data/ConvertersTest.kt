package app.parforall.data

import app.parforall.data.db.Converters
import app.parforall.domain.geo.LatLng
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ConvertersTest {
    private val c = Converters()

    @Test fun pointsRoundTrip() {
        val points = listOf(LatLng(40.1234567, -74.7654321), LatLng(-33.9, 151.2))
        assertThat(c.textToPoints(c.pointsToText(points))).isEqualTo(points)
    }

    @Test fun emptyAndBrokenPoints() {
        assertThat(c.textToPoints("")).isEmpty()
        assertThat(c.textToPoints("1.0,2.0;garbage;3.0")).containsExactly(LatLng(1.0, 2.0))
    }

    @Test fun intsRoundTrip() {
        assertThat(c.textToInts(c.intsToText(listOf(4, 3, 5, 0)))).containsExactly(4, 3, 5, 0).inOrder()
        assertThat(c.textToInts("")).isEmpty()
    }
}
