package app.parforall.feature

import app.parforall.data.db.FeatureType
import app.parforall.data.settings.MapLayer
import app.parforall.feature.map.MapSetup
import app.parforall.feature.map.MapStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MapStyleTest {
    @Test fun defaultLayerDependsOnWhereTheCourseIs() {
        assertThat(MapStyle.layerFor(null, US_TEE)).isEqualTo(MapLayer.SATELLITE)
        assertThat(MapStyle.layerFor(null, UK_TEE)).isEqualTo(MapLayer.COURSE)
        assertThat(MapStyle.layerFor(null, null)).isEqualTo(MapLayer.COURSE)
        assertThat(MapStyle.layerFor(MapLayer.STREET, US_TEE)).isEqualTo(MapLayer.STREET)
        assertThat(MapStyle.layerFor(MapLayer.SATELLITE, UK_TEE)).isEqualTo(MapLayer.COURSE)
    }

    @Test fun usgsTilesAreLevelRowColumn() {
        assertThat(MapSetup.usgsTileUrl("https://h/tile/", 16, 10571, 25450)).isEqualTo("https://h/tile/16/25450/10571")
        assertThat(MapSetup.USGS_MAX_ZOOM).isEqualTo(16)
    }

    @Test fun satelliteDrawsOutlinesNotFills() {
        val bunker = MapStyle.shape(FeatureType.BUNKER, MapLayer.SATELLITE)!!
        assertThat(bunker.fill).isEqualTo(0)
        assertThat(MapStyle.shape(FeatureType.ROUGH, MapLayer.SATELLITE)).isNull()
        assertThat(MapStyle.shape(FeatureType.GREEN, MapLayer.COURSE)!!.fill ushr 24).isEqualTo(255)
        assertThat(MapStyle.attribution(MapLayer.SATELLITE)).contains("USGS")
    }
}
