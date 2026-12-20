package app.parforall.domain.geo

import app.parforall.domain.shots.ClubDistance
import kotlin.math.cos
import kotlin.math.sin

/** An arc [meters] from where you stand, facing the green, with a label. */
data class Ring(val meters: Double, val label: String, val arc: List<LatLng>, val labelAt: LatLng)

enum class RingMode { OFF, DISTANCES, CLUBS }

object Rings {
    /** Point [meters] from [from] along [bearingDeg] (0 = north, clockwise). */
    fun destination(from: LatLng, bearingDeg: Double, meters: Double): LatLng {
        val t = Geo.toRad(bearingDeg)
        return LocalProjection(from).fromXY(meters * sin(t), meters * cos(t))
    }

    /** An arc of [halfSpanDeg] either side of [bearingDeg], in [steps] segments. */
    fun arc(from: LatLng, bearingDeg: Double, meters: Double, halfSpanDeg: Double = 30.0, steps: Int = 24): List<LatLng> =
        (0..steps).map { i -> destination(from, bearingDeg - halfSpanDeg + 2 * halfSpanDeg * i / steps, meters) }

    /**
     * Round-number distances short of the green: every 50 yards (or meters) from 100, at most
     * [max]. Rings within [margin] meters of the green are left out: the green numbers cover them.
     */
    fun roundDistances(toGreen: Double, yards: Boolean, max: Int = 4, margin: Double = 15.0): List<Pair<Double, String>> {
        val unit = if (yards) 0.9144 else 1.0
        return generateSequence(100) { it + 50 }.takeWhile { it <= 400 }
            .map { it * unit to it.toString() }
            .filter { it.first < toGreen - margin }
            .toList()
            .takeLast(max)
    }

    /**
     * Your clubs' typical distances short of the green (at most [max], spread across the bag,
     * longest first). Labels read like "7 Iron 165".
     */
    fun clubDistances(clubs: List<ClubDistance>, toGreen: Double, yards: Boolean, max: Int = 4, margin: Double = 10.0): List<Pair<Double, String>> {
        val fits = clubs.filter { it.average < toGreen - margin }.sortedByDescending { it.average }
        val picked = if (fits.size <= max) fits else (0 until max).map { i -> fits[i * (fits.size - 1) / (max - 1)] }
        return picked.map { c -> c.average to "${c.clubName} ${Math.round(if (yards) c.average / 0.9144 else c.average)}" }
    }

    /** Arcs facing the green; each label sits just past the arc's right-hand end, off the line of play. */
    fun rings(from: LatLng, green: LatLng, distances: List<Pair<Double, String>>, halfSpanDeg: Double = 22.0): List<Ring> {
        val bearing = Geo.bearing(from, green)
        return distances.map { (m, label) ->
            Ring(m, label, arc(from, bearing, m, halfSpanDeg), destination(from, bearing + halfSpanDeg + 1, m))
        }
    }
}
