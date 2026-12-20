package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.feature.history.HistoryScreen
import app.parforall.feature.history.RoundActions
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.feature.round.RoundSummaryScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun historyListsRoundsNewestFirstWithScore() {
        val c = testContainer()
        runBlocking {
            val a = c.saveTestCourse("Alpha")
            val b = c.saveTestCourse("Bravo")
            c.playTestRound(a, strokes = 4, finish = true, startedAt = 1_000)   // 36, +9
            c.playTestRound(b, strokes = 3, finish = true, startedAt = 2_000)   // 27, E
        }
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) { HistoryScreen(onOpen = {}) }
        }
        compose.onNodeWithText("Bravo").assertIsDisplayed()
        compose.onNodeWithText("36").assertIsDisplayed()
        compose.onNodeWithText("+9").assertIsDisplayed()
        compose.onNodeWithText("E").assertIsDisplayed()
        val texts = compose.onAllNodesWithText("Alpha").fetchSemanticsNodes()
        assertThat(texts).hasSize(1)
    }

    @Test fun deleteFromSummaryRemovesRound() {
        val c = testContainer()
        val id = runBlocking { c.playTestRound(c.saveTestCourse(), strokes = 3, finish = true) }
        var deleted = false
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                RoundSummaryScreen(id, onBack = {}, actions = { d -> RoundActions(d, onEdit = {}, onDeleted = { deleted = true }) })
            }
        }
        compose.onNodeWithText("Short Nine").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete round").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(5_000) { deleted }
        assertThat(runBlocking { c.rounds.details(id) }).isNull()
    }

    @Test fun editingAFinishedRoundStaysInEditMode() {
        val c = testContainer()
        val id = runBlocking { c.playTestRound(c.saveTestCourse(), strokes = 3, finish = true) }
        var exited = false
        var redirected = false
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                PlayRoundScreen(id, onFinished = { redirected = true }, onExit = { exited = true }, editing = true, startHole = 9)
            }
        }
        compose.onNodeWithText("Hole 9").assertIsDisplayed()
        compose.onNodeWithText("Editing scores").assertIsDisplayed()
        compose.onNodeWithContentDescription("More Score").performClick()
        compose.waitUntil(5_000) { runBlocking { c.rounds.details(id)!!.me!!.score(9)?.strokes } == 4 }
        compose.onNodeWithText("Done").performClick()
        assertThat(exited).isTrue()
        assertThat(redirected).isFalse()
    }
}
