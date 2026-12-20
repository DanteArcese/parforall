package app.parforall.feature

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.data.db.HoleEntity
import app.parforall.data.location.Fix
import app.parforall.domain.geo.GreenDistances
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.LocalProjection
import app.parforall.feature.gps.GpsStatus
import app.parforall.feature.gps.RangefinderCard
import app.parforall.feature.round.CourseGeo
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RangefinderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsFrontCenterBackInYards() {
        val fix = Fix(LatLng(0.0, 0.0), 4f, 0)
        compose.setContent {
            RangefinderCard(GpsStatus.Live(fix, GreenDistances(123.4, 137.2, 150.9)), yards = true, hole = 3,
                suggestion = null, onEnableGps = {}, onGoToHole = {})
        }
        compose.onNodeWithText("135").assertIsDisplayed()  // 123.4 m
        compose.onNodeWithText("150").assertIsDisplayed()  // 137.2 m
        compose.onNodeWithText("165").assertIsDisplayed()  // 150.9 m
        compose.onNodeWithText("GPS ±4 yds · distances in yds").assertIsDisplayed()
    }

    @Test fun permissionPromptAndSuggestion() {
        var enabled = false
        var went = 0
        compose.setContent {
            RangefinderCard(GpsStatus.NoPermission, yards = false, hole = 1, suggestion = 2,
                onEnableGps = { enabled = true }, onGoToHole = { went = it })
        }
        compose.onNodeWithText("Turn on GPS distances").performClick()
        compose.onNodeWithText("On the tee of hole 2? Go to hole 2").performClick()
        assertThat(enabled).isTrue()
        assertThat(went).isEqualTo(2)
    }

    @Test fun greenOutlineFoundByCenterEvenWhenAssignedElsewhere() {
        val p = LocalProjection(LatLng(45.0, -93.0))
        val square = listOf(p.fromXY(-10.0, -10.0), p.fromXY(10.0, -10.0), p.fromXY(10.0, 10.0), p.fromXY(-10.0, 10.0))
        val c = p.fromXY(0.0, 0.0)
        val geo = CourseGeo(
            holes = mapOf(1 to HoleEntity(1, 1, greenLat = c.lat, greenLon = c.lon), 2 to HoleEntity(1, 2)),
            features = listOf(CourseFeatureEntity(courseId = 1, holeNumber = 9, type = FeatureType.GREEN, points = square, closed = true)),
        )
        assertThat(geo.greenOutline(1)).isEqualTo(square) // double green shared with hole 9
        assertThat(geo.greenOutline(2)).isNull()
        assertThat(geo.greenCenter(2)).isNull()
    }
}
