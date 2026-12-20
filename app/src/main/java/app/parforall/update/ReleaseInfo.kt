package app.parforall.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0,
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAsset> = emptyList(),
)

/** An update the user can install. */
data class AvailableUpdate(
    val version: AppVersion,
    val apk: GitHubAsset,
    val checksum: GitHubAsset?,
    val notes: String,
)

object ReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): GitHubRelease = json.decodeFromString(GitHubRelease.serializer(), text)

    /** Returns the update offered by [release] if it is newer than [current], else null. */
    fun availableUpdate(release: GitHubRelease, current: AppVersion): AvailableUpdate? {
        if (release.draft || release.prerelease) return null
        val version = AppVersion.parse(release.tagName) ?: return null
        if (version <= current) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: return null
        val checksum = release.assets.firstOrNull { it.name.equals(apk.name + ".sha256", ignoreCase = true) }
        return AvailableUpdate(version, apk, checksum, release.body?.trim().orEmpty().ifEmpty { release.name.orEmpty() })
    }

    /** Reads the hex digest from a `sha256sum`-style line ("<hex>  file.apk"). */
    fun parseChecksum(text: String): String? =
        text.trim().split(Regex("\\s+")).firstOrNull()?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
}
