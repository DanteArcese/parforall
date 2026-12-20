package app.parforall.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReleaseParserTest {
    private val json = """
        {
          "tag_name": "v0.1.12",
          "name": "v0.1.12",
          "body": "Add scorecard (#4)",
          "draft": false,
          "prerelease": false,
          "unknown_field": 1,
          "assets": [
            {"name": "mapping-0.1.12.txt", "browser_download_url": "https://example.test/m.txt", "size": 10},
            {"name": "parforall-0.1.12.apk", "browser_download_url": "https://example.test/a.apk", "size": 1000},
            {"name": "parforall-0.1.12.apk.sha256", "browser_download_url": "https://example.test/a.sha", "size": 90}
          ]
        }
    """.trimIndent()

    private val current = AppVersion.parse("0.1.11")!!

    @Test fun picksApkAndChecksumWhenNewer() {
        val update = ReleaseParser.availableUpdate(ReleaseParser.parse(json), current)!!
        assertThat(update.version.toString()).isEqualTo("0.1.12")
        assertThat(update.apk.name).isEqualTo("parforall-0.1.12.apk")
        assertThat(update.checksum?.name).isEqualTo("parforall-0.1.12.apk.sha256")
        assertThat(update.notes).isEqualTo("Add scorecard (#4)")
    }

    @Test fun noUpdateWhenSameOrOlder() {
        val release = ReleaseParser.parse(json)
        assertThat(ReleaseParser.availableUpdate(release, AppVersion.parse("0.1.12")!!)).isNull()
        assertThat(ReleaseParser.availableUpdate(release, AppVersion.parse("0.2.0")!!)).isNull()
    }

    @Test fun ignoresDraftsPrereleasesAndReleasesWithoutApk() {
        val release = ReleaseParser.parse(json)
        assertThat(ReleaseParser.availableUpdate(release.copy(draft = true), current)).isNull()
        assertThat(ReleaseParser.availableUpdate(release.copy(prerelease = true), current)).isNull()
        assertThat(ReleaseParser.availableUpdate(release.copy(assets = release.assets.take(1)), current)).isNull()
    }

    @Test fun parsesSha256sumOutput() {
        val hex = "a".repeat(64)
        assertThat(ReleaseParser.parseChecksum("$hex  parforall.apk\n")).isEqualTo(hex)
        assertThat(ReleaseParser.parseChecksum("not a checksum")).isNull()
    }
}
