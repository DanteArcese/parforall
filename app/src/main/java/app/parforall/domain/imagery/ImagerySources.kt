package app.parforall.domain.imagery

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.UsCoverage

/** How a source's photos can be saved on the phone for a course. */
enum class OfflinePhotos {
    /** Live only: the source's terms don't clearly allow keeping copies. */
    NONE,
    /** Save the source's own map tiles. */
    TILES,
    /** USGS NAIP: export large images from the image service and cut them into tiles. */
    NAIP_EXPORT,
}

/**
 * A free aerial photo service. Every host here is listed in CLAUDE.md's network table.
 * [tileUrl] is a live tile template with {z}, {x} and {y}.
 */
data class ImagerySource(
    val id: String,
    val name: String,
    val credit: String,
    val tileUrl: String,
    val liveMaxZoom: Int,
    val offline: OfflinePhotos,
    /** Deepest zoom saved for offline use (19 is about 0.3 m per pixel). */
    val savedMaxZoom: Int,
    private val coverage: List<List<LatLng>>,
    private val coveredBy: ((LatLng) -> Boolean)? = null,
) {
    fun covers(p: LatLng): Boolean = coveredBy?.invoke(p) ?: coverage.any { Geo.contains(it, p) }

    fun tile(z: Int, x: Int, y: Int): String =
        tileUrl.replace("{z}", "$z").replace("{x}", "$x").replace("{y}", "$y")
}

object ImagerySources {
    /** USGS NAIP image service: sharp (0.3–0.6 m) but slow, so it is only used to save photos. */
    const val NAIP_EXPORT_URL = "https://imagery.nationalmap.gov/arcgis/rest/services/USGSNAIPImagery/ImageServer/exportImage"

    private fun box(south: Double, west: Double, north: Double, east: Double) =
        listOf(LatLng(south, west), LatLng(south, east), LatLng(north, east), LatLng(north, west))

    private fun ring(vararg p: Double) = p.toList().chunked(2) { LatLng(it[0], it[1]) }

    val US = ImagerySource(
        id = "us-usgs", name = "USGS (United States)",
        credit = "Imagery: USGS, USDA, The National Map: Orthoimagery",
        tileUrl = "https://basemap.nationalmap.gov/arcgis/rest/services/USGSImageryOnly/MapServer/tile/{z}/{y}/{x}",
        liveMaxZoom = 16, offline = OfflinePhotos.NAIP_EXPORT, savedMaxZoom = 19,
        coverage = emptyList(), coveredBy = UsCoverage::contains,
    )

    val SWITZERLAND = ImagerySource(
        id = "ch-swisstopo", name = "swisstopo (Switzerland)", credit = "Imagery: © swisstopo",
        tileUrl = "https://wmts.geo.admin.ch/1.0.0/ch.swisstopo.swissimage/default/current/3857/{z}/{x}/{y}.jpeg",
        liveMaxZoom = 20, offline = OfflinePhotos.TILES, savedMaxZoom = 19,
        coverage = listOf(ring(
            47.80, 8.60, 47.68, 9.20, 47.50, 9.62, 47.05, 9.50, 46.90, 10.48, 46.55, 10.45, 46.30, 10.12,
            45.85, 9.05, 46.30, 8.45, 45.85, 7.00, 46.15, 6.05, 46.85, 6.40, 47.40, 6.95, 47.58, 7.55, 47.56, 8.20,
        )),
    )

    val AUSTRIA = ImagerySource(
        id = "at-basemap", name = "basemap.at (Austria)", credit = "Imagery: Datenquelle basemap.at (CC BY 4.0)",
        tileUrl = "https://mapsneu.wien.gv.at/basemap/bmaporthofoto30cm/normal/google3857/{z}/{y}/{x}.jpeg",
        liveMaxZoom = 19, offline = OfflinePhotos.TILES, savedMaxZoom = 19,
        coverage = listOf(ring(
            48.95, 15.00, 48.75, 16.95, 48.00, 17.15, 47.00, 16.45, 46.40, 15.65, 46.60, 13.75, 46.70, 12.15,
            47.00, 10.45, 46.88, 9.55, 47.58, 9.55, 47.55, 10.95, 47.70, 12.20, 47.55, 13.00, 48.25, 13.00, 48.75, 13.80,
        )),
    )

