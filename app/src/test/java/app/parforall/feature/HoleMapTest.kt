package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.data.settings.DrawnStyle
import app.parforall.data.settings.MapLayer
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.RingMode
import app.parforall.feature.map.HoleMapScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import app.parforall.feature.map.MapSetup
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A hole map test course: tee at [tee], green 350 m north, a bunker and a pond on the way. */
fun AppContainer.mapTestRound(tee: LatLng): Long = runBlocking {
    fun at(north: Double, east: Double = 0.0) =
        LatLng(tee.lat + north / 111_195.0, tee.lon + east / (111_195.0 * Math.cos(Math.toRadians(tee.lat))))
    fun box(n: Double, e: Double, r: Double) = listOf(at(n - r, e - r), at(n - r, e + r), at(n + r, e + r), at(n + r, e - r))
    val course = saveTestCourse("Map Links", holes = 9, par = 4)
    val hole = courses.details(course)!!.sortedHoles.first()
    val green = at(350.0)
    courses.updateHole(hole.copy(greenLat = green.lat, greenLon = green.lon, teeLat = tee.lat, teeLon = tee.lon))
    courses.replaceFeatures(course, listOf(
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.GREEN, points = box(350.0, 0.0, 15.0), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.BUNKER, points = box(220.0, 20.0, 10.0), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.WATER, points = box(120.0, -10.0, 15.0), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.FAIRWAY, points = box(200.0, 0.0, 120.0), closed = true),
    ))
    playTestRound(course)
}

val US_TEE = LatLng(36.5627, -121.9497)
val UK_TEE = LatLng(56.3433, -2.8030)

@RunWith(AndroidJUnit4::class)
class HoleMapTest {
    @get:Rule val compose = createComposeRule()

    @Before fun noDownloads() { MapSetup.downloadTiles = false }

    private fun show(c: AppContainer, round: Long) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = {}) }
    }

    @Test fun usCourseDefaultsToSatelliteAndRemembersAChoice() {
        val c = testContainer()
        show(c, c.mapTestRound(US_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Imagery: USGS", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Drawn map").performClick()
        compose.waitUntil(5_000) { runBlocking { c.settings.current().mapLayer } == MapLayer.COURSE }
        compose.onNodeWithText("Course data © OpenStreetMap contributors").assertExists()
    }

    @Test fun satelliteIsUsOnly() {
        val c = testContainer()
        show(c, c.mapTestRound(UK_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Course data © OpenStreetMap contributors")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Satellite (US only)").assertIsNotEnabled()
        compose.onNodeWithText("Street map").performClick()
        compose.waitUntil(5_000) { runBlocking { c.settings.current().mapLayer } == MapLayer.STREET }
        compose.onNodeWithText("© OpenStreetMap contributors").assertExists()
        assertThat(runBlocking { c.settings.current().mapLayer }).isEqualTo(MapLayer.STREET)
    }

    @Test fun distanceRingsCanBeChangedAndClubsNeedShots() {
        val c = testContainer()
        show(c, c.mapTestRound(US_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("carry", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("My clubs (mark some shots first)").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Off").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { c.settings.current().ringMode } == RingMode.OFF }
        assertThat(runBlocking { c.settings.current().ringMode }).isEqualTo(RingMode.OFF)
    }

    @Test fun pickingADrawnStyleSwitchesToTheDrawnMap() {
        val c = testContainer()
        show(c, c.realisticHoleRound(US_TEE, turnDeg = 35.0))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Imagery: USGS", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Night").performClick()
        compose.waitUntil(5_000) { runBlocking { c.settings.current().drawnStyle } == DrawnStyle.NIGHT }
        assertThat(runBlocking { c.settings.current().mapLayer }).isEqualTo(MapLayer.COURSE)
        compose.onNodeWithText("Course data © OpenStreetMap contributors").assertExists()
    }

    @Test fun greenCloseUpTogglesAndShowsFrontCenterBack() {
        val c = testContainer()
        show(c, c.realisticHoleRound(UK_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Green: front", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Green").performClick()
        compose.onNodeWithText("Whole hole").assertExists().performClick()
        compose.onNodeWithText("Green").assertExists()
    }

    @Test fun arrowsCycleThroughHolesAndBackReturnsTheHoleShown() {
        val c = testContainer()
        val round = c.mapTestRound(UK_TEE)
        var leftOn = 0
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = { leftOn = it }) }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Hole 1 · Par 4")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Previous hole").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next hole").performClick()
        compose.onNodeWithContentDescription("Next hole").performClick()
        compose.onNodeWithText("Hole 3 · Par 4").assertExists()
        compose.onNodeWithContentDescription("Previous hole").performClick()
        compose.onNodeWithText("Hole 2 · Par 4").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        assertThat(leftOn).isEqualTo(2)
    }
}
