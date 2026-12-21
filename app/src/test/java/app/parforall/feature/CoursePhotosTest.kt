package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.domain.geo.LatLng
import app.parforall.feature.courses.CourseDetailScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoursePhotosTest {
    @get:Rule val compose = createComposeRule()

    private fun show(c: app.parforall.AppContainer, course: Long) = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides c) { CourseDetailScreen(course, onBack = {}, onEdit = {}, onPlay = null) }
    }

    @Test fun savePhotosForADutchCourseThenDeleteThem() {
        val c = testContainer(photoHttp = fakePhotos())
        val course = runBlocking { c.rounds.details(c.mapTestRound(NL_TEE))!!.round.courseId!! }
        show(c, course)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Save sharp aerial photos from PDOK (Netherlands)", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save photos").performScrollTo().performClick()
        compose.waitUntil(60_000) { compose.onAllNodes(hasText("Saved on this phone", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertThat(c.photos.saved(course)!!.sourceId).isEqualTo("nl-pdok")
        compose.onNodeWithText("Delete photos").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Save photos")).fetchSemanticsNodes().isNotEmpty() }
        assertThat(c.photos.saved(course)).isNull()
    }

    @Test fun aServiceThatIsDownSaysSoAndOffersARetry() {
        val c = testContainer() // no network in tests
        val course = runBlocking { c.rounds.details(c.mapTestRound(LatLng(48.754, 2.075)))!!.round.courseId!! }
        show(c, course)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Save photos")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save photos").performScrollTo().performClick()
        compose.waitUntil(60_000) { compose.onAllNodes(hasText("Try again")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("The photo service isn't answering", substring = true).assertExists()
    }

    @Test fun japanesePhotosAreLiveOnly() {
        val c = testContainer()
        val course = runBlocking { c.rounds.details(c.mapTestRound(LatLng(35.695, 139.45)))!!.round.courseId!! }
        show(c, course)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("can't be saved on the phone", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Save photos").assertDoesNotExist()
    }

    @Test fun noCardWhereThereIsNoFreeSource() {
        val c = testContainer()
        val course = runBlocking { c.rounds.details(c.mapTestRound(UK_TEE))!!.round.courseId!! }
        show(c, course)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("holes", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Satellite photos").assertDoesNotExist()
    }
}