    val NETHERLANDS = ImagerySource(
        id = "nl-pdok", name = "PDOK (Netherlands)", credit = "Imagery: Beeldmateriaal Nederland / PDOK (CC BY 4.0)",
        tileUrl = "https://service.pdok.nl/hwh/luchtfotorgb/wmts/v1_0/Actueel_orthoHR/EPSG:3857/{z}/{x}/{y}.jpeg",
        liveMaxZoom = 20, offline = OfflinePhotos.TILES, savedMaxZoom = 19,
        coverage = listOf(ring(
            53.55, 4.75, 53.55, 7.20, 52.25, 7.05, 51.85, 6.70, 51.75, 5.95, 50.75, 6.02, 50.75, 5.65,
            51.25, 5.25, 51.45, 4.40, 51.25, 3.40, 51.60, 3.40, 52.95, 4.55,
        )),
    )

    val FRANCE = ImagerySource(
        id = "fr-ign", name = "IGN (France)", credit = "Imagery: © IGN, Licence Ouverte Etalab 2.0",
        tileUrl = "https://data.geopf.fr/wmts?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=ORTHOIMAGERY.ORTHOPHOTOS" +
            "&STYLE=normal&TILEMATRIXSET=PM&TILEMATRIX={z}&TILEROW={y}&TILECOL={x}&FORMAT=image/jpeg",
        liveMaxZoom = 19, offline = OfflinePhotos.TILES, savedMaxZoom = 19,
        coverage = listOf(
            ring(
                51.10, 2.55, 50.15, 4.20, 49.55, 5.90, 49.00, 8.20, 47.60, 7.55, 46.40, 6.10, 45.85, 7.00, 45.10, 6.90,
                43.75, 7.55, 43.00, 6.00, 43.40, 3.20, 42.40, 3.15, 42.80, 0.70, 43.25, -1.70, 46.00, -1.40,
                47.60, -4.80, 48.75, -4.90, 49.75, -1.90, 50.00, 1.40,
            ),
            ring(43.05, 9.30, 43.05, 9.60, 42.00, 9.60, 41.35, 9.25, 41.95, 8.55), // Corsica
        ),
    )

    val SPAIN = ImagerySource(
        id = "es-pnoa", name = "PNOA (Spain)", credit = "Imagery: PNOA CC BY 4.0 scne.es",
        tileUrl = "https://www.ign.es/wmts/pnoa-ma?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=OI.OrthoimageCoverage" +
            "&STYLE=default&TILEMATRIXSET=GoogleMapsCompatible&TILEMATRIX={z}&TILEROW={y}&TILECOL={x}&FORMAT=image/jpeg",
        liveMaxZoom = 19, offline = OfflinePhotos.TILES, savedMaxZoom = 19,
        coverage = listOf(
            ring(
                43.80, -9.40, 43.75, -1.75, 43.30, -1.75, 42.85, 0.70, 42.45, 3.20, 41.80, 3.40, 40.50, 0.60,
                39.00, 0.30, 38.70, 0.25, 37.60, -0.60, 36.70, -2.10, 36.00, -5.60, 36.90, -6.50, 37.20, -7.45,
                38.20, -7.00, 39.00, -7.40, 39.60, -7.55, 40.20, -6.85, 41.00, -6.85, 41.65, -6.30, 41.95, -7.00,
                41.85, -8.20, 42.10, -8.90, 43.00, -9.40,
            ),
            box(38.60, 1.10, 40.15, 4.40),    // Balearic Islands
            box(27.60, -18.20, 29.50, -13.30), // Canary Islands
        ),
    )

    val JAPAN = ImagerySource(
        id = "jp-gsi", name = "GSI (Japan)", credit = "Imagery: 国土地理院 (GSI Japan)",
        tileUrl = "https://cyberjapandata.gsi.go.jp/xyz/seamlessphoto/{z}/{x}/{y}.jpg",
        liveMaxZoom = 18, offline = OfflinePhotos.NONE, savedMaxZoom = 18,
        coverage = listOf(
            ring(
                45.60, 141.40, 44.50, 146.00, 42.90, 146.00, 41.20, 141.70, 38.00, 142.00, 35.60, 141.00,
                34.60, 139.90, 33.40, 135.80, 30.90, 131.40, 30.90, 129.90, 32.60, 128.50, 33.90, 129.60,
                35.60, 132.50, 36.90, 136.50, 38.00, 138.20, 39.80, 139.60, 41.40, 139.80, 42.20, 139.30, 43.30, 140.20,
            ),
            box(24.00, 122.90, 27.00, 128.40), // Okinawa
        ),
    )

    /** Smaller countries first, so a course near a border gets its own country's photos. */
    val all = listOf(SWITZERLAND, AUSTRIA, NETHERLANDS, FRANCE, SPAIN, JAPAN, US)

    fun forLocation(at: LatLng?): ImagerySource? = at?.let { p -> all.firstOrNull { it.covers(p) } }

    fun byId(id: String?): ImagerySource? = all.firstOrNull { it.id == id }
}
