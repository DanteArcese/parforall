package app.parforall.feature.about

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.net.toUri
import app.parforall.BuildConfig
import java.net.URLEncoder

/** What a feedback report says about the phone. Nothing personal: no name, location or scores. */
data class DeviceInfo(val appVersion: String, val android: String, val sdk: Int, val device: String) {
    companion object {
        fun current() = DeviceInfo(
            appVersion = BuildConfig.VERSION_NAME,
            android = Build.VERSION.RELEASE ?: "?",
            sdk = Build.VERSION.SDK_INT,
            device = listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }.joinToString(" ").ifBlank { "?" },
        )
    }
}

object Feedback {
    /** A pre-filled "new issue" page on GitHub. The user reviews and submits it in their browser. */
    fun issueUrl(repo: String, info: DeviceInfo): String {
        val body = """
            |**What happened, or what would you like?**
            |
            |
            |**Steps to reproduce (if it's a problem)**
            |1.
            |
            |---
            |App version: ${info.appVersion}
            |Android: ${info.android} (API ${info.sdk})
            |Device: ${info.device}
            |
            |_Please don't include personal details. This page is public._
        """.trimMargin()
        return "https://github.com/$repo/issues/new?title=${enc("Feedback: ")}&body=${enc(body)}"
    }

    fun open(context: Context, repo: String = BuildConfig.GITHUB_REPO) =
        openLink(context, issueUrl(repo, DeviceInfo.current()))

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

fun openLink(context: Context, url: String) {
    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
