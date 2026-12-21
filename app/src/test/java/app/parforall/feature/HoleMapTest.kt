package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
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
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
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

    @Test fun satelliteNeedsAFreePhotoSource() {
        val c = testContainer()
        show(c, c.mapTestRound(UK_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Course data © OpenStreetMap contributors")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Satellite (not available here)").assertIsNotEnabled()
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

    @Test fun traceModeOffersKindsAndNeedsThreePoints() {
        val c = testContainer()
        show(c, c.mapTestRound(UK_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Trace")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Trace").performClick()
        compose.onNodeWithText("Trace a shape").assertExists()
        compose.onNodeWithText("Penalty area").performScrollTo().performClick()
        compose.onNodeWithText("Tap the map at points around the edge of the penalty area", substring = true).assertExists()
        compose.onNodeWithText("Finish").assertIsNotEnabled()
        compose.onNodeWithText("Undo point").assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Trace").assertExists()
        compose.onNodeWithText("Trace a shape").assertDoesNotExist()
    }

    /** Taps the osmdroid map [dx], [dy] pixels from its center, as a finger would. */
    private fun tapMap(root: android.view.View, dx: Float, dy: Float) {
        fun find(v: android.view.View): org.osmdroid.views.MapView? = v as? org.osmdroid.views.MapView
            ?: (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        compose.runOnIdle {
            val m = find(root)!!
            val x = m.width / 2f + dx; val y = m.height / 2f + dy
            val t = android.os.SystemClock.uptimeMillis()
            m.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0))
            m.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 50, android.view.MotionEvent.ACTION_UP, x, y, 0))
        }
        // Single taps are confirmed once the double-tap window has passed.
        org.robolectric.shadows.ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS)
        compose.waitForIdle()
    }

    @Test fun tracingABunkerSavesItAndItCanBeDeleted() {
        val c = testContainer()
        val round = c.mapTestRound(UK_TEE)
        var root: android.view.View? = null
        compose.setContent {
            root = androidx.compose.ui.platform.LocalView.current.rootView
            CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = {}) }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Trace")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Trace").performClick()
        compose.onNodeWithText("Bunker").performClick()
        tapMap(root!!, -40f, -40f)
        tapMap(root!!, 40f, -40f)
        compose.onNodeWithText("2 points. Keep tapping around the edge, then Finish.").assertExists()
        tapMap(root!!, 40f, 40f)
        tapMap(root!!, 0f, 120f)
        compose.onNodeWithText("Undo point").performClick()
        compose.onNodeWithText("3 points. Keep tapping around the edge, then Finish.").assertExists()
        compose.onNodeWithText("Finish").performClick()
        val course = runBlocking { c.rounds.details(round)!!.round.courseId!! }
        compose.waitUntil(5_000) { runBlocking { c.courses.features(course) }.any { it.edited } }
        val traced = runBlocking { c.courses.features(course) }.single { it.edited }
        assertThat(traced.type).isEqualTo(FeatureType.BUNKER)
        assertThat(traced.holeNumber).isEqualTo(1)
        assertThat(traced.points).hasSize(3)

        // Tapping inside it offers to delete it.
        tapMap(root!!, 20f, -20f)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("You traced this bunker.")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Delete shape").performClick()
        compose.waitUntil(5_000) { runBlocking { c.courses.features(course) }.none { it.edited } }
    }

    @Test fun dutchCourseOpensOnDutchPhotos() {
        val c = testContainer()
        show(c, c.mapTestRound(NL_TEE))
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Beeldmateriaal Nederland", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Save sharp photos for this course", substring = true).assertExists()
    }

    @Test fun savingSharpPhotosAddsThemToTheMap() {
        val c = testContainer(photoHttp = fakePhotos())
        val round = c.mapTestRound(US_TEE)
        var root: android.view.View? = null
        compose.setContent {
            root = androidx.compose.ui.platform.LocalView.current.rootView
            CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = {}) }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Imagery: USGS", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Save sharp photos for this course", substring = true).performClick()
        val course = runBlocking { c.rounds.details(round)!!.round.courseId!! }
        compose.waitUntil(60_000) { c.photos.saved(course) != null }
        compose.waitUntil(5_000) {
            compose.runOnIdle { mapIn(root!!)!!.overlays.any { it is org.osmdroid.views.overlay.TilesOverlay } }
        }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Sharp photos saved on this phone").assertIsNotEnabled()
        compose.onNodeWithText("Imagery: USGS", substring = true).assertTextContains("(saved sharp photos)", substring = true)
        c.photos.delete(course)
    }

    @Test fun satellitePhotosAreDrawnAtFullScreenResolution() {
        val c = testContainer()
        var root: android.view.View? = null
        val round = c.mapTestRound(US_TEE)
        compose.setContent {
            root = androidx.compose.ui.platform.LocalView.current.rootView
            CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = {}) }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Imagery: USGS", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        // Photos at full resolution (enlarged tiles looked blurry); the drawn and street maps stay enlarged.
        compose.runOnIdle { assertThat(mapIn(root!!)!!.isTilesScaledToDpi).isFalse() }
        compose.onNodeWithContentDescription("Map layer").performClick()
        compose.onNodeWithText("Street map").performClick()
        compose.waitUntil(5_000) { compose.runOnIdle { mapIn(root!!)!!.isTilesScaledToDpi } }
    }

    private fun mapIn(v: android.view.View): org.osmdroid.views.MapView? = v as? org.osmdroid.views.MapView
        ?: (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { mapIn(g.getChildAt(it)) } }
}

val NL_TEE = LatLng(52.3720, 4.5560)

/** A photo service that answers every request with a plain green image of the size asked for. */
fun fakePhotos() = app.parforall.data.imagery.PhotoHttp { url ->
    val (w, h) = Regex("size=(\\d+),(\\d+)").find(url)?.destructured?.let { (a, b) -> a.toInt() to b.toInt() } ?: (256 to 256)
    val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.rgb(60, 150, 70)) }
    java.io.ByteArrayOutputStream().also { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
}
