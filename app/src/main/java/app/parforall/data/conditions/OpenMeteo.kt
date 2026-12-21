package app.parforall.data.conditions

import app.parforall.domain.geo.LatLng
import app.parforall.domain.playslike.Weather
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Fetches a JSON text. Throws [IOException] on any failure. */
fun interface JsonHttp {
    @Throws(IOException::class)
    fun get(url: String): String
}

/** Plain HTTPS with a generic User-Agent. */
class UrlJsonHttp : JsonHttp {
    override fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("User-Agent", "ParForAll-Android")
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Open-Meteo's free weather and elevation services (no key). Only course locations are sent,
 * never the golfer's own position.
 */
class OpenMeteo(private val http: JsonHttp, private val base: String = "https://api.open-meteo.com/v1") {
    private val json = Json { ignoreUnknownKeys = true }

    /** Weather now at [at] (rounded to about 1 km). */
    fun weather(at: LatLng): Weather {
        val url = "$base/forecast?latitude=${fmt(at.lat, 2)}&longitude=${fmt(at.lon, 2)}" +
            "&current=temperature_2m,wind_speed_10m,wind_direction_10m,wind_gusts_10m&wind_speed_unit=ms&timezone=GMT"
        return parseWeather(http.get(url))
    }

    /** Ground heights in meters at [points], in order; asks 100 points per request. */
    fun elevations(points: List<LatLng>): List<Double> = points.chunked(MAX_POINTS).flatMap { chunk ->
        val lats = chunk.joinToString(",") { fmt(it.lat, 5) }
        val lons = chunk.joinToString(",") { fmt(it.lon, 5) }
        parseElevations(http.get("$base/elevation?latitude=$lats&longitude=$lons")).also {
            if (it.size != chunk.size) throw IOException("Expected ${chunk.size} heights, got ${it.size}")
        }
    }

    fun parseWeather(text: String): Weather = try {
        val current = json.parseToJsonElement(text).jsonObject["current"]!!.jsonObject
        Weather(
            temperatureC = current.num("temperature_2m"),
            windSpeedMs = current.num("wind_speed_10m"),
            windFromDeg = current.num("wind_direction_10m"),
            gustMs = current["wind_gusts_10m"]?.jsonPrimitive?.doubleOrNull,
        )
    } catch (e: Exception) {
        throw IOException("Unexpected weather answer", e)
    }

    fun parseElevations(text: String): List<Double> = try {
        json.parseToJsonElement(text).jsonObject["elevation"]!!.jsonArray.map { it.jsonPrimitive.double }
    } catch (e: Exception) {
        throw IOException("Unexpected elevation answer", e)
    }

    private fun JsonObject.num(key: String) = this[key]!!.jsonPrimitive.double

    companion object {
        const val MAX_POINTS = 100
        private fun fmt(v: Double, places: Int) = String.format(Locale.US, "%.${places}f", v)
    }
}
