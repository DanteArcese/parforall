package app.parforall.domain

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.Hazards
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.Rings
import app.parforall.domain.shots.ClubDistance
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RingsTest {
    private val tee = LatLng(33.5, -82.0)

    @Test fun destinationAndArcs() {
        val east = Rings.destination(tee, 90.0, 150.0)
        assertThat(Geo.distance(tee, east)).isWithin(0.05).of(150.0)
        assertThat(Geo.bearing(tee, east)).isWithin(0.1).of(90.0)
        val arc = Rings.arc(tee, 0.0, 200.0, halfSpanDeg = 30.0, steps = 6)
        assertThat(arc).hasSize(7)
        arc.forEach { assertThat(Geo.distance(tee, it)).isWithin(0.1).of(200.0) }
        assertThat(Geo.bearing(tee, arc.first())).isWithin(0.1).of(330.0)
        assertThat(Geo.bearing(tee, arc.last())).isWithin(0.1).of(30.0)
    }

    @Test fun roundNumbersShortOfTheGreen() {
        val yds = Rings.roundDistances(toGreen = 420 * 0.9144, yards = true).map { it.second }
        assertThat(yds).containsExactly("250", "300", "350", "400").inOrder()
        assertThat(Rings.roundDistances(toGreen = 160.0, yards = false).map { it.second }).containsExactly("100")
        assertThat(Rings.roundDistances(toGreen = 110.0, yards = false)).isEmpty() // 100 is within 15 m of the green
        assertThat(Rings.roundDistances(toGreen = 190.0, yards = true).first().first).isWithin(0.01).of(91.44)
    }

    @Test fun clubsSpreadAcrossTheBag() {
        fun club(name: String, m: Double) = ClubDistance(null, name, 10, m, m - 5, m + 5, m + 15, 0)
        val bag = listOf(club("Driver", 230.0), club("3 Wood", 210.0), club("5 Iron", 170.0), club("7 Iron", 150.0),
            club("9 Iron", 125.0), club("PW", 110.0))
        assertThat(Rings.clubDistances(bag, toGreen = 400.0, yards = false).map { it.second })
            .containsExactly("Driver 230", "3 Wood 210", "7 Iron 150", "PW 110").inOrder()
        assertThat(Rings.clubDistances(bag, toGreen = 160.0, yards = true).map { it.second })
            .containsExactly("9 Iron 137", "PW 120").inOrder()
    }

    @Test fun ringsFaceTheGreen() {
        val green = Rings.destination(tee, 45.0, 380.0)
        val rings = Rings.rings(tee, green, listOf(100.0 to "100", 200.0 to "200"))
        assertThat(rings).hasSize(2)
        assertThat(Geo.bearing(tee, rings[1].labelAt)).isWithin(0.2).of(68.0) // just past the right end of the arc
        assertThat(Geo.distance(tee, rings[1].labelAt)).isWithin(0.1).of(200.0)
    }

    @Test fun hazardLabelsSitBesideTheHazard() {
        val green = Rings.destination(tee, 0.0, 380.0)
        fun box(n: Double, e: Double, r: Double) = listOf(Rings.destination(Rings.destination(tee, 0.0, n - r), 90.0, e - r),
            Rings.destination(Rings.destination(tee, 0.0, n - r), 90.0, e + r), Rings.destination(Rings.destination(tee, 0.0, n + r), 90.0, e + r),
            Rings.destination(Rings.destination(tee, 0.0, n + r), 90.0, e - r))
        fun east(p: LatLng) = Geo.distance(LatLng(p.lat, tee.lon), p) * (if (p.lon > tee.lon) 1 else -1)
        fun north(p: LatLng) = Geo.distance(LatLng(tee.lat, p.lon), p)
        val rightSpot = Hazards.labelSpot(tee, green, box(200.0, 30.0, 10.0))!!
        assertThat(rightSpot.rightSide).isTrue()
        val right = rightSpot.at
        assertThat(east(right)).isWithin(0.5).of(44.0) // 30 + 10 edge + 4 gap
        assertThat(north(right)).isWithin(0.5).of(200.0)
        val leftSpot = Hazards.labelSpot(tee, green, box(150.0, -40.0, 15.0))!!
        assertThat(leftSpot.rightSide).isFalse()
        val left = leftSpot.at
        assertThat(east(left)).isWithin(0.5).of(-59.0)
        val across = Hazards.labelSpot(tee, green, box(100.0, -5.0, 10.0))!!.at
        assertThat(east(across)).isWithin(0.5).of(9.0) // straddles the line: to the right
    }
}
