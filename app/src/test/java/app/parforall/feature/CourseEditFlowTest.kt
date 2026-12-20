package app.parforall.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.feature.courses.CourseEditScreen
import app.parforall.ui.LocalAppContainer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CourseEditFlowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun savingWithoutNameShowsErrorThenSaves() {
        val container = testContainer()
        var saved: Long? = null
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                CourseEditScreen(courseId = 0, onDone = { saved = it }, onBack = {})
            }
        }
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("• Give the course a name.").assertIsDisplayed()

        compose.onNodeWithText("Course name").performTextInput("Riverside Links")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(5_000) { saved != null }

        val courses = runBlocking { container.courses.observeCourses().first() }
        assertThat(courses.single().name).isEqualTo("Riverside Links")
        val details = runBlocking { container.courses.details(saved!!) }!!
        assertThat(details.holes).hasSize(18)
        assertThat(details.tees.single().name).isEqualTo("White")
    }
}
