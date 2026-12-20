package app.parforall.feature

import app.parforall.data.db.FeatureType
import app.parforall.data.settings.DrawnStyle
import app.parforall.data.settings.MapLayer
import app.parforall.feature.map.MapPalettes
import app.parforall.feature.map.MapStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MapStyleTest {
    @Test fun usDefaultsToSatelliteElsewhereToTheDrawnMap() {
        assertThat(MapStyle.layerFor(null, US_TEE)).isEqualTo(MapLayer.SATELLITE)
        assertThat(MapStyle.layerFor(null, UK_TEE)).isEqualTo(MapLayer.COURSE)
        assertThat(MapStyle.layerFor(MapLayer.SATELLITE, UK_TEE)).isEqualTo(MapLayer.COURSE)
        assertThat(MapStyle.layerFor(MapLayer.STREET, US_TEE)).isEqualTo(MapLayer.STREET)
    }

    @Test fun automaticFollowsTheAppTheme() {
        assertThat(MapStyle.drawnFor(DrawnStyle.AUTO, dark = false, highContrast = false)).isEqualTo(DrawnStyle.YARDAGE_BOOK)
        assertThat(MapStyle.drawnFor(DrawnStyle.AUTO, dark = true, highContrast = false)).isEqualTo(DrawnStyle.NIGHT)
        assertThat(MapStyle.drawnFor(DrawnStyle.AUTO, dark = true, highContrast = true)).isEqualTo(DrawnStyle.SUNLIGHT)
        assertThat(MapStyle.drawnFor(DrawnStyle.AUTO, dark = false, highContrast = true)).isEqualTo(DrawnStyle.SUNLIGHT)
    }

    @Test fun aChosenStyleIsKeptWhateverTheTheme() {
        DrawnStyle.entries.filter { it != DrawnStyle.AUTO }.forEach { s ->
            assertThat(MapStyle.drawnFor(s, dark = true, highContrast = true)).isEqualTo(s)
            assertThat(MapStyle.drawnFor(s, dark = false, highContrast = false)).isEqualTo(s)
        }
    }

    @Test fun eachLayerAndStyleHasItsOwnPalette() {
        assertThat(MapStyle.palette(MapLayer.SATELLITE, DrawnStyle.NIGHT)).isSameInstanceAs(MapPalettes.satellite)
        assertThat(MapStyle.palette(MapLayer.STREET, DrawnStyle.NIGHT)).isSameInstanceAs(MapPalettes.street)
        assertThat(MapStyle.palette(MapLayer.COURSE, DrawnStyle.NIGHT)).isSameInstanceAs(MapPalettes.night)
        assertThat(MapStyle.palette(MapLayer.COURSE, DrawnStyle.BOLD_FLAT)).isSameInstanceAs(MapPalettes.boldFlat)
        assertThat(MapStyle.palette(MapLayer.COURSE, DrawnStyle.SUNLIGHT)).isSameInstanceAs(MapPalettes.sunlight)
        assertThat(MapStyle.palette(MapLayer.COURSE, DrawnStyle.YARDAGE_BOOK)).isSameInstanceAs(MapPalettes.yardageBook)
    }

    @Test fun photoLayersKeepThePhotoVisible() {
        // Over tiles there is no painted background, and rough isn't painted over the photo's grass.
        assertThat(MapPalettes.satellite.background).isNull()
        assertThat(MapPalettes.street.background).isNull()
        assertThat(MapPalettes.satellite.shapes).doesNotContainKey(FeatureType.ROUGH)
        assertThat(MapPalettes.satellite.shapes.getValue(FeatureType.BUNKER).fill ushr 24).isLessThan(0x80)
    }

    @Test fun drawnStylesPaintABackgroundAndTheGreen() {
        listOf(MapPalettes.yardageBook, MapPalettes.boldFlat, MapPalettes.night, MapPalettes.sunlight).forEach { p ->
            assertThat(p.background).isNotNull()
            assertThat(p.shapes).containsKey(FeatureType.GREEN)
            assertThat(p.shapes).containsKey(FeatureType.BUNKER)
            assertThat(p.shapes).containsKey(FeatureType.WATER)
        }
        assertThat(MapPalettes.yardageBook.shapes.getValue(FeatureType.GREEN).contours).isGreaterThan(0)
    }

    @Test fun everyStyleHasAMenuLabel() {
        assertThat(DrawnStyle.entries.map { MapStyle.label(it) }.toSet()).hasSize(DrawnStyle.entries.size)
        assertThat(MapStyle.label(MapLayer.COURSE)).isEqualTo("Drawn map")
    }
}
