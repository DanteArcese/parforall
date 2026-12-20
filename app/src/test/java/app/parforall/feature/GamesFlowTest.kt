package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.PlayerEntity
import app.parforall.domain.games.Game
import app.parforall.domain.games.Scoring
import app.parforall.domain.games.ScrambleFormat
import app.parforall.feature.games.GameKind
import app.parforall.feature.games.buildGame
import app.parforall.feature.games.games
import app.parforall.feature.games.myOwnBall
import app.parforall.feature.round.Guest
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.feature.round.RoundSetup
import app.parforall.feature.round.RoundSetupViewModel
import app.parforall.feature.round.RoundSummaryScreen
import app.parforall.feature.round.counts
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GamesFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun gamePickerBuildsOnlyValidGames() {
        assertThat(buildGame(GameKind.STABLEFORD, true, Scoring.MATCH, ScrambleFormat.FOUR_PERSON, emptySet(), 1))
            .isEqualTo(Game.Stableford(true))
        assertThat(buildGame(GameKind.SKINS, true, Scoring.MATCH, ScrambleFormat.FOUR_PERSON, emptySet(), 1)).isNull()
        assertThat(buildGame(GameKind.MATCH, true, Scoring.MATCH, ScrambleFormat.FOUR_PERSON, setOf(1), 2))
            .isEqualTo(Game.BestBall(listOf(0), listOf(1), true, Scoring.MATCH))
        assertThat(buildGame(GameKind.MATCH, true, Scoring.STROKE, ScrambleFormat.FOUR_PERSON, setOf(2, 3), 4))
            .isEqualTo(Game.BestBall(listOf(0, 1), listOf(2, 3), true, Scoring.STROKE))
        assertThat(buildGame(GameKind.MATCH, true, Scoring.MATCH, ScrambleFormat.FOUR_PERSON, setOf(3), 4)).isNull() // 3 v 1
        assertThat(buildGame(GameKind.SCRAMBLE, false, Scoring.MATCH, ScrambleFormat.TWO_V_TWO, setOf(2, 3), 4))
            .isEqualTo(Game.Scramble(ScrambleFormat.TWO_V_TWO, listOf(0, 1), listOf(2, 3), false, Scoring.MATCH))
        assertThat(buildGame(GameKind.SCRAMBLE, false, Scoring.STROKE, ScrambleFormat.THREE_V_ONE, setOf(0), 4))
            .isEqualTo(Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(1, 2, 3), listOf(0), false, Scoring.STROKE))
        assertThat(buildGame(GameKind.SCRAMBLE, false, Scoring.STROKE, ScrambleFormat.TWO_V_TWO, setOf(1), 3)).isNull()
        assertThat(buildGame(GameKind.SCRAMBLE, false, Scoring.STROKE, ScrambleFormat.FOUR_PERSON, emptySet(), 4))
            .isEqualTo(Game.Scramble(ScrambleFormat.FOUR_PERSON, listOf(0, 1, 2, 3), emptyList(), false, Scoring.STROKE))
    }

    @Test fun scramblesTurnHandicapOffUnlessYouPlayAlone() {
        val four = Game.Scramble(ScrambleFormat.FOUR_PERSON, listOf(0, 1, 2, 3))
        assertThat(RoundSetup(games = listOf(four)).counts).isFalse()
        assertThat(RoundSetup(games = listOf(Game.Skins())).counts).isTrue()
        val meAlone = Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(1, 2, 3), listOf(0))
        assertThat(RoundSetup(games = listOf(meAlone)).counts).isTrue()
        val meInTeam = Game.Scramble(ScrambleFormat.THREE_V_ONE, listOf(0, 1, 2), listOf(3))
        assertThat(RoundSetup(games = listOf(meInTeam)).counts).isFalse()
    }

    /** You and Sam in a 4-person-style team scramble plus Stableford, on the 9-hole par-3 course. */
    private fun scrambleRound(): Pair<AppContainer, Long> {
        val c = testContainer()
        val id = runBlocking {
            val course = c.saveTestCourse()
            val d = c.courses.details(course)!!
            val me = c.players.me()
            val sam = c.players.save(PlayerEntity(name = "Sam"))
            val games = listOf(Game.Scramble(ScrambleFormat.FOUR_PERSON, listOf(0, 1)), Game.Stableford(net = false))
            val s = RoundSetup(courseId = course, guests = listOf(Guest(sam)), games = games)
            c.rounds.start(
                RoundSetupViewModel.buildRound(d, HolesPlayed.ALL, counts = true, games = games),
                listOf(
                    RoundSetupViewModel.playerFor(d, s, null).copy(playerId = me.id, playerName = me.name),
                    RoundSetupViewModel.guestFor(d, s, Guest(sam), c.players.observePlayers().first().first { it.id == sam }),
                ),
            )
        }
        return c to id
    }

    @Test fun scrambleRoundIsSavedWithoutHandicapAndExcludedEverywhere() {
        val (c, id) = scrambleRound()
        val d = runBlocking { c.rounds.details(id)!! }
        assertThat(d.round.games).hasSize(2)
        assertThat(d.round.countsForHandicap).isFalse()
        assertThat(d.myOwnBall()).isFalse()
        // Even if the flag were switched on, the tracker leaves it out.
        runBlocking {
            d.sortedPlayers.forEach { p -> (1..9).forEach { h -> c.rounds.setScore(HoleScoreEntity(p.player.id, h, strokes = 3)) } }
            c.rounds.update(d.round.copy(countsForHandicap = true))
            c.rounds.finish(id)
        }
        assertThat(runBlocking { c.handicap.current() }.result.skipped + runBlocking { c.handicap.current() }.result.all.flatMap { it.roundIds })
            .doesNotContain(id)
    }

    @Test fun teamEntersOneScoreAndGamesShowLive() {
        val (c, id) = scrambleRound()
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) { PlayRoundScreen(id, onFinished = {}, onExit = {}) }
        }
        compose.onNodeWithText("Team: You & Sam").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("More Team: You & Sam").onFirst().performClick()
        compose.waitUntil(5_000) {
            runBlocking { c.rounds.details(id)!!.sortedPlayers.all { it.score(1)?.strokes == 3 } }
        }
        compose.onNodeWithText("E thru 1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("You 2 · Sam 2").performScrollTo().assertIsDisplayed()
    }

    @Test fun summaryListsGameResults() {
        val (c, id) = scrambleRound()
        runBlocking {
            val d = c.rounds.details(id)!!
            d.sortedPlayers.forEach { p -> (1..9).forEach { h -> c.rounds.setScore(HoleScoreEntity(p.player.id, h, strokes = 2)) } }
            c.rounds.finish(id)
        }
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides c) { RoundSummaryScreen(id, onBack = {}) } }
        compose.onNodeWithText("−9 thru 9").performScrollTo().assertIsDisplayed()
    }
}
