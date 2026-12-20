package app.parforall.domain.geo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/** Where to center a web map and how far to zoom so [points] fill it. */
data class MapFrame(val center: LatLng, val zoom: Double)

object MapFraming {
    /** Ground meters per pixel at zoom 0 on the equator for 256-pixel tiles. */
    private const val MPP_Z0 = 156_543.033_92

    /**
     * Fits [points] into a [widthPx] × [heightPx] view that is turned so [bearingDeg] points up,
     * leaving [paddingPx] on each side. [tileScale] is how much the map enlarges tiles (screen
     * density when tiles are scaled to dpi). The zoom stays within [minZoom]..[maxZoom].
     */
    fun fit(
        points: List<LatLng>,
        bearingDeg: Double,
        widthPx: Int,
        heightPx: Int,
        tileScale: Double,
        paddingPx: Int = 48,
        minZoom: Double = 12.0,
        maxZoom: Double = 20.0,
    ): MapFrame? {
        if (points.isEmpty() || widthPx <= 0 || heightPx <= 0) return null
        val proj = LocalProjection(points.first())
        val t = Geo.toRad(bearingDeg)
        // Screen axes: "up" along the bearing, "right" across it.
        val rotated = points.map { p ->
            val (x, y) = proj.toXY(p)
            Pair(x * cos(t) - y * sin(t), x * sin(t) + y * cos(t))
        }
        val minR = rotated.minOf { it.first }; val maxR = rotated.maxOf { it.first }
        val minU = rotated.minOf { it.second }; val maxU = rotated.maxOf { it.second }
        val midR = (minR + maxR) / 2; val midU = (minU + maxU) / 2
        val center = proj.fromXY(midR * cos(t) + midU * sin(t), -midR * sin(t) + midU * cos(t))
        val w = (widthPx - 2 * paddingPx).coerceAtLeast(1)
        val h = (heightPx - 2 * paddingPx).coerceAtLeast(1)
        val metersPerPx = maxOf((maxR - minR) / w, (maxU - minU) / h, 0.05)
        val zoom = ln(MPP_Z0 * cos(center.lat * PI / 180) / (metersPerPx * tileScale)) / ln(2.0)
        return MapFrame(center, zoom.coerceIn(minZoom, maxZoom))
    }
}
