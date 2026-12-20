package app.parforall.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppVersionTest {
    @Test fun parsesTagsAndSuffixes() {
        assertThat(AppVersion.parse("v0.1.42")).isEqualTo(AppVersion(listOf(0, 1, 42)))
        assertThat(AppVersion.parse("0.1.7-debug")).isEqualTo(AppVersion(listOf(0, 1, 7)))
        assertThat(AppVersion.parse(" 1.2 ")).isEqualTo(AppVersion(listOf(1, 2)))
    }

    @Test fun rejectsGarbage() {
        assertThat(AppVersion.parse("latest")).isNull()
        assertThat(AppVersion.parse("")).isNull()
    }

    @Test fun comparesNumericallyNotAlphabetically() {
        assertThat(AppVersion.parse("0.1.10")!!).isGreaterThan(AppVersion.parse("0.1.9")!!)
        assertThat(AppVersion.parse("0.2.0")!!).isGreaterThan(AppVersion.parse("0.1.99")!!)
    }

    @Test fun missingPartsCountAsZero() {
        assertThat(AppVersion.parse("0.1")!!.compareTo(AppVersion.parse("0.1.0")!!)).isEqualTo(0)
    }
}
