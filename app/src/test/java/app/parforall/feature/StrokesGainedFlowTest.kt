package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.Lie
import app.parforall.domain.geo.LatLng
import app.parforall.domain.sg.SgCategory
import app.parforall.feature.round.RoundSummaryScreen
import app.parforall.feature.sg.RoundSgCard
import app.parforall.feature.sg.SG_EXPLANATION
import app.parforall.feature.sg.strokesGained
import app.parforall.feature.stats.StatsScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StrokesGainedFlowTest {
    @get:Rule val compose = createComposeRule()

    private fun north(m: Double) = LatLng(45.0 + m / 111_195.0, -75.0)

    /** Hole 1: driver from 380 m, 7 iron from 140 m, two putts from 15 ft = par 4. */
    private fun roundWithShots(): Pair<AppContainer, Long> {
        val c = testContainer()
        val id = runBlocking {
            val course = c.saveTestCourse("Long Meadow", holes = 18, par = 4)
            val hole = c.courses.details(course)!!.sortedHoles.first()
            val green = north(380.0)
            c.courses.updateHole(hole.copy(greenLat = green.lat, greenLon = green.lon))
            val round = c.playTestRound(course)
            val rp = c.rounds.details(round)!!.me!!.player.id
            val bag = c.shots.bag()
            c.shots.mark(rp, 1, north(0.0), bag.first { it.name == "Driver" }, Lie.TEE)
            c.shots.mark(rp, 1, north(240.0), bag.first { it.name == "7 Iron" }, Lie.FAIRWAY)
            c.rounds.setScore(HoleScoreEntity(rp, 1, strokes = 4, putts = 2, firstPuttFeet = 15))
            c.rounds.finish(round)
            round
        }
        return c to id
    }

    @Test fun roundGetsStrokesGainedByCategory() {
        val (c, id) = roundWithShots()
        val d = runBlocking { c.rounds.details(id)!! }
        val holes = runBlocking { c.courses.observeAllHoles().first() }
        val r = d.strokesGained(holes)
        assertThat(r.shots).containsExactly(SgCategory.OFF_THE_TEE, 1, SgCategory.APPROACH, 1, SgCategory.PUTTING, 1)
        // 380 m ≈ 415.6 yds from the tee; total = expected from the tee − 4.
        assertThat(r.total).isWithin(0.02).of(4.02 - 4)
    }

    @Test fun summaryAndStatsShowIt() {
        val (c, id) = roundWithShots()
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                RoundSummaryScreen(id, onBack = {}, extraContent = { RoundSgCard(it) })
            }
        }
        compose.onNodeWithText("Strokes gained this round").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Off the tee").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("What is this?").performScrollTo().performClick()
        compose.onNodeWithText(SG_EXPLANATION).performScrollTo().assertIsDisplayed()
    }

    @Test fun statsTabAverages() {
        val (c, _) = roundWithShots()
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides c) { StatsScreen() } }
        compose.onNodeWithText("Average per round (1 round)").performScrollTo().assertIsDisplayed()
    }
}
