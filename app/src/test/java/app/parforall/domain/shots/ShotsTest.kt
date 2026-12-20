package app.parforall.domain.shots

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ShotsTest {
    private val start = LatLng(45.0, -75.0)
    /** A point [meters] north of the start (1° latitude ≈ 111.2 km). */
    private fun north(meters: Double) = LatLng(45.0 + meters / 111_195.0, -75.0)

    private fun shot(seq: Int, at: LatLng, club: String = "7 Iron", putt: Boolean = false, penalty: Boolean = false) =
        MarkedShot(seq.toLong(), 1, seq, at, clubId = club.hashCode().toLong(), clubName = club, putt = putt, penalty = penalty)

    @Test fun eachShotMeasuresToTheNextMark() {
        val shots = listOf(shot(2, north(230.0), "7 Iron"), shot(1, start, "Driver"), shot(3, north(370.0), "PW"))
        val m = ShotDistances.measure(shots, greenCenter = north(400.0))
        assertThat(m.map { it.shot.clubName }).containsExactly("Driver", "7 Iron", "PW").inOrder()
        assertThat(m[0].meters).isWithin(1.0).of(230.0)
        assertThat(m[1].meters).isWithin(1.0).of(140.0)
        // Last full shot is measured to the green center.
        assertThat(m[2].meters).isWithin(1.0).of(30.0)
        assertThat(m[2].toGreen).isTrue()
        assertThat(m[0].toGreen).isFalse()
    }

    @Test fun puttsAndPenaltiesAreNotMeasuredButEndTheShotBefore() {
        val shots = listOf(shot(1, start, "Driver"), shot(2, north(250.0), "PW"), shot(3, north(380.0), "Putter", putt = true))
        val m = ShotDistances.measure(shots, greenCenter = north(400.0))
        assertThat(m).hasSize(2)
        assertThat(m[1].meters).isWithin(1.0).of(130.0) // to the putt's position, not the green center
        val withPenalty = listOf(shot(1, start, penalty = true), shot(2, north(10.0)))
        assertThat(ShotDistances.measure(withPenalty, null)).isEmpty()
    }

    @Test fun lastShotWithoutGreenIsSkipped() {
        assertThat(ShotDistances.measure(listOf(shot(1, start)), greenCenter = null)).isEmpty()
        assertThat(Geo.distance(start, north(100.0))).isWithin(0.5).of(100.0)
    }

    private fun measured(club: String, vararg meters: Double) =
        meters.map { MeasuredShot(shot(1, start, club), it, toGreen = false) }

    @Test fun clubStatsAverageRangeLongestAndCount() {
        val d = ClubStats.of(measured("7 Iron", 140.0, 150.0, 160.0)).single()
        assertThat(d.shots).isEqualTo(3)
        assertThat(d.average).isWithin(1e-9).of(150.0)
        assertThat(d.low).isWithin(1e-9).of(145.0)
        assertThat(d.high).isWithin(1e-9).of(155.0)
        assertThat(d.longest).isEqualTo(160.0)
        assertThat(d.outliers).isEqualTo(0)
    }

    @Test fun outliersAndShortShotsAreLeftOut() {
        val d = ClubStats.of(measured("7 Iron", 148.0, 150.0, 152.0, 151.0, 149.0, 60.0, 5.0)).single()
        // 5 m is below the minimum; 60 m is a duff outside 1.5 × IQR.
        assertThat(d.outliers).isEqualTo(1)
        assertThat(d.shots).isEqualTo(5)
        assertThat(d.average).isWithin(1e-9).of(150.0)
        assertThat(d.longest).isEqualTo(152.0)
    }

    @Test fun clubsSortedLongestFirst() {
        val list = ClubStats.of(measured("PW", 110.0) + measured("Driver", 230.0) + measured("7 Iron", 150.0))
        assertThat(list.map { it.clubName }).containsExactly("Driver", "7 Iron", "PW").inOrder()
    }

    @Test fun quantileInterpolates() {
        val s = listOf(1.0, 2.0, 3.0, 4.0)
        assertThat(ClubStats.quantile(s, 0.25)).isWithin(1e-9).of(1.75)
        assertThat(ClubStats.quantile(s, 0.5)).isWithin(1e-9).of(2.5)
        assertThat(ClubStats.quantile(listOf(7.0), 0.75)).isEqualTo(7.0)
    }

    @Test fun suggestPicksShortestClubThatReaches() {
        val clubs = ClubStats.of(measured("Driver", 230.0) + measured("7 Iron", 150.0) + measured("PW", 110.0))
        assertThat(ClubStats.suggest(clubs, 140.0)?.clubName).isEqualTo("7 Iron")
        assertThat(ClubStats.suggest(clubs, 153.0)?.clubName).isEqualTo("7 Iron") // within 3%
        assertThat(ClubStats.suggest(clubs, 160.0)?.clubName).isEqualTo("Driver")
        assertThat(ClubStats.suggest(clubs, 60.0)?.clubName).isEqualTo("PW")
        assertThat(ClubStats.suggest(clubs, 300.0)?.clubName).isEqualTo("Driver")
        assertThat(ClubStats.suggest(emptyList(), 100.0)).isNull()
        assertThat(ClubStats.rounded(100.0, yards = true)).isEqualTo(109)
    }
}
