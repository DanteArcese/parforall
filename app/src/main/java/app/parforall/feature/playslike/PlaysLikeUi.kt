package app.parforall.feature.playslike

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.Rangefinder
import app.parforall.domain.imagery.PhotoArea
import app.parforall.domain.playslike.ElevationGrid
import app.parforall.domain.playslike.PlaysLike
import app.parforall.domain.playslike.PlaysLikeDistance
import app.parforall.domain.playslike.Weather
import app.parforall.feature.round.CourseGeo
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** What plays-like distances are worked out from on one course. Either part may be missing. */
data class PlaysLikeConditions(val grid: ElevationGrid?, val weather: Weather?) {
    fun distance(from: LatLng, to: LatLng): PlaysLikeDistance =
        PlaysLike.distance(Geo.distance(from, to), Geo.bearing(from, to), grid?.rise(from, to), weather)
}

/**
 * Ground heights and weather for the course of [geo], while plays-like distances are on in
 * Settings. Weather refreshes every 15 minutes. Null when turned off.
 */
@Composable
fun rememberPlaysLike(courseId: Long?, geo: CourseGeo?): PlaysLikeConditions? {
    val container = LocalAppContainer.current
    val enabled by remember { container.settings.settings }.collectAsStateWithLifecycle(null)
    if (courseId == null || geo == null || enabled?.playsLike != true) return null
    val points = remember(courseId, geo) {
        geo.features.flatMap { it.points } + geo.holes.values.flatMap { listOfNotNull(it.tee, it.greenCenter) }
    }
    val area = remember(points) { PhotoArea.forCourse(points, null) } ?: return null
    var grid by remember(courseId) { mutableStateOf<ElevationGrid?>(null) }
    var weather by remember { mutableStateOf<Weather?>(null) }
    LaunchedEffect(courseId, area) { grid = container.conditions.elevation(courseId, area) }
    LaunchedEffect(area.center) {
        while (true) {
            weather = container.conditions.weather(area.center) ?: weather
            delay(if (weather == null) 2 * 60_000L else 15 * 60_000L)
        }
    }
    return PlaysLikeConditions(grid, weather)
}

object PlaysLikeText {
    /** "plays 158", or null when it plays the same as the real distance. */
    fun short(d: PlaysLikeDistance?, yards: Boolean): String? =
        d?.takeIf { PlaysLike.differs(it) }?.let { "plays ${Rangefinder.toUnits(it.total, yards)}" }

    /** "uphill +6 · into wind +4 · cold +2": the parts worth a yard or meter. */
    fun breakdown(d: PlaysLikeDistance, yards: Boolean): String = buildList {
        fun part(meters: Double?, up: String, down: String) {
            val v = meters?.let { (if (yards) it * Geo.YARDS_PER_METER else it).roundToInt() } ?: return
            if (v != 0) add("${if (v > 0) up else down} ${if (v > 0) "+" else ""}$v")
        }
        part(d.elevation, "uphill", "downhill")
        part(d.wind, "into wind", "downwind")
        part(d.temperature, "cold", "warm")
    }.joinToString(" · ")

    /** "Wind 9 mph from SW, gusts 15 · 48°F", in mph/°F with yards, km/h/°C with meters. */
    fun weather(w: Weather, yards: Boolean): String {
        fun speed(ms: Double) = if (yards) (ms * PlaysLike.MPH_PER_MS).roundToInt() else (ms * 3.6).roundToInt()
        val unit = if (yards) "mph" else "km/h"
        val s = speed(w.windSpeedMs)
        val wind = if (s == 0) "Calm" else "Wind $s $unit from ${PlaysLike.compass(w.windFromDeg)}"
        val gusts = w.gustMs?.let { speed(it) }?.takeIf { it >= s + 5 }?.let { ", gusts $it" }.orEmpty()
        val temp = if (yards) "${(w.temperatureC * 9 / 5 + 32).roundToInt()}°F" else "${w.temperatureC.roundToInt()}°C"
        return "$wind$gusts · $temp"
    }
}
