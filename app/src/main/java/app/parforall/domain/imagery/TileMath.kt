package app.parforall.domain.imagery

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sinh
import kotlin.math.tan

/** A lat/lon box. */
data class Bounds(val south: Double, val west: Double, val north: Double, val east: Double) {
    val center get() = LatLng((south + north) / 2, (west + east) / 2)
    val widthMeters get() = Geo.distance(LatLng(center.lat, west), LatLng(center.lat, east))
    val heightMeters get() = Geo.distance(LatLng(south, center.lon), LatLng(north, center.lon))

    companion object {
        /** The box around [points], grown by [padMeters] on every side. */
        fun around(points: List<LatLng>, padMeters: Double): Bounds? {
            if (points.isEmpty()) return null
            val dLat = padMeters / 111_195.0
            val midLat = points.map { it.lat }.average()
            val dLon = padMeters / (111_195.0 * cos(Math.toRadians(midLat)))
            return Bounds(
                points.minOf { it.lat } - dLat, points.minOf { it.lon } - dLon,
                points.maxOf { it.lat } + dLat, points.maxOf { it.lon } + dLon,
            )
        }

        fun centeredOn(at: LatLng, halfMeters: Double) = around(listOf(at), halfMeters)!!
    }
}

/** Web Mercator meters. */
data class MercatorBox(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

/** Tiles x in [xs], y in [ys] at zoom [z] (XYZ numbering, y = 0 at the top). */
data class TileRange(val z: Int, val xs: IntRange, val ys: IntRange) {
    val count: Int get() = (xs.last - xs.first + 1) * (ys.last - ys.first + 1)
    fun tiles(): List<Triple<Int, Int, Int>> = ys.flatMap { y -> xs.map { x -> Triple(z, x, y) } }
}

object TileMath {
    private const val R = 6_378_137.0
    private const val HALF = PI * R

    fun tileX(lon: Double, z: Int): Int = floor((lon + 180) / 360 * (1 shl z)).toInt().coerceIn(0, (1 shl z) - 1)

    fun tileY(lat: Double, z: Int): Int {
        val r = Math.toRadians(lat)
        return floor((1 - asinh(tan(r)) / PI) / 2 * (1 shl z)).toInt().coerceIn(0, (1 shl z) - 1)
    }

    /** Northwest corner of a tile. */
    fun corner(z: Int, x: Int, y: Int): LatLng {
        val n = (1 shl z).toDouble()
        return LatLng(Math.toDegrees(atan(sinh(PI * (1 - 2 * y / n)))), x / n * 360 - 180)
    }

    fun mercator(z: Int, xs: IntRange, ys: IntRange): MercatorBox {
        val size = 2 * HALF / (1 shl z)
        return MercatorBox(-HALF + xs.first * size, HALF - (ys.last + 1) * size, -HALF + (xs.last + 1) * size, HALF - ys.first * size)
    }

    fun covering(b: Bounds, z: Int) = TileRange(z, tileX(b.west, z)..tileX(b.east, z), tileY(b.north, z)..tileY(b.south, z))

    /** Tiles to save at each zoom from [minZoom] to [maxZoom]. */
    fun plan(b: Bounds, minZoom: Int, maxZoom: Int): List<TileRange> = (minZoom..maxZoom).map { covering(b, it) }

    /** [range] cut into squares of at most [size] × [size] tiles, for exporting in pieces. */
    fun blocks(range: TileRange, size: Int): List<TileRange> =
        range.ys.chunked(size).flatMap { ys -> range.xs.chunked(size).map { xs -> TileRange(range.z, xs.first()..xs.last(), ys.first()..ys.last()) } }

    /** NAIP image-service export of exactly the tiles in [block], 256 pixels per tile. */
    fun naipExportUrl(block: TileRange): String {
        val m = mercator(block.z, block.xs, block.ys)
        val w = (block.xs.last - block.xs.first + 1) * 256
        val h = (block.ys.last - block.ys.first + 1) * 256
        return "${ImagerySources.NAIP_EXPORT_URL}?bbox=${m.minX},${m.minY},${m.maxX},${m.maxY}" +
            "&bboxSR=3857&imageSR=3857&size=$w,$h&format=jpg&f=image"
    }
}

/** The ground to save photos for: the course's shapes and holes, or around its center. */
object PhotoArea {
    const val PAD_METERS = 80.0
    /** Larger than any real course; beyond this, mapping data is probably wrong. */
    const val MAX_SIDE_METERS = 4_000.0
    const val DEFAULT_HALF_METERS = 800.0

    fun forCourse(points: List<LatLng>, center: LatLng?): Bounds? {
        val b = Bounds.around(points, PAD_METERS)
        val fallback = (center ?: b?.center)?.let { Bounds.centeredOn(it, DEFAULT_HALF_METERS) }
        return if (b == null || b.widthMeters > MAX_SIDE_METERS || b.heightMeters > MAX_SIDE_METERS) fallback else b
    }

    /** Lowest zoom saved: a whole hole on screen. */
    const val MIN_ZOOM = 15

    fun plan(b: Bounds, source: ImagerySource): List<TileRange> = TileMath.plan(b, MIN_ZOOM, source.savedMaxZoom)

    /** Rough size on the phone: about 18 KB per saved tile. */
    fun estimateBytes(plan: List<TileRange>): Long = plan.sumOf { it.count } * 18_000L
}
