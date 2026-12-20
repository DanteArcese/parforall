package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.PlayerEntity
import app.parforall.data.db.TeeSetEntity
import app.parforall.feature.handicap.parseIndex
import app.parforall.feature.players.PlayersScreen
import app.parforall.feature.round.Guest
import app.parforall.feature.round.RoundSetup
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
class PlayersFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun guestsGetTheirOwnTeeAndHandicap() {
        val c = testContainer()
        val d = runBlocking {
            val id = c.saveTestCourse("Long Meadow", holes = 18, par = 4) // White 70.0/113
            val details = c.courses.details(id)!!
            c.courses.save(details.course, details.sortedHoles, details.sortedTees + TeeSetEntity(courseId = id, name = "Red", courseRating = 68.0, slope = 113, sortOrder = 1))
            c.courses.details(id)!!
        }
        val red = d.sortedTees.first { it.name == "Red" }
        val friend = PlayerEntity(id = 7, name = "Sam", handicapIndex = 10.0)
        val s = RoundSetup(courseId = d.course.id, holes = HolesPlayed.ALL)
        val onWhite = RoundSetupViewModel.guestFor(d, s, Guest(7), friend)
        assertThat(onWhite.teeName).isEqualTo("White")
        assertThat(onWhite.courseHandicap).isEqualTo(8) // 10 + (70 − 72)
        val onRed = RoundSetupViewModel.guestFor(d, s, Guest(7, red.id), friend)
        assertThat(onRed.teeName).isEqualTo("Red")
        assertThat(onRed.courseHandicap).isEqualTo(6)
        assertThat(onRed.isMe).isFalse()
        val noIndex = RoundSetupViewModel.guestFor(d, s, Guest(8), PlayerEntity(id = 8, name = "Lee"))
        assertThat(noIndex.courseHandicap).isNull()
    }

    @Test fun parseIndexHandlesPlusAndCommas() {
        assertThat(parseIndex("12,4")).isEqualTo(12.4)
        assertThat(parseIndex("+1.5")).isEqualTo(-1.5)
        assertThat(parseIndex("60")).isNull()
        assertThat(parseIndex("abc")).isNull()
    }

    @Test fun playersScreenAddsAFriend() {
        val c = testContainer()
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides c) { PlayersScreen(onBack = {}) } }
        compose.onNodeWithContentDescription("Add player").performClick()
        compose.onNode(hasText("Name") and hasSetTextAction()).performTextInput("Sam")
        compose.onNode(hasText("Handicap index (optional)") and hasSetTextAction()).performTextInput("8.2")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Sam")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Index 8.2").assertIsDisplayed()
    }

    @Test fun summaryShowsLeaderboardAndStrokeDots() {
        val c = testContainer()
        val id = runBlocking {
            val course = c.saveTestCourse()
            val d = c.courses.details(course)!!
            val me = c.players.me()
            val sam = c.players.save(PlayerEntity(name = "Sam", handicapIndex = 9.0))
            val s = RoundSetup(courseId = course)
            val round = c.rounds.start(
                RoundSetupViewModel.buildRound(d, HolesPlayed.ALL, true),
                listOf(
                    RoundSetupViewModel.playerFor(d, s, null).copy(playerId = me.id, playerName = me.name),
                    RoundSetupViewModel.guestFor(d, s, Guest(sam), c.players.observePlayers().first().first { it.id == sam }),
                ),
            )
            val details = c.rounds.details(round)!!
            details.sortedPlayers.forEach { p -> (1..9).forEach { h -> c.rounds.setScore(HoleScoreEntity(p.player.id, h, strokes = if (p.player.isMe) 3 else 4)) } }
            c.rounds.finish(round)
            round
        }
        val d = runBlocking { c.rounds.details(id)!! }
        val samRow = d.scorecardRow(d.sortedPlayers.last())
        assertThat(samRow.strokesReceived.values.sum()).isEqualTo(d.sortedPlayers.last().player.playingHandicap)

        compose.setContent { CompositionLocalProvider(LocalAppContainer provides c) { RoundSummaryScreen(id, onBack = {}) } }
        compose.onNodeWithText("Leaderboard").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Gross").performClick()
        compose.onNodeWithText("+9").performScrollTo().assertIsDisplayed() // Sam: 36 on a par 27
    }
}
