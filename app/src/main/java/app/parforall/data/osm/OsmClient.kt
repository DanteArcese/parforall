package app.parforall.data.osm

import app.parforall.domain.geo.LatLng
import app.parforall.domain.osm.CourseImporter
import app.parforall.domain.osm.CourseSearchResult
import app.parforall.domain.osm.ImportedCourse
import app.parforall.domain.osm.OsmParsers
import app.parforall.domain.osm.OverpassQueries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/** A network problem described in plain words. */
class OsmNetworkException(message: String) : IOException(message)

/**
 * Talks to OpenStreetMap's public services: Nominatim (search by name) and Overpass (nearby
 * courses, course geometry). Sends only the search text or area; a generic User-Agent.
 */
class OsmClient(
    private val overpassUrl: String = "https://overpass-api.de/api/interpreter",
    private val nominatimUrl: String = "https://nominatim.openstreetmap.org/search",
    /** Waits before retrying when a server is busy (429/502/503/504) or times out. */
    private val retryDelaysMs: List<Long> = listOf(3_000, 8_000),
) {
    suspend fun searchByName(query: String): List<CourseSearchResult> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val first = OsmParsers.nominatim(get("$nominatimUrl?format=jsonv2&limit=25&q=$q"))
        if (first.isNotEmpty() || query.contains("golf", ignoreCase = true)) return@withContext first
        val golf = URLEncoder.encode("${query.trim()} golf", "UTF-8")
        OsmParsers.nominatim(get("$nominatimUrl?format=jsonv2&limit=25&q=$golf"))
    }

    suspend fun nearby(position: LatLng, radiusMeters: Int = 25_000): List<CourseSearchResult> = withContext(Dispatchers.IO) {
        OsmParsers.overpassSearch(overpass(OverpassQueries.nearby(position, radiusMeters)))
    }

    suspend fun download(osmType: String, osmId: Long): ImportedCourse = withContext(Dispatchers.IO) {
        val elements = OsmParsers.overpass(overpass(OverpassQueries.course(osmType, osmId)))
        CourseImporter.build(osmType, osmId, elements)
    }

    private fun overpass(query: String): String = withRetry {
        val body = "data=" + URLEncoder.encode(query, "UTF-8")
        val conn = open(overpassUrl)
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
        } catch (e: IOException) {
            conn.disconnect()
            throw OsmNetworkException(UNREACHABLE)
        }
        read(conn)
    }

    private fun get(url: String): String = withRetry { read(open(url)) }

    /** Public OpenStreetMap servers are often briefly overloaded; try again a couple of times. */
    private fun withRetry(call: () -> String): String {
        var attempt = 0
        while (true) {
            try {
                return call()
            } catch (e: BusyException) {
                if (attempt >= retryDelaysMs.size) throw OsmNetworkException(BUSY)
                Thread.sleep(retryDelaysMs[attempt++])
            }
        }
    }

    private class BusyException : IOException()

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 20_000
        readTimeout = 90_000
        setRequestProperty("User-Agent", "ParForAll-Android")
        setRequestProperty("Accept", "application/json")
    }

    private fun read(conn: HttpURLConnection): String {
        try {
            val code = try { conn.responseCode } catch (e: SocketTimeoutException) {
                throw BusyException()
            } catch (e: IOException) {
                throw OsmNetworkException(UNREACHABLE)
            }
            when {
                code in BUSY_CODES -> throw BusyException()
                code !in 200..299 -> throw OsmNetworkException("OpenStreetMap returned an error ($code). Try again later.")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        val BUSY_CODES = setOf(429, 502, 503, 504)
        const val BUSY = "OpenStreetMap's server is busy right now. Try again in a few minutes, or search by name instead."
        const val UNREACHABLE = "Couldn't reach OpenStreetMap. Check your connection and try again."
    }
}
