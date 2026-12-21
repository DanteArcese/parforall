package app.parforall.data.conditions

import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import app.parforall.domain.playslike.ElevationGrid
import app.parforall.domain.playslike.Weather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Ground heights and weather for plays-like distances. Heights are fetched once per course
 * and kept in a file; weather is kept for [weatherMaxAgeMs]. Failures give null: the app
 * then shows plain distances.
 */
class ConditionsRepository(
    private val dir: File,
    private val meteo: OpenMeteo,
    private val now: () -> Long = System::currentTimeMillis,
    private val weatherMaxAgeMs: Long = 15 * 60_000L,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val grids = mutableMapOf<Long, ElevationGrid>()
    private var weatherCache: Triple<LatLng, Long, Weather>? = null

    /** Heights over [area] of course [courseId]; fetched once and saved. */
    suspend fun elevation(courseId: Long, area: Bounds): ElevationGrid? = lock.withLock {
        grids[courseId]?.takeIf { covers(it.bounds, area) }?.let { return it }
        withContext(Dispatchers.IO) {
            val file = File(dir, "course-$courseId.json")
            val saved = runCatching { json.decodeFromString<SavedGrid>(file.readText()).toGrid() }.getOrNull()
            val grid = saved?.takeIf { covers(it.bounds, area) } ?: try {
                val (rows, cols) = ElevationGrid.size(area)
                ElevationGrid(area, rows, cols, meteo.elevations(ElevationGrid.points(area, rows, cols))).also {
                    dir.mkdirs()
                    val part = File(dir, "${file.name}.part")
                    part.writeText(json.encodeToString(SavedGrid.serializer(), SavedGrid.of(it)))
                    part.renameTo(file)
                }
            } catch (e: IOException) {
                null
            }
            grid?.also { grids[courseId] = it }
        }
    }

    /** Weather at [at], from cache when fresh and nearby (within about 2 km). */
    suspend fun weather(at: LatLng): Weather? = lock.withLock {
        weatherCache?.let { (where, time, w) ->
            if (now() - time < weatherMaxAgeMs && near(where, at)) return w
        }
        withContext(Dispatchers.IO) {
            try {
                meteo.weather(at).also { weatherCache = Triple(at, now(), it) }
            } catch (e: IOException) {
                null
            }
        }
    }

    fun delete(courseId: Long) {
        grids.remove(courseId)
        File(dir, "course-$courseId.json").delete()
    }

    private fun near(a: LatLng, b: LatLng) = kotlin.math.abs(a.lat - b.lat) < 0.02 && kotlin.math.abs(a.lon - b.lon) < 0.02

    /** A saved grid still serves when it holds the asked area (course edits rarely grow it). */
    private fun covers(have: Bounds, want: Bounds): Boolean {
        val slack = 0.0005 // about 50 m
        return have.south <= want.south + slack && have.west <= want.west + slack &&
            have.north >= want.north - slack && have.east >= want.east - slack
    }

    @Serializable
    private data class SavedGrid(
        val south: Double, val west: Double, val north: Double, val east: Double,
        val rows: Int, val cols: Int, val heights: List<Double>,
    ) {
        fun toGrid() = ElevationGrid(Bounds(south, west, north, east), rows, cols, heights)

        companion object {
            fun of(g: ElevationGrid) = SavedGrid(g.bounds.south, g.bounds.west, g.bounds.north, g.bounds.east, g.rows, g.cols, g.heights)
        }
    }
}
