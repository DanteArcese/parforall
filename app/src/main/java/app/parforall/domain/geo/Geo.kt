package app.parforall.domain.geo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    const val EARTH_RADIUS_M = 6_371_008.8
    const val YARDS_PER_METER = 1.0936133

    fun toRad(d: Double) = d * PI / 180
    fun toDeg(r: Double) = r * 180 / PI

    /** Great-circle distance in meters. */
    fun distance(a: LatLng, b: LatLng): Double {
        val dLat = toRad(b.lat - a.lat)
        val dLon = toRad(b.lon - a.lon)
        val h = sin(dLat / 2).let { it * it } + cos(toRad(a.lat)) * cos(toRad(b.lat)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** Initial bearing from [a] to [b] in degrees, 0 = north, clockwise. */
    fun bearing(a: LatLng, b: LatLng): Double {
        val y = sin(toRad(b.lon - a.lon)) * cos(toRad(b.lat))
        val x = cos(toRad(a.lat)) * sin(toRad(b.lat)) - sin(toRad(a.lat)) * cos(toRad(b.lat)) * cos(toRad(b.lon - a.lon))
        return (toDeg(atan2(y, x)) + 360) % 360
    }

    fun centroid(points: List<LatLng>): LatLng? {
        if (points.isEmpty()) return null
        val ring = openRing(points)
        if (ring.size < 3) return LatLng(ring.map { it.lat }.average(), ring.map { it.lon }.average())
        val proj = LocalProjection(ring.first())
        val xy = ring.map(proj::toXY)
        var area = 0.0; var cx = 0.0; var cy = 0.0
        for (i in xy.indices) {
            val (x0, y0) = xy[i]
            val (x1, y1) = xy[(i + 1) % xy.size]
            val cross = x0 * y1 - x1 * y0
            area += cross; cx += (x0 + x1) * cross; cy += (y0 + y1) * cross
        }
        if (abs(area) < 1e-9) return LatLng(ring.map { it.lat }.average(), ring.map { it.lon }.average())
        return proj.fromXY(cx / (3 * area), cy / (3 * area))
    }

    /** Area of a polygon in square meters (closed or open ring). */
    fun area(polygon: List<LatLng>): Double {
        val ring = openRing(polygon)
        if (ring.size < 3) return 0.0
        val proj = LocalProjection(ring.first())
        val pts = ring.map(proj::toXY)
        var twice = 0.0
        for (i in pts.indices) {
            val (x1, y1) = pts[i]; val (x2, y2) = pts[(i + 1) % pts.size]
            twice += x1 * y2 - x2 * y1
        }
        return abs(twice) / 2
    }

    /** Ray-casting point-in-polygon test (closed or open ring). */
    fun contains(polygon: List<LatLng>, p: LatLng): Boolean {
        val ring = openRing(polygon)
        if (ring.size < 3) return false
        var inside = false
        var j = ring.lastIndex
        for (i in ring.indices) {
            val a = ring[i]; val b = ring[j]
            if ((a.lat > p.lat) != (b.lat > p.lat) &&
                p.lon < (b.lon - a.lon) * (p.lat - a.lat) / (b.lat - a.lat) + a.lon
            ) inside = !inside
            j = i
        }
        return inside
    }

    /** Shortest distance in meters from [p] to a polyline (or polygon outline). */
    fun distanceToLine(p: LatLng, line: List<LatLng>): Double {
        if (line.isEmpty()) return Double.MAX_VALUE
        if (line.size == 1) return distance(p, line[0])
        val proj = LocalProjection(p)
        val pts = line.map(proj::toXY)
        var best = Double.MAX_VALUE
        for (i in 0 until pts.lastIndex) best = minOf(best, segmentDistance(0.0, 0.0, pts[i], pts[i + 1]))
        return best
    }

    /** Distance from a polygon: 0 inside, else distance to its outline. */
    fun distanceToArea(p: LatLng, polygon: List<LatLng>): Double =
        if (contains(polygon, p)) 0.0 else distanceToLine(p, closeRing(polygon))

    private fun segmentDistance(px: Double, py: Double, a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
        val (ax, ay) = a; val (bx, by) = b
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0.0, 1.0)
        val cx = ax + t * dx - px; val cy = ay + t * dy - py
        return sqrt(cx * cx + cy * cy)
    }

    /**
     * Distances (meters, from [from]) at which the ray from [from] through [toward] crosses
     * the polygon's edges, sorted. Used for the front and back of a green.
     */
    fun rayCrossings(from: LatLng, toward: LatLng, polygon: List<LatLng>): List<Double> {
        val ring = closeRing(polygon)
        if (ring.size < 4) return emptyList()
        val proj = LocalProjection(from)
        val (tx, ty) = proj.toXY(toward)
        val len = sqrt(tx * tx + ty * ty)
        if (len == 0.0) return emptyList()
        val dx = tx / len; val dy = ty / len
        val pts = ring.map(proj::toXY)
        val hits = mutableListOf<Double>()
        for (i in 0 until pts.lastIndex) {
            val (ax, ay) = pts[i]; val (bx, by) = pts[i + 1]
            val ex = bx - ax; val ey = by - ay
            val denom = dx * ey - dy * ex
            if (abs(denom) < 1e-12) continue
            val t = (ax * ey - ay * ex) / denom          // along the ray
            val u = (ax * dy - ay * dx) / denom          // along the edge
            if (t >= 0 && u in 0.0..1.0) hits += t
        }
        return hits.sorted()
    }

    /** Point [meters] along the way from [a] toward [b]. */
    fun interpolate(a: LatLng, b: LatLng, meters: Double): LatLng {
        val proj = LocalProjection(a)
        val (x, y) = proj.toXY(b)
        val len = sqrt(x * x + y * y)
        if (len == 0.0) return a
        return proj.fromXY(x / len * meters, y / len * meters)
    }

    fun lineLength(line: List<LatLng>): Double = line.zipWithNext { a, b -> distance(a, b) }.sum()

    private fun openRing(points: List<LatLng>) =
        if (points.size > 1 && points.first() == points.last()) points.dropLast(1) else points

    fun closeRing(points: List<LatLng>) =
        if (points.size > 1 && points.first() != points.last()) points + points.first() else points
}

/** Equirectangular projection around [origin]: good to centimeters over a golf hole. */
class LocalProjection(private val origin: LatLng) {
    private val cosLat = cos(Geo.toRad(origin.lat))
    private val k = Geo.EARTH_RADIUS_M * PI / 180

    fun toXY(p: LatLng): Pair<Double, Double> = Pair((p.lon - origin.lon) * k * cosLat, (p.lat - origin.lat) * k)
    fun fromXY(x: Double, y: Double): LatLng = LatLng(origin.lat + y / k, origin.lon + x / (k * cosLat))
}
