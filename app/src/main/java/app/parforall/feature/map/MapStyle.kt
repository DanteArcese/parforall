package app.parforall.feature.map

import app.parforall.data.settings.DrawnStyle
import app.parforall.data.settings.MapLayer
import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.ImagerySource
import app.parforall.domain.imagery.ImagerySources

private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

object MapStyle {
    /** Shown while tiles load: dark and plain, so there's no flashing grid. */
    val LOADING = argb(255, 38, 50, 40)

    /** Satellite photos exist where a free source covers the course (see ImagerySources). */
    fun satelliteAvailable(at: LatLng?): Boolean = ImagerySources.forLocation(at) != null

    /** The saved choice, or satellite where photos exist and the drawn map elsewhere. */
    fun layerFor(saved: MapLayer?, at: LatLng?): MapLayer {
        val sat = satelliteAvailable(at)
        return when {
            saved == MapLayer.SATELLITE && !sat -> MapLayer.COURSE
            saved != null -> saved
            sat -> MapLayer.SATELLITE
            else -> MapLayer.COURSE
        }
    }

    /** Automatic: Sunlight with high contrast on, Night in dark mode, Yardage book in light mode. */
    fun drawnFor(saved: DrawnStyle, dark: Boolean, highContrast: Boolean): DrawnStyle = when {
        saved != DrawnStyle.AUTO -> saved
        highContrast -> DrawnStyle.SUNLIGHT
        dark -> DrawnStyle.NIGHT
        else -> DrawnStyle.YARDAGE_BOOK
    }

    fun palette(layer: MapLayer, drawn: DrawnStyle): MapPalette = when (layer) {
        MapLayer.SATELLITE -> MapPalettes.satellite
        MapLayer.STREET -> MapPalettes.street
        MapLayer.COURSE -> when (drawn) {
            DrawnStyle.AUTO, DrawnStyle.YARDAGE_BOOK -> MapPalettes.yardageBook
            DrawnStyle.BOLD_FLAT -> MapPalettes.boldFlat
            DrawnStyle.NIGHT -> MapPalettes.night
            DrawnStyle.SUNLIGHT -> MapPalettes.sunlight
        }
    }

    /** [saved]: sharp photos saved on the phone are shown, which the credit says so it's easy to tell. */
    fun attribution(layer: MapLayer, source: ImagerySource? = null, saved: Boolean = false): String = when (layer) {
        MapLayer.COURSE -> "Course data © OpenStreetMap contributors"
        MapLayer.STREET -> MapSetup.ATTRIBUTION
        MapLayer.SATELLITE -> (source?.credit ?: "Imagery: no free photos here") + (if (saved && source != null) " (saved sharp photos)" else "") +
            " · Course data © OpenStreetMap contributors"
    }

    fun label(layer: MapLayer): String = when (layer) {
        MapLayer.COURSE -> "Drawn map"
        MapLayer.STREET -> "Street map"
        MapLayer.SATELLITE -> "Satellite"
    }

    fun label(style: DrawnStyle): String = when (style) {
        DrawnStyle.AUTO -> "Automatic (follows the app theme)"
        DrawnStyle.YARDAGE_BOOK -> "Yardage book"
        DrawnStyle.BOLD_FLAT -> "Bold flat"
        DrawnStyle.NIGHT -> "Night"
        DrawnStyle.SUNLIGHT -> "Sunlight"
    }
}
