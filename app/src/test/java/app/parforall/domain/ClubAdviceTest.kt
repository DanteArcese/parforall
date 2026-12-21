package app.parforall.domain

import app.parforall.domain.shots.ClubAdvisor
import app.parforall.domain.shots.ClubDistance
import app.parforall.domain.shots.ClubReach
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ClubAdviceTest {
    private fun yd(y: Double) = y * 0.9144
    private fun own(name: String, yards: Double, shots: Int) = ClubDistance(null, name, shots, yd(yards), yd(yards), yd(yards), yd(yards), 0)

    @Test fun readsCommonClubNames() {
        assertThat(ClubAdvisor.key("7 Iron")).isEqualTo("7i")
        assertThat(ClubAdvisor.key("7i")).isEqualTo("7i")
        assertThat(ClubAdvisor.key("3 Wood")).isEqualTo("3w")
        assertThat(ClubAdvisor.key("4 Hybrid")).isEqualTo("4h")
        assertThat(ClubAdvisor.key("Pitching wedge")).isEqualTo("pw")
        assertThat(ClubAdvisor.key("SW")).isEqualTo("sw")
        assertThat(ClubAdvisor.key("Driver")).isEqualTo("driver")
        assertThat(ClubAdvisor.key("Putter")).isNull()
        assertThat(ClubAdvisor.key("Grandpa's chipper")).isNull()
        assertThat(ClubAdvisor.typicalMeters("7 Iron")!!).isWithin(0.01).of(yd(140.0))
    }

    @Test fun ownAveragesReplaceTypicalOnceThereAreThreeShots() {
        val r = ClubAdvisor.reaches(
            listOf("7 Iron", "8 Iron", "Putter", "Chipper"),
            listOf(own("7 Iron", 155.0, shots = 3), own("8 Iron", 150.0, shots = 2)),
        )
        assertThat(r.map { it.name }).containsExactly("8 Iron", "7 Iron").inOrder()
        assertThat(r.first { it.name == "7 Iron" }.yours).isTrue()
        assertThat(r.first { it.name == "8 Iron" }.yours).isFalse()
        assertThat(r.first { it.name == "8 Iron" }.meters).isWithin(0.01).of(yd(130.0))
    }

    private val bag = listOf("Driver", "5 Iron", "6 Iron", "7 Iron", "8 Iron", "9 Iron", "PW", "SW")
    private val typical = ClubAdvisor.reaches(bag, emptyList())

    @Test fun picksTheShortestClubThatGetsThere() {
        assertThat(ClubAdvisor.advise(typical, yd(138.0))!!.club.name).isEqualTo("7 Iron") // 140 reaches
        assertThat(ClubAdvisor.advise(typical, yd(143.0))!!.club.name).isEqualTo("7 Iron") // within 3%
        assertThat(ClubAdvisor.advise(typical, yd(146.0))!!.club.name).isEqualTo("6 Iron")
        assertThat(ClubAdvisor.advise(typical, yd(300.0))!!.club.name).isEqualTo("Driver") // nothing reaches
        assertThat(ClubAdvisor.advise(typical, yd(40.0))!!.club.name).isEqualTo("SW")
    }

    @Test fun offersTheNextClubDownWhenInBetween() {
        val a = ClubAdvisor.advise(typical, yd(136.0))!! // 7 Iron 140; 8 Iron 130 is short by over 3% but within 6%
        assertThat(a.club.name).isEqualTo("7 Iron")
        assertThat(a.orShorter!!.name).isEqualTo("8 Iron")
        assertThat(ClubAdvisor.advise(typical, yd(140.0))!!.orShorter).isNull()
    }

    @Test fun nothingForChipsOrAnEmptyBag() {
        assertThat(ClubAdvisor.advise(typical, 20.0)).isNull()
        assertThat(ClubAdvisor.advise(emptyList<ClubReach>(), 150.0)).isNull()
    }
}
