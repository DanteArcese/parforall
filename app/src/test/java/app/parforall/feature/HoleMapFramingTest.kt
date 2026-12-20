package app.parforall.feature

import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.feature.map.HoleMapScreen
import app.parforall.feature.map.MapSetup
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.views.MapView

@RunWith(AndroidJUnit4::class)
class HoleMapFramingTest {
    @get:Rule val compose = createComposeRule()

    @Before fun noDownloads() { MapSetup.downloadTiles = false }

    private fun at(north: Double, east: Double) =
        LatLng(UK_TEE.lat + north / 111_195.0, UK_TEE.lon + east / (111_195.0 * Math.cos(Math.toRadians(UK_TEE.lat))))

    /** Two holes, each with only an OpenStreetMap centerline (no tee or green set), 2 km apart. */
    private fun AppContainer.twoHoleRound(): Long = runBlocking {
        val course = saveTestCourse("Spread Links", holes = 9, par = 4)
        courses.replaceFeatures(course, listOf(
            CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.HOLE_PATH, points = listOf(at(0.0, 0.0), at(200.0, 20.0), at(360.0, 0.0)), closed = false),
            CourseFeatureEntity(courseId = course, holeNumber = 2, type = FeatureType.HOLE_PATH, points = listOf(at(0.0, 2000.0), at(350.0, 2000.0)), closed = false),
        ))
        playTestRound(course)
    }

    private fun mapIn(v: View): MapView? =
        v as? MapView ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { mapIn(g.getChildAt(it)) } }

    @Test fun framesTheSelectedHoleNotTheWholeCourse() {
        val c = testContainer()
        val round = c.twoHoleRound()
        var root: View? = null
        compose.setContent {
            root = LocalView.current.rootView
            CompositionLocalProvider(LocalAppContainer provides c) { HoleMapScreen(round, 1, onBack = {}) }
        }
        compose.waitUntil(5_000) { compose.runOnIdle { mapIn(root!!)?.isLayoutOccurred == true } }
        repeat(4) { compose.mainClock.advanceTimeBy(250); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        compose.runOnIdle {
            val m = mapIn(root!!)!!
            val center = LatLng(m.mapCenter.latitude, m.mapCenter.longitude)
            // Centered on hole 1 (its middle is 180 m north of the start), not between the holes.
            assertThat(Geo.distance(center, at(180.0, 10.0))).isLessThan(60.0)
            // Close enough that a 360 m hole fills the screen: the whole course would need zoom ~14.
            assertThat(m.zoomLevelDouble).isAtLeast(15.5)
        }
    }
}
