package app.parforall.domain.playslike

import kotlin.math.abs
import kotlin.math.cos

/** Weather at the course. The wind blows from [windFromDeg] (0 = north, clockwise). */
data class Weather(
    val temperatureC: Double,
    val windSpeedMs: Double,
    val windFromDeg: Double,
    val gustMs: Double? = null,
)

/**
 * How far a shot plays and why. Each part is in meters: positive makes the shot play longer.
 * A part is null when its data is missing (no elevation or no weather).
 */
data class PlaysLikeDistance(
    val actual: Double,
    val elevation: Double?,
    val wind: Double?,
    val temperature: Double?,
) {
    val total: Double get() = actual + (elevation ?: 0.0) + (wind ?: 0.0) + (temperature ?: 0.0)
    val hasData: Boolean get() = elevation != null || wind != null || temperature != null
}

/**
 * Rules of thumb used by caddies and launch-monitor studies, kept simple on purpose:
 * - slope: every meter up adds a meter, every meter down takes one off;
 * - wind: the part blowing along the shot; a headwind adds 1% per mph, a tailwind takes
 *   off 0.5% per mph (it hurts more than it helps);
 * - temperature: about 1.3% per 10 °F away from 70 °F (cold air is denser, the ball is livelier warm).
 */
object PlaysLike {
    const val MPH_PER_MS = 2.236936
    const val HEADWIND_PER_MPH = 0.010
    const val TAILWIND_PER_MPH = 0.005
    const val TEMPERATURE_PER_F = 0.0013
    const val NEUTRAL_F = 70.0

    /** Shots shorter than this are putts and chips: only the slope counts. */
    const val MIN_FULL_SHOT_M = 40.0

    fun distance(actual: Double, shotBearingDeg: Double, rise: Double?, weather: Weather?): PlaysLikeDistance {
        val full = actual >= MIN_FULL_SHOT_M
        return PlaysLikeDistance(
            actual = actual,
            elevation = rise,
            wind = weather?.takeIf { full }?.let { wind(actual, shotBearingDeg, it) },
            temperature = weather?.takeIf { full }?.let { temperature(actual, it.temperatureC) },
        )
    }

    /** Wind along the shot in mph: positive into the golfer's face, negative behind. */
    fun headwindMph(shotBearingDeg: Double, weather: Weather): Double =
        weather.windSpeedMs * MPH_PER_MS * cos(Math.toRadians(weather.windFromDeg - shotBearingDeg))

    fun wind(actual: Double, shotBearingDeg: Double, weather: Weather): Double {
        val head = headwindMph(shotBearingDeg, weather)
        return actual * head * if (head >= 0) HEADWIND_PER_MPH else TAILWIND_PER_MPH
    }

    fun temperature(actual: Double, celsius: Double): Double {
        val f = (celsius * 9 / 5 + 32).coerceIn(20.0, 110.0)
        return actual * (NEUTRAL_F - f) * TEMPERATURE_PER_F
    }

    /** Compass point the wind blows from, such as "SW". */
    fun compass(deg: Double): String {
        val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val i = Math.floorMod(Math.round(deg / 45.0).toInt(), 8)
        return names[i]
    }

    /** Whether the adjustment is worth showing: at least one yard or meter. */
    fun differs(d: PlaysLikeDistance): Boolean = d.hasData && abs(d.total - d.actual) >= 0.9
}
