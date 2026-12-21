package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.AppContainer
import app.parforall.feature.practice.PracticeScreen
import app.parforall.feature.practice.PracticeSessionScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PracticeFlowTest {
    @get:Rule val compose = createComposeRule()

    /** The practice list and a session, switched like the app's navigation does. */
    private fun show(c: AppContainer) = compose.setContent {
        var session by androidx.compose.runtime.remember { mutableStateOf<Long?>(null) }
        CompositionLocalProvider(LocalAppContainer provides c) {
            val s = session
            if (s == null) PracticeScreen(onOpenSession = { session = it }, onBack = {})
            else PracticeSessionScreen(s, onBack = { session = null })
        }
    }

    private fun list() = compose.onNode(hasScrollAction())

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    @Test fun countAPuttingSetAndSeeProgress() {
        val c = testContainer()
        show(c)
        compose.onNodeWithText("Start practice").performClick()
        waitFor("Short putts")
        compose.onNodeWithText("Short putts").performClick()
        waitFor("Holed: 0 of 0")
        compose.onNodeWithText("3 ft").assertExists() // the first suggested distance is picked
        repeat(7) { compose.onNodeWithText("✓ Holed").performClick() }
        repeat(4) { compose.onNodeWithText("✗ Missed").performClick() }
        compose.onNodeWithText("Undo").performClick()
        compose.onNodeWithText("Holed: 7 of 10").assertExists()
        compose.onNodeWithText("Save set").performScrollTo().performClick()
        waitFor("Short putts · 3 ft")
        compose.onNodeWithText("Holed: 7/10 (70%)").assertExists()
        compose.onNodeWithText("Finish practice").performClick()

        waitFor("Your progress")
        compose.onNodeWithText("70% of 10 · 1 session").assertExists()
        compose.onNodeWithText("1 drill · 7/10 (70%)").assertExists()
        val s = runBlocking { c.database.practice().allSessions() }.single()
        assertThat(s.session.finishedAt).isNotNull()
        assertThat(s.sets.single().distanceMeters!!).isWithin(0.001).of(0.9144)
    }

    @Test fun rangeSetWithAClubAndOwnDrill() {
        val c = testContainer()
        show(c)
        compose.onNodeWithText("Start practice").performClick()
        waitFor("Short putts")
        list().performScrollToNode(hasText("Target practice"))
        compose.onNodeWithText("Target practice").performClick()
        waitFor("7 Iron")
        compose.onNodeWithText("Save set").assertIsNotEnabled()
        compose.onNodeWithText("7 Iron").performScrollTo().performClick()
        repeat(3) { compose.onNodeWithText("✓ On target").performClick() }
        compose.onNodeWithText("✗ Missed").performClick()
        compose.onNodeWithText("Save set").performScrollTo().performClick() // early: 4 balls are enough
        waitFor("Target practice · 7 Iron")

        list().performScrollToNode(hasText("Your own drill"))
        compose.onNodeWithText("Your own drill").performClick()
        compose.onNodeWithText("Name").performTextInput("Gate drill")
        compose.onNodeWithText("Putting").performClick()
        compose.onNodeWithText("Start").performClick()
        waitFor("✓ Success")
        compose.onNodeWithText("✓ Success").performClick()
        compose.onNodeWithText("Save set").performScrollTo().performClick()
        waitFor("Gate drill")
        val sets = runBlocking { c.database.practice().allSessions() }.single().sortedSets
        assertThat(sets.map { Triple(it.name, it.clubName, it.successes to it.attempts) })
            .containsExactly(Triple("Target practice", "7 Iron", 3 to 4), Triple("Gate drill", "", 1 to 1)).inOrder()
        assertThat(sets[1].area).isEqualTo(app.parforall.domain.practice.PracticeArea.PUTTING)

        compose.onNodeWithContentDescription("Remove Gate drill").performClick()
        compose.waitUntil(5_000) { runBlocking { c.database.practice().allSessions() }.single().sets.size == 1 }
    }

    @Test fun leavingAnEmptySessionSavesNothingAndDeletingRemovesOne() {
        val c = testContainer()
        show(c)
        compose.onNodeWithText("Start practice").performClick()
        waitFor("Leave without saving")
        compose.onNodeWithText("Leave without saving").performClick()
        waitFor("Start practice")
        assertThat(runBlocking { c.database.practice().allSessions() }).isEmpty()

        val id = runBlocking { c.practice.startOrContinue() }
        compose.onNodeWithText("Continue practice").assertExists()
        assertThat(runBlocking { c.practice.startOrContinue() }).isEqualTo(id) // one session at a time
        compose.onNodeWithText("Continue practice").performClick()
        compose.onNodeWithContentDescription("Delete session").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(5_000) { runBlocking { c.database.practice().allSessions() }.isEmpty() }
    }

    @Test fun homeCardOpensPracticeOrTheSessionInProgress() {
        val c = testContainer()
        var opened = false
        var continued: Long? = null
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides c) {
                app.parforall.feature.practice.PracticeCard(onOpen = { opened = true }, onContinue = { continued = it })
            }
        }
        compose.onNodeWithText("Practice").performClick()
        assertThat(opened).isTrue()
        val id = runBlocking { c.practice.startOrContinue() }
        waitFor("Practice in progress")
        compose.onNodeWithText("Practice in progress").performClick()
        assertThat(continued).isEqualTo(id)
    }
}
