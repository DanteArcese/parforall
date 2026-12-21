package app.parforall.domain

import app.parforall.domain.practice.Drills
import app.parforall.domain.practice.PracticeArea
import app.parforall.domain.practice.PracticeResult
import app.parforall.domain.practice.PracticeStats
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PracticeStatsTest {
    private fun putts(session: Long, made: Int, of: Int = 10, feet: Double? = 3.0) =
        PracticeResult(session, "short-putts", "Short putts", PracticeArea.PUTTING, feet?.let { it * 0.3048 }, "", of, made)

    @Test fun groupsByDrillDistanceAndClub() {
        val p = PracticeStats.progress(listOf(
            putts(1, 6), putts(2, 8), putts(2, 5, feet = 5.0),
            PracticeResult(3, "target", "Target practice", PracticeArea.RANGE, null, "7 Iron", 10, 4),
            PracticeResult(3, "target", "Target practice", PracticeArea.RANGE, null, "PW", 10, 7),
        ))
        assertThat(p).hasSize(4)
        val three = p.single { it.distanceMeters != null && it.distanceMeters!! < 1.0 }
        assertThat(three.attempts).isEqualTo(20)
        assertThat(three.successes).isEqualTo(14)
        assertThat(three.sessions).isEqualTo(2)
        assertThat(PracticeStats.percent(three.rate)).isEqualTo(70)
        assertThat(p.first().lastPlayed).isEqualTo(3) // most recent first
    }

    @Test fun recentSessionsAreComparedWithEarlierOnes() {
        // Sessions 1-2 at 50%, then 3-5 at 80%.
        val p = PracticeStats.progress((1L..5L).map { putts(it, if (it <= 2) 5 else 8) }).single()
        assertThat(p.recentRate!!).isWithin(1e-9).of(0.8)
        assertThat(p.earlierRate!!).isWithin(1e-9).of(0.5)
        assertThat(p.change).isEqualTo(30)
        // Three sessions or fewer: nothing to compare yet.
        assertThat(PracticeStats.progress((1L..3L).map { putts(it, 7) }).single().change).isNull()
    }

    @Test fun ownDrillsGroupByNameAndEmptySetsAreIgnored() {
        val p = PracticeStats.progress(listOf(
            PracticeResult(1, Drills.CUSTOM, "Gate drill", PracticeArea.PUTTING, null, "", 10, 9),
            PracticeResult(2, Drills.CUSTOM, "gate drill", PracticeArea.PUTTING, null, "", 10, 7),
            PracticeResult(2, Drills.CUSTOM, "Clock drill", PracticeArea.PUTTING, null, "", 0, 0),
        ))
        assertThat(p.single().attempts).isEqualTo(20)
    }

    @Test fun everyBuiltInDrillIsUsable() {
        assertThat(Drills.all.map { it.id }.toSet()).hasSize(Drills.all.size)
        Drills.all.forEach { assertThat(it.attempts).isGreaterThan(0) }
        PracticeArea.entries.forEach { area -> assertThat(Drills.all.count { it.area == area }).isAtLeast(3) }
        assertThat(Drills.custom("  ", PracticeArea.RANGE).name).isEqualTo("Your drill")
    }
}
