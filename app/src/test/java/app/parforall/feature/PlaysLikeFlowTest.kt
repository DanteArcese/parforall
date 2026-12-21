package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.data.conditions.FakeOpenMeteo
import app.parforall.data.location.Fix
import app.parforall.domain.geo.GreenDistances
import app.parforall.domain.geo.LatLng
import app.parforall.domain.playslike.PlaysLikeDistance
import app.parforall.domain.playslike.Weather
import app.parforall.feature.gps.GpsStatus
import app.parforall.feature.gps.RangefinderCard
import app.parforall.feature.map.HoleMapScreen
import app.parforall.feature.map.MapSetup
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class PlaysLikeFlowTest {
    @get:Rule val compose = createComposeRule()

    @Before fun noDownloads() { MapSetup.downloadTiles = false }

    private fun show(c: AppContainer, round: Long) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = {}) }
    }

    /** The green is 350 m north of the tee and 17.5 m higher; 5 m/s of wind from the north, 70 °F. */
    private fun uphillIntoTheWind() = FakeOpenMeteo(
        height = { (it.lat - UK_TEE.lat) * 111_195.0 * 0.05 },
        weatherJson = FakeOpenMeteo.weather(temperatureC = 21.111, windMs = 5.0, fromDeg = 0.0),
    )

    @Test fun holeMapShowsHowTheShotPlays() {
        val meteo = uphillIntoTheWind()
        val c = testContainer(conditionsHttp = meteo)
        show(c, c.mapTestRound(UK_TEE))
        // 350 m = 383 yds; +17.5 m uphill, +39 m into an 11 mph wind = 445 yds.
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("plays 445", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Tee → green center: 383 yds · plays 445", substring = true).assertExists()
        compose.onNodeWithText("Plays like: uphill +19 · into wind +43").assertExists()
        compose.onNodeWithText("Wind 11 mph from N · 70°F").assertExists()
        // Nothing in the bag reaches 445: the longest club, at its typical distance.
        compose.onNodeWithText("Club: Driver (typical 220 yds)").assertExists()
        // Only the course's area was sent: no request names anywhere but around the course.
        meteo.urls.forEach { assertThat(it).startsWith("https://api.open-meteo.com/v1/") }
    }

    @Test fun turnedOffInSettingsNothingIsFetched() {
        val meteo = uphillIntoTheWind()
        val c = testContainer(conditionsHttp = meteo)
        runBlocking { c.settings.setPlaysLike(false) }
        show(c, c.mapTestRound(UK_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Tee → green center", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        assertThat(meteo.urls).isEmpty()
        assertThat(compose.onAllNodes(hasText("plays", substring = true)).fetchSemanticsNodes()).isEmpty()
    }

    @Test fun offlineShowsPlainDistances() {
        val c = testContainer(conditionsHttp = FakeOpenMeteo(failing = true))
        show(c, c.mapTestRound(UK_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Tee → green center: 383 yds. Tap", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertThat(compose.onAllNodes(hasText("Wind", substring = true)).fetchSemanticsNodes()).isEmpty()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Club: Driver", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun clubIsPickedForHowTheShotPlaysWithYourOwnDistances() {
        val c = testContainer(conditionsHttp = FakeOpenMeteo(height = { (it.lat - UK_TEE.lat) * 111_195.0 * 0.05 }))
        val round = c.mapTestRound(UK_TEE)
        runBlocking {
            // Three driver shots of 330 m: enough for an own average.
            val bag = c.shots.bag()
            val other = c.mapTestRound(LatLng(UK_TEE.lat + 0.05, UK_TEE.lon))
            val rp = c.rounds.details(other)!!.players.first().player.id
            val driver = bag.first { it.name == "Driver" }
            listOf(1, 2, 3).forEach { h ->
                c.shots.mark(rp, h, LatLng(UK_TEE.lat + 0.05, UK_TEE.lon + h * 0.01), driver, app.parforall.data.db.Lie.TEE)
                c.shots.mark(rp, h, LatLng(UK_TEE.lat + 0.05 + 330 / 111_195.0, UK_TEE.lon + h * 0.01), bag.first { it.name == "SW" }, app.parforall.data.db.Lie.FAIRWAY)
            }
        }
        show(c, round)
        // 350 m plays 367.5 m uphill (calm, 70 °F): still the driver, now with its own average (361 yds).
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Club: Driver (your avg 361 yds)")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun rangefinderShowsPlaysLikeUnderTheCenter() {
        val fix = Fix(LatLng(0.0, 0.0), 4f, 0)
        compose.setContent {
            RangefinderCard(
                GpsStatus.Live(fix, GreenDistances(123.4, 137.2, 150.9)), yards = true, hole = 3,
                suggestion = null, onEnableGps = {}, onGoToHole = {},
                playsLike = PlaysLikeDistance(137.2, elevation = -6.0, wind = 9.0, temperature = 2.0),
                weather = Weather(temperatureC = 10.0, windSpeedMs = 4.0, windFromDeg = 200.0, gustMs = 8.0),
            )
        }
        compose.onNodeWithText("150").assertIsDisplayed()
        compose.onNodeWithText("Plays like 156").assertIsDisplayed() // 142.2 m
        compose.onNodeWithText("downhill -7 · into wind +10 · cold +2").assertIsDisplayed()
        compose.onNodeWithText("Wind 9 mph from S, gusts 18 · 50°F").assertIsDisplayed()
    }
}
