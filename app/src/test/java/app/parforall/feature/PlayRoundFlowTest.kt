package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.RoundStatus
import app.parforall.data.db.TeeSetEntity
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.feature.round.RoundSetupViewModel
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
        val roundId = runBlocking {
            val courseId = c.courses.save(
                CourseEntity(name = "Short Nine", holeCount = 9),
                (1..9).map { HoleEntity(courseId = 0, number = it, par = 3) },
                listOf(TeeSetEntity(courseId = 0, name = "White", courseRating = 27.0, slope = 100)),
            )
            val d = c.courses.details(courseId)!!
            val me = c.players.me()
            c.rounds.start(
                RoundSetupViewModel.buildRound(d, HolesPlayed.ALL, counts = true),
                listOf(RoundSetupViewModel.buildPlayer(me.id, me.name, true, d.sortedTees.first(), HolesPlayed.ALL, 9)),
            )
        }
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
}
