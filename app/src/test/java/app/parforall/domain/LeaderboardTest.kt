package app.parforall.domain

import app.parforall.domain.scoring.HoleResult
import app.parforall.domain.scoring.Leaderboard
import app.parforall.domain.scoring.LeaderboardInput
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LeaderboardTest {
    private fun player(key: Long, name: String, scores: List<Int?>, strokes: Map<Int, Int> = emptyMap()) =
        LeaderboardInput(key, name, scores.mapIndexed { i, s -> HoleResult(i + 1, 4, strokes = s) }, strokes)

    @Test fun grossAndNetOverPlayedHoles() {
        val e = Leaderboard.entry(player(1, "A", listOf(5, 5, null), strokes = mapOf(1 to 1, 2 to 1, 3 to 1)))
        assertThat(e.thru).isEqualTo(2)
        assertThat(e.gross).isEqualTo(10)
        assertThat(e.grossToPar).isEqualTo(2)
        assertThat(e.net).isEqualTo(8) // the stroke on unplayed hole 3 doesn't count yet
        assertThat(e.netToPar).isEqualTo(0)
    }

    @Test fun rankingByGrossAndNetWithTies() {
        val a = player(1, "Ann", listOf(4, 4))                            // E gross, E net
        val b = player(2, "Bo", listOf(5, 5), mapOf(1 to 1, 2 to 1))      // +2 gross, E net
        val c = player(3, "Cy", listOf(5, 4))                             // +1
        val gross = Leaderboard.rank(listOf(b, c, a), net = false)
        assertThat(gross.map { it.name }).containsExactly("Ann", "Cy", "Bo").inOrder()
        assertThat(gross.map { it.position }).containsExactly(1, 2, 3).inOrder()
        val net = Leaderboard.rank(listOf(b, c, a), net = true)
        assertThat(net.map { it.name }).containsExactly("Ann", "Bo", "Cy").inOrder()
        assertThat(net[0].tied).isTrue()
        assertThat(net[1].position).isEqualTo(1)
        assertThat(net[2].position).isEqualTo(3)
    }

    @Test fun moreHolesBreakTiesAndNoScoresGoLast() {
        val early = player(1, "Early", listOf(4, null))
        val further = player(2, "Further", listOf(4, 4))
        val none = player(3, "None", listOf(null, null))
        val r = Leaderboard.rank(listOf(none, early, further), net = false)
        assertThat(r.map { it.name }).containsExactly("Further", "Early", "None").inOrder()
        assertThat(r.last().position).isEqualTo(0)
    }
}
