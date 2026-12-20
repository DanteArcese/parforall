package app.parforall.feature

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.BuildConfig
import app.parforall.feature.about.AboutScreen
import app.parforall.feature.about.DeviceInfo
import app.parforall.feature.about.Feedback
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.net.URLDecoder

@RunWith(AndroidJUnit4::class)
class AboutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun feedbackIssueHasOnlyAppAndPhoneDetails() {
        val url = Feedback.issueUrl("owner/repo", DeviceInfo("0.1.42", "16", 36, "Acme Phone 9"))
        assertThat(url).startsWith("https://github.com/owner/repo/issues/new?title=Feedback%3A%20&body=")
        assertThat(url).doesNotContain("+")
        val body = URLDecoder.decode(url.substringAfter("body="), "UTF-8")
        assertThat(body).contains("App version: 0.1.42")
        assertThat(body).contains("Android: 16 (API 36)")
        assertThat(body).contains("Device: Acme Phone 9")
        assertThat(body).contains("don't include personal details")
    }

    @Test fun aboutShowsLicenseAttributionAndSendsFeedback() {
        compose.setContent { AboutScreen(onBack = {}) }
        compose.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").assertExists()
        compose.onNodeWithText("License: GNU GPL version 3").assertExists()
        compose.onNodeWithText("osmdroid").performScrollTo()
        compose.onNodeWithText("© OpenStreetMap contributors").assertExists()

        compose.onNodeWithText("Send feedback").performScrollTo().performClick()
        val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertThat(started.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(started.data.toString()).startsWith("https://github.com/${BuildConfig.GITHUB_REPO}/issues/new?")
        assertThat(started.data.toString()).contains("App%20version%3A%20${BuildConfig.VERSION_NAME}")
    }
}
