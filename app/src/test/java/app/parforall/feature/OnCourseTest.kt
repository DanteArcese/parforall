package app.parforall.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.settings.DistanceUnit
import app.parforall.feature.round.PlayRoundScreen
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.ParForAllRoot
import app.parforall.ui.components.KeepScreenOn
import app.parforall.ui.components.Stepper
import app.parforall.ui.theme.ParForAllTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnCourseTest {
    @get:Rule val compose = createComposeRule()

    @Test fun firstRunAsksNameUnitsAndOptionalHandicap() {
        val c = testContainer()
        compose.setContent { ParForAllRoot(c) }
        compose.onNodeWithText("Welcome to Par For All").assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasText("Your name")).performTextInput("Dana")
        compose.onNodeWithText("Meters").performClick()
        val index = compose.onNode(hasSetTextAction() and hasText("Handicap index (optional)"))
        index.performTextInput("99")
        compose.onNodeWithText("Get started").performScrollTo().assertIsNotEnabled()
        index.performTextReplacement("12,4")
        compose.onNodeWithText("Get started").performScrollTo().assertIsEnabled().performClick()

        compose.waitUntil(5_000) { runBlocking { c.settings.current().onboardingDone } }
        runBlocking {
            assertThat(c.players.me().name).isEqualTo("Dana")
            assertThat(c.handicap.current().index).isEqualTo(12.4)
            assertThat(c.settings.current().units).isEqualTo(DistanceUnit.METERS)
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Play").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun skippingKeepsDefaults() {
        val c = testContainer()
        compose.setContent { ParForAllRoot(c) }
        compose.onNodeWithText("Skip for now").performScrollTo().performClick()
        compose.waitUntil(5_000) { runBlocking { c.settings.current().onboardingDone } }
        runBlocking {
            assertThat(c.players.me().name).isEqualTo("Me")
            assertThat(c.handicap.current().manualIndex).isNull()
        }
    }

    @Test fun existingUsersSkipOnboarding() {
        val c = testContainer()
        runBlocking { c.saveTestCourse() }
        compose.setContent { ParForAllRoot(c) }
        compose.waitUntil(5_000) { runBlocking { c.settings.current().onboardingDone } }
    }

    @Test fun keepScreenOnFollowsTheSetting() {
        var on by mutableStateOf(true)
        var view: android.view.View? = null
        compose.setContent {
            view = LocalView.current
            KeepScreenOn(on)
        }
        compose.runOnIdle { assertThat(view!!.keepScreenOn).isTrue() }
        on = false
        compose.runOnIdle { assertThat(view!!.keepScreenOn).isFalse() }
    }

    @Test fun roundScreenKeepsScreenOnByDefault() {
        val c = testContainer()
        val roundId = runBlocking { c.playTestRound(c.saveTestCourse()) }
        var view: android.view.View? = null
        compose.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalAppContainer provides c) { PlayRoundScreen(roundId, onFinished = {}, onExit = {}) }
        }
        compose.onNodeWithText("Hole 1").assertIsDisplayed()
        compose.runOnIdle { assertThat(view!!.keepScreenOn).isTrue() }
    }

    @Test fun scoreButtonsStayLargeWithBigFonts() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                Box(Modifier.width(320.dp)) {
                    Stepper("Score", "4", {}, {}, big = true, caption = "Par")
                }
            }
        }
        compose.onNodeWithContentDescription("More Score").assertIsDisplayed()
            .assertWidthIsAtLeast(64.dp).assertHeightIsAtLeast(64.dp)
        compose.onNodeWithContentDescription("Less Score").assertIsDisplayed().assertWidthIsAtLeast(64.dp)
        compose.onNodeWithText("4").assertIsDisplayed()
    }

    @Test fun roundScreenWorksAtLargestFontScale() {
        val c = testContainer()
        val roundId = runBlocking { c.playTestRound(c.saveTestCourse()) }
        compose.setContent {
            CompositionLocalProvider(
                LocalAppContainer provides c,
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
            ) { PlayRoundScreen(roundId, onFinished = {}, onExit = {}) }
        }
        compose.onAllNodesWithContentDescription("More Score").onFirst().performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).performClick()
        compose.waitUntil(5_000) { runBlocking { c.rounds.details(roundId)!!.me!!.score(1)?.strokes } == 3 }
    }

    @Test fun highContrastUsesBlackOnWhite() {
        var onSurface = Color.Unspecified
        var surface = Color.Unspecified
        compose.setContent {
            ParForAllTheme(mode = app.parforall.ui.theme.ThemeMode.LIGHT, highContrast = true) {
                onSurface = MaterialTheme.colorScheme.onSurface
                surface = MaterialTheme.colorScheme.surface
            }
        }
        compose.runOnIdle {
            assertThat(onSurface).isEqualTo(Color.Black)
            assertThat(surface).isEqualTo(Color.White)
        }
    }
}
