package app.parforall.feature.map

import android.content.Context
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex
import java.io.File

object MapSetup {
    const val ATTRIBUTION = "© OpenStreetMap contributors"

    /** OpenStreetMap's standard tiles from the one host listed in CLAUDE.md. */
    val osmTiles = XYTileSource(
        "OpenStreetMap", 0, 19, 256, ".png",
        arrayOf("https://tile.openstreetmap.org/"),
        ATTRIBUTION,
        TileSourcePolicy(
            2,
            TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE or
                TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL or TileSourcePolicy.FLAG_USER_AGENT_NORMALIZED,
        ),
    )

    /**
     * USGS aerial photos (USDA NAIP) from The National Map, continental US only. The tile cache
     * stops at zoom 16 (about 2.4 m per pixel); closer zooms enlarge those tiles. ArcGIS tile URLs
     * are level/row/column.
     */
    val usgsImagery = object : OnlineTileSourceBase(
        "USGSImagery", 0, USGS_MAX_ZOOM, 256, "",
        arrayOf("https://basemap.nationalmap.gov/arcgis/rest/services/USGSImageryOnly/MapServer/tile/"),
        "USGS The National Map",
        TileSourcePolicy(
            2,
            TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE or
                TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL or TileSourcePolicy.FLAG_USER_AGENT_NORMALIZED,
        ),
    ) {
        override fun getTileURLString(index: Long): String = usgsTileUrl(baseUrl, MapTileIndex.getZoom(index), MapTileIndex.getX(index), MapTileIndex.getY(index))
    }

    const val USGS_MAX_ZOOM = 16

    /** Off in tests, so they never download tiles. */
    @Volatile var downloadTiles = true

    fun usgsTileUrl(base: String, zoom: Int, x: Int, y: Int) = "$base$zoom/$y/$x"

    /** osmdroid settings: generic User-Agent, tile cache in the app's private cache dir. */
    fun init(context: Context) {
        Configuration.getInstance().apply {
            userAgentValue = "ParForAll-Android"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
    }
}
