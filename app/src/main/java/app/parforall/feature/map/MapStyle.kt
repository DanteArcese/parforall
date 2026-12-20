package app.parforall.feature.map

import app.parforall.data.db.FeatureType
import app.parforall.data.settings.MapLayer
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.UsCoverage

/** How one course shape is painted. Colors are ARGB. */
data class ShapeStyle(val fill: Int, val stroke: Int, val strokeWidth: Float)

private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

object MapStyle {
    /** Rough: the background of the course view. */
    val ROUGH = argb(255, 74, 124, 54)

    /** Shown while tiles load: dark and plain, so there's no flashing grid. */
    val LOADING = argb(255, 38, 50, 40)

    /** Satellite photos exist only for the continental US. */
    fun satelliteAvailable(at: LatLng?): Boolean = at != null && UsCoverage.contains(at)

    /** The saved choice, or satellite where photos exist and the painted course view elsewhere. */
    fun layerFor(saved: MapLayer?, at: LatLng?): MapLayer {
        val sat = satelliteAvailable(at)
        return when {
            saved == MapLayer.SATELLITE && !sat -> MapLayer.COURSE
            saved != null -> saved
            sat -> MapLayer.SATELLITE
            else -> MapLayer.COURSE
        }
    }

    fun attribution(layer: MapLayer): String = when (layer) {
        MapLayer.COURSE -> "Course data © OpenStreetMap contributors"
        MapLayer.STREET -> MapSetup.ATTRIBUTION
        MapLayer.SATELLITE -> "Imagery: USGS The National Map, USDA NAIP · Course data © OpenStreetMap contributors"
    }

    fun label(layer: MapLayer): String = when (layer) {
        MapLayer.COURSE -> "Course"
        MapLayer.STREET -> "Street map"
        MapLayer.SATELLITE -> "Satellite"
    }

    /** Null means the shape isn't drawn on this layer. */
    fun shape(type: FeatureType, layer: MapLayer): ShapeStyle? = when (layer) {
        MapLayer.COURSE -> when (type) {
            FeatureType.ROUGH -> ShapeStyle(argb(255, 66, 112, 48), 0, 0f)
            FeatureType.FAIRWAY -> ShapeStyle(argb(255, 124, 179, 66), argb(255, 85, 139, 47), 2f)
            FeatureType.TEE -> ShapeStyle(argb(255, 124, 179, 66), argb(255, 51, 105, 30), 2f)
            FeatureType.GREEN -> ShapeStyle(argb(255, 156, 204, 101), argb(255, 51, 105, 30), 3f)
            FeatureType.BUNKER -> ShapeStyle(argb(255, 245, 230, 180), argb(255, 190, 170, 110), 2f)
            FeatureType.WATER -> ShapeStyle(argb(255, 66, 165, 245), argb(255, 21, 101, 192), 2f)
            FeatureType.LATERAL_WATER -> ShapeStyle(argb(255, 66, 165, 245), argb(255, 211, 47, 47), 3f)
            else -> ShapeStyle(argb(60, 255, 255, 255), argb(120, 0, 0, 0), 1f)
        }
        MapLayer.SATELLITE -> when (type) {
            FeatureType.ROUGH -> null
            FeatureType.FAIRWAY -> ShapeStyle(argb(30, 200, 255, 160), argb(170, 200, 255, 160), 2f)
            FeatureType.TEE -> ShapeStyle(0, argb(200, 255, 255, 255), 2f)
            FeatureType.GREEN -> ShapeStyle(argb(50, 180, 255, 140), argb(230, 255, 255, 255), 3f)
            FeatureType.BUNKER -> ShapeStyle(0, argb(230, 255, 224, 130), 2.5f)
            FeatureType.WATER -> ShapeStyle(0, argb(230, 100, 181, 246), 2.5f)
            FeatureType.LATERAL_WATER -> ShapeStyle(0, argb(230, 239, 83, 80), 2.5f)
            else -> null
        }
        MapLayer.STREET -> when (type) {
            FeatureType.GREEN -> ShapeStyle(argb(255, 102, 187, 106), argb(160, 0, 0, 0), 2f)
            FeatureType.FAIRWAY -> ShapeStyle(argb(170, 129, 199, 132), argb(160, 0, 0, 0), 2f)
            FeatureType.TEE -> ShapeStyle(argb(255, 67, 160, 71), argb(160, 0, 0, 0), 2f)
            FeatureType.BUNKER -> ShapeStyle(argb(255, 232, 217, 168), argb(160, 0, 0, 0), 2f)
            FeatureType.WATER -> ShapeStyle(argb(255, 100, 181, 246), argb(160, 0, 0, 0), 2f)
            FeatureType.LATERAL_WATER -> ShapeStyle(argb(255, 100, 181, 246), argb(255, 244, 67, 54), 2f)
            FeatureType.ROUGH -> ShapeStyle(argb(90, 56, 142, 60), argb(160, 0, 0, 0), 2f)
            else -> ShapeStyle(argb(80, 200, 200, 200), argb(160, 0, 0, 0), 2f)
        }
    }
}
