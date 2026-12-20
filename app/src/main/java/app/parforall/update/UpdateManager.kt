package app.parforall.update

import android.content.Context
import app.parforall.BuildConfig
import app.parforall.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: AvailableUpdate) : UpdateState
    data class Downloading(val update: AvailableUpdate, val progress: Float) : UpdateState
    data object Installing : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Checks this repository's GitHub Releases for a newer APK and installs it.
 * Talks only to api.github.com and GitHub's release download hosts; sends no user data.
 */
class UpdateManager(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val currentVersion: AppVersion =
        AppVersion.parse(BuildConfig.VERSION_NAME) ?: AppVersion(listOf(0))

    /** Checks at most once a day when automatic checks are on. Silent unless an update exists. */
    fun checkQuietlyIfDue(now: Long = System.currentTimeMillis()) {
        if (BuildConfig.DEBUG) return
        scope.launch {
            val s = settings.current()
            if (!s.autoCheckUpdates || now - s.lastUpdateCheckMillis < DAY_MILLIS) return@launch
            val result = runCatching { fetchUpdate() }
            settings.setLastUpdateCheck(now)
            result.getOrNull()?.let { _state.value = UpdateState.Available(it) }
        }
    }

    fun checkNow() {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        scope.launch {
            _state.value = try {
                val update = fetchUpdate()
                settings.setLastUpdateCheck(System.currentTimeMillis())
                if (update == null) UpdateState.UpToDate else UpdateState.Available(update)
            } catch (e: IOException) {
                UpdateState.Failed("Couldn't reach GitHub. Check your connection and try again.")
            } catch (e: Exception) {
                UpdateState.Failed("The update information couldn't be read.")
            }
        }
    }

    fun dismiss() {
        _state.value = UpdateState.Idle
    }

    fun downloadAndInstall(update: AvailableUpdate) {
        if (!UpdateInstaller.canInstall(context)) {
            UpdateInstaller.openInstallPermissionSettings(context)
            return
        }
        scope.launch {
            try {
                _state.value = UpdateState.Downloading(update, 0f)
                val apk = download(update)
                _state.value = UpdateState.Installing
                UpdateInstaller.install(context, apk)
            } catch (e: ChecksumMismatch) {
                _state.value = UpdateState.Failed("The download was damaged (checksum mismatch). Please try again.")
            } catch (e: Exception) {
                _state.value = UpdateState.Failed("The download failed. Check your connection and try again.")
            }
        }
    }

    private suspend fun fetchUpdate(): AvailableUpdate? = withContext(Dispatchers.IO) {
        val text = httpGetText("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
        ReleaseParser.availableUpdate(ReleaseParser.parse(text), currentVersion)
    }

    private suspend fun download(update: AvailableUpdate): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "parforall-update.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val conn = open(update.apk.downloadUrl)
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: update.apk.size
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        read += n
                        if (total > 0) _state.value = UpdateState.Downloading(update, read.toFloat() / total)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        update.checksum?.let { asset ->
            val expected = ReleaseParser.parseChecksum(httpGetText(asset.downloadUrl))
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (expected != null && expected != actual) {
                target.delete()
                throw ChecksumMismatch()
            }
        }
        target
    }

    private fun httpGetText(url: String): String {
        val conn = open(url)
        try {
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream")
        conn.setRequestProperty("User-Agent", "ParForAll-Android")
        if (conn.responseCode !in 200..299) {
            val code = conn.responseCode
            conn.disconnect()
            throw IOException("HTTP $code")
        }
        return conn
    }

    private class ChecksumMismatch : Exception()

    companion object {
        private const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
