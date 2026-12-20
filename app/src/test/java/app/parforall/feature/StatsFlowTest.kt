package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.feature.stats.StatsScreen
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatsFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptyStateThenStatsAndFilters() {
        val c = testContainer()
        compose.setContent { CompositionLocalProvider(LocalAppContainer provides c) { StatsScreen() } }
        compose.onNodeWithText("Finish a round to see your stats here.").assertIsDisplayed()

        runBlocking {
            val nine = c.saveTestCourse("Short Nine")                       // par 27
            val long = c.saveTestCourse("Long Meadow", holes = 18, par = 4) // par 72
            c.playTestRound(long, strokes = 5, finish = true, startedAt = 1_000) // 90
            c.playTestRound(long, strokes = 4, finish = true, startedAt = 2_000) // 72
            c.playTestRound(nine, strokes = 5, finish = true, startedAt = 3_000) // 45
        }
        compose.onNodeWithText("3 rounds").assertIsDisplayed()
        compose.onNodeWithText("81.0").assertIsDisplayed()  // 18-hole average
        compose.onNodeWithText("45.0").assertIsDisplayed()  // 9-hole average
        compose.onNodeWithText("Scores on 45 holes").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("18 holes only").performScrollTo().performClick()
        compose.onNodeWithText("2 rounds").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Last 5").performScrollTo().performClick()
        compose.onNodeWithText("2 rounds").performScrollTo().assertIsDisplayed()
    }
}
