package app.parforall.data.conditions

import app.parforall.domain.geo.LatLng
import java.io.IOException
import java.net.URLDecoder

/**
 * Answers like Open-Meteo: ground height from [height], weather [weatherJson]. Records the
 * URLs asked for. [failing] makes every request fail.
 */
class FakeOpenMeteo(
    var height: (LatLng) -> Double = { 0.0 },
    var weatherJson: String = weather(temperatureC = 21.111, windMs = 0.0, fromDeg = 0.0),
    var failing: Boolean = false,
) : JsonHttp {
    val urls = mutableListOf<String>()

    override fun get(url: String): String {
        synchronized(urls) { urls += url }
        if (failing) throw IOException("offline")
        if ("/forecast" in url) return weatherJson
        val q = url.substringAfter('?').split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        val lats = q.getValue("latitude").split(',').map { it.toDouble() }
        val lons = q.getValue("longitude").split(',').map { it.toDouble() }
        if (lats.size > 100) return """{"error":true,"reason":"too many"}"""
        return lats.zip(lons).joinToString(",", "{\"elevation\":[", "]}") { (a, b) -> height(LatLng(a, b)).toString() }
    }

    val elevationRequests get() = synchronized(urls) { urls.count { "/elevation" in it } }
    val weatherRequests get() = synchronized(urls) { urls.count { "/forecast" in it } }

    companion object {
        fun weather(temperatureC: Double, windMs: Double, fromDeg: Double, gustMs: Double = windMs) =
            """{"latitude":42.0,"current_units":{"temperature_2m":"°C"},"current":{"time":"2026-12-21T02:00","interval":900,""" +
                """"temperature_2m":$temperatureC,"wind_speed_10m":$windMs,"wind_direction_10m":$fromDeg,"wind_gusts_10m":$gustMs}}"""
    }
}
