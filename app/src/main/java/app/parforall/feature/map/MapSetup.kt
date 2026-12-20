package app.parforall.feature.map

import android.content.Context
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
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

    /** osmdroid settings: generic User-Agent, tile cache in the app's private cache dir. */
    fun init(context: Context) {
        Configuration.getInstance().apply {
            userAgentValue = "ParForAll-Android"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
    }
}
