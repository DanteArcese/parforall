package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.RoundStatus
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayRoundFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun firstTapSetsParThenFinishes() {
        val c = testContainer()
        val roundId = runBlocking { c.playTestRound(c.saveTestCourse()) }
        var finished = false
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                PlayRoundScreen(roundId, onFinished = { finished = true }, onExit = {})
            }
        }
        compose.onNodeWithText("Hole 1").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("More Score").onFirst().performClick()
        compose.waitUntil(5_000) { runBlocking { c.rounds.details(roundId)!!.me!!.score(1)?.strokes } == 3 }
        compose.onNodeWithText("Par").assertIsDisplayed()

        compose.onAllNodesWithContentDescription("More Score").onFirst().performClick()
        compose.waitUntil(5_000) { runBlocking { c.rounds.details(roundId)!!.me!!.score(1)?.strokes } == 4 }
        compose.onNodeWithText("Bogey").assertIsDisplayed()

        compose.onNodeWithText("Thru 1 · +1").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("More").onFirst().performClick()
        compose.onNodeWithText("Finish round").performClick()
        compose.onNodeWithText("8 holes have no score. Finish anyway?").assertIsDisplayed()
        compose.onNodeWithText("Finish").performClick()
        compose.waitUntil(5_000) { finished }
        assertThat(runBlocking { c.rounds.details(roundId)!!.round.status }).isEqualTo(RoundStatus.FINISHED)
    }

    @Test fun followsTheHoleTheMapWasLeftOn() {
        val c = testContainer()
        val roundId = runBlocking { c.playTestRound(c.saveTestCourse()) }
        var shown = false
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                PlayRoundScreen(roundId, onFinished = {}, onExit = {}, returnHole = 4, onReturnHoleShown = { shown = true })
            }
        }
        compose.waitUntil(5_000) { shown }
        compose.onNodeWithText("Hole 4").assertIsDisplayed()
        compose.waitUntil(5_000) { runBlocking { c.rounds.details(roundId)!!.round.currentHole } == 4 }
    }
}
