package app.parforall.feature.map

import android.content.Context
import app.parforall.domain.imagery.ImagerySource
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderArray
import org.osmdroid.tileprovider.modules.ArchiveFileFactory
import org.osmdroid.tileprovider.modules.MapTileApproximater
import org.osmdroid.tileprovider.modules.MapTileFileArchiveProvider
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver
import org.osmdroid.tileprovider.util.SimpleInvalidationHandler
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay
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

    private val liveSources = HashMap<String, OnlineTileSourceBase>()

    /** Live aerial photo tiles from [source]; closer zooms than it serves enlarge its tiles. */
    fun satelliteTiles(source: ImagerySource): OnlineTileSourceBase = synchronized(liveSources) {
        liveSources.getOrPut(source.id) {
            object : OnlineTileSourceBase(
                source.id, 0, source.liveMaxZoom, 256, "", arrayOf(source.tile(0, 0, 0)), source.credit,
                TileSourcePolicy(
                    2,
                    TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE or
                        TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL or TileSourcePolicy.FLAG_USER_AGENT_NORMALIZED,
                ),
            ) {
                override fun getTileURLString(index: Long): String =
                    source.tile(MapTileIndex.getZoom(index), MapTileIndex.getX(index), MapTileIndex.getY(index))
            }
        }
    }

    /**
     * Course photos saved on the phone (an MBTiles file), drawn over the live photos. Past the
     * saved zoom, tiles are enlarged; outside the course, the live layer shows through.
     */
    /**
     * Saved photos drawn over [map]. Tiles are read from the file in the background; each one
     * read redraws the map, or the photos only appear on the next pan or zoom.
     */
    fun savedPhotosOverlay(map: MapView, file: File): TilesOverlay {
        val context = map.context
        val receiver = SimpleRegisterReceiver(context)
        val source = XYTileSource("course-photos-${file.name}", 0, 19, 256, ".jpg", arrayOf())
        val archive = MapTileFileArchiveProvider(receiver, source, arrayOf(ArchiveFileFactory.getArchiveFile(file)))
        val approximate = MapTileApproximater().apply { addProvider(archive) }
        val provider = MapTileProviderArray(source, receiver, arrayOf(archive, approximate))
        provider.tileRequestCompleteHandlers.add(SimpleInvalidationHandler(map))
        return TilesOverlay(provider, context).apply {
            loadingBackgroundColor = android.graphics.Color.TRANSPARENT
            loadingLineColor = android.graphics.Color.TRANSPARENT
            setUseDataConnection(false)
        }
    }

    /** Off in tests, so they never download tiles. */
    @Volatile var downloadTiles = true

    /** osmdroid settings: generic User-Agent, tile cache in the app's private cache dir. */
    fun init(context: Context) {
        Configuration.getInstance().apply {
            userAgentValue = "ParForAll-Android"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
    }
}
