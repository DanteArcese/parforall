package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.HolesPlayed
import app.parforall.feature.handicap.HandicapCard
import app.parforall.feature.handicap.HandicapScreen
import app.parforall.feature.handicap.RoundHandicapPanel
import app.parforall.feature.handicap.UNOFFICIAL_NOTE
import app.parforall.feature.handicap.formatIndex
import app.parforall.feature.round.RoundSetupViewModel
import app.parforall.feature.round.RoundSummaryScreen
import app.parforall.feature.round.scorecardRow
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HandicapFlowTest {
    @get:Rule val compose = createComposeRule()

    /** Three finished 18-hole rounds of 90 on a par-72 course rated 70.0/113: differential 20.0 each. */
    private fun withThreeRounds(): Pair<app.parforall.AppContainer, Long> {
        val c = testContainer()
        val course = runBlocking { c.saveTestCourse("Long Meadow", holes = 18, par = 4) }
        runBlocking { (1..3).forEach { c.playTestRound(course, strokes = 5, finish = true, startedAt = it * 1_000L) } }
        return c to course
    }

    @Test fun indexFromFinishedRoundsThatCount() {
        val (c, course) = withThreeRounds()
        val h = runBlocking { c.handicap.current() }
        assertThat(h.result.all.map { it.value }).containsExactly(20.0, 20.0, 20.0)
        assertThat(h.index).isEqualTo(18.0) // lowest 1 − 2.0

        // A round that doesn't count is left out.
        runBlocking {
            val id = c.playTestRound(course, strokes = 4, finish = true, startedAt = 4_000)
            val r = c.rounds.details(id)!!.round
            c.rounds.update(r.copy(countsForHandicap = false))
        }
        assertThat(runBlocking { c.handicap.current() }.result.all).hasSize(3)
    }

    @Test fun manualIndexReplacesCalculatedOne() {
        val (c, _) = withThreeRounds()
        runBlocking { c.handicap.setManualIndex(-1.5) }
        assertThat(runBlocking { c.handicap.current() }.index).isEqualTo(-1.5)
        assertThat(formatIndex(-1.5)).isEqualTo("+1.5")
        runBlocking { c.handicap.setManualIndex(null) }
        assertThat(runBlocking { c.handicap.current() }.index).isEqualTo(18.0)
    }

    @Test fun roundStartFixesCourseHandicapAndStrokes() {
        val (c, course) = withThreeRounds()
        val d = runBlocking { c.courses.details(course)!! }
        val p = RoundSetupViewModel.buildPlayer(1, "Me", true, d.sortedTees.first(), HolesPlayed.ALL, 18, index = 18.0, par = 72)
        assertThat(p.handicapIndex).isEqualTo(18.0)
        assertThat(p.courseHandicap).isEqualTo(16) // 18 + (70 − 72)
        assertThat(p.playingHandicap).isEqualTo(16)

        val nine = RoundSetupViewModel.buildPlayer(1, "Me", true, d.sortedTees.first(), HolesPlayed.FRONT_NINE, 18, index = 18.0, par = 36)
        assertThat(nine.courseHandicap).isEqualTo(8) // 9 + (35 − 36)

        val id = runBlocking {
            c.rounds.start(RoundSetupViewModel.buildRound(d, HolesPlayed.ALL, true), listOf(p))
        }
        val details = runBlocking { c.rounds.details(id)!! }
        val row = details.scorecardRow(details.me!!)
        assertThat(row.strokesReceived.values.sum()).isEqualTo(16)
        assertThat(row.strokesReceived.values.toSet()).containsExactly(0, 1)
    }

    @Test fun screenShowsIndexScoresAndNote() {
        val (c, _) = withThreeRounds()
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) { HandicapScreen(onBack = {}, onOpenRound = {}) }
        }
        compose.onNodeWithText("18.0").assertIsDisplayed()
        compose.onNodeWithText(UNOFFICIAL_NOTE).assertIsDisplayed()
        compose.onNodeWithText("Scores marked ★ are the best 1 of the last 3; they make up your index.").performScrollTo().assertIsDisplayed()
    }

    @Test fun homeCardShowsProgressBeforeIndex() {
        val c = testContainer()
        runBlocking { c.playTestRound(c.saveTestCourse("Long Meadow", holes = 18, par = 4), strokes = 5, finish = true) }
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) { HandicapCard(onOpen = {}) }
        }
        compose.onNodeWithText("2 more scores for an index").assertIsDisplayed()
    }

    @Test fun summaryShowsDifferentialAndCountsSwitch() {
        val (c, _) = withThreeRounds()
        val id = runBlocking { c.rounds.observeFinished().first().first().round.id }
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                RoundSummaryScreen(id, onBack = {}, extraContent = { RoundHandicapPanel(it) })
            }
        }
        compose.onNodeWithText("Counts for handicap").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Score differential 20.0 (adjusted score 90)").performScrollTo().assertIsDisplayed()
    }
}
