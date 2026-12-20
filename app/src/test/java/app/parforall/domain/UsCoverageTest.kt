package app.parforall.domain

import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.UsCoverage
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class UsCoverageTest {
    @Test fun continentalUsIsCovered() {
        listOf(
            36.57 to -121.95, 33.50 to -82.02, 47.60 to -122.33, 25.76 to -80.19, 24.55 to -81.78,
            42.89 to -78.88, 46.79 to -92.10, 46.55 to -87.40, 43.16 to -77.60, 44.31 to -69.78,
            29.76 to -95.37, 31.76 to -106.49, 32.72 to -117.16, 39.74 to -104.99, 40.71 to -74.01,
        ).forEach { (lat, lon) -> assertWithMessage("$lat,$lon").that(UsCoverage.contains(LatLng(lat, lon))).isTrue() }
    }

    @Test fun elsewhereIsNot() {
        listOf(
            43.65 to -79.38, 49.28 to -123.12, 45.50 to -73.57, 48.38 to -89.25, 56.34 to -2.80,
            21.31 to -157.86, 61.22 to -149.90, 31.87 to -116.60, 22.89 to -109.91, 25.69 to -100.32,
            23.13 to -82.38, 18.47 to -66.11,
        ).forEach { (lat, lon) -> assertWithMessage("$lat,$lon").that(UsCoverage.contains(LatLng(lat, lon))).isFalse() }
    }
}
