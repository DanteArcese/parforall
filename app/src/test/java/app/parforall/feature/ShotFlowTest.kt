package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.ClubType
import app.parforall.data.db.Lie
import app.parforall.domain.geo.LatLng
import app.parforall.feature.shots.MyBagScreen
import app.parforall.feature.shots.ShotTracker
import app.parforall.feature.shots.move
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShotFlowTest {
    @get:Rule val compose = createComposeRule()

    private val tee = LatLng(45.0, -75.0)
    private fun north(m: Double) = LatLng(45.0 + m / 111_195.0, -75.0)

    /** Plays hole 1 with a driver and a 7 iron, green 380 m from the tee. */
    private fun playedHole(): app.parforall.AppContainer {
        val c = testContainer()
        runBlocking {
            val course = c.saveTestCourse("Long Meadow", holes = 18, par = 4)
            val hole = c.courses.details(course)!!.sortedHoles.first()
            val green = north(380.0)
            c.courses.updateHole(hole.copy(greenLat = green.lat, greenLon = green.lon))
            val round = c.playTestRound(course)
            val rp = c.rounds.details(round)!!.me!!.player.id
            val bag = c.shots.bag()
            c.shots.mark(rp, 1, tee, bag.first { it.name == "Driver" }, Lie.TEE)
            c.shots.mark(rp, 1, north(240.0), bag.first { it.name == "7 Iron" }, Lie.FAIRWAY)
            c.shots.mark(rp, 1, north(375.0), bag.first { it.type == ClubType.PUTTER }, Lie.GREEN)
        }
        return c
    }

    @Test fun markedShotsBecomeClubDistances() {
        val c = playedHole()
        val d = runBlocking { c.shots.observeClubDistances().first() }
        assertThat(d.map { it.clubName }).containsExactly("Driver", "7 Iron").inOrder()
        assertThat(d[0].average).isWithin(1.0).of(240.0)
        assertThat(d[1].average).isWithin(1.0).of(135.0)
    }

    @Test fun defaultBagAndLies() {
        val c = testContainer()
        val bag = runBlocking { c.shots.bag() }
        assertThat(bag).hasSize(14)
        assertThat(runBlocking { c.shots.bag() }).hasSize(14) // seeded once
        assertThat(ShotTracker.defaultLie(0, bag.first())).isEqualTo(Lie.TEE)
        assertThat(ShotTracker.defaultLie(1, bag.first())).isEqualTo(Lie.FAIRWAY)
        assertThat(ShotTracker.defaultLie(1, bag.last())).isEqualTo(Lie.GREEN)
        assertThat(listOf(1, 2, 3).move(2, 0)).containsExactly(3, 1, 2).inOrder()
        assertThat(listOf(1, 2, 3).move(0, -1)).containsExactly(1, 2, 3).inOrder()
    }

    @Test fun myBagShowsDistancesAndAddsClubs() {
        val c = playedHole()
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides c) { MyBagScreen(onBack = {}) } }
        compose.onNodeWithText("Club distances").assertIsDisplayed()
        compose.onNodeWithText("Avg (yds)").assertIsDisplayed()
        assertThat(compose.onAllNodesWithText("262").fetchSemanticsNodes()).isNotEmpty() // 240 m in yards
        compose.onNodeWithContentDescription("Add club").performClick()
        compose.onNode(hasText("Name") and hasSetTextAction()).performTextInput("2 Iron")
        compose.onNodeWithText("Save").assertIsEnabled()
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { runBlocking { c.clubs.clubs().any { it.name == "2 Iron" } } }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("2 Iron"))
        compose.onNodeWithText("2 Iron").assertIsDisplayed()
    }
}
