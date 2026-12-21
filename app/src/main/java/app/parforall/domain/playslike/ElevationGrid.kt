package app.parforall.domain.playslike

import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import kotlin.math.ceil

/**
 * Ground heights in meters on a regular grid over [bounds]: [rows] from south to north,
 * [cols] from west to east, row by row. Heights between grid points are interpolated.
 */
data class ElevationGrid(val bounds: Bounds, val rows: Int, val cols: Int, val heights: List<Double>) {
    init {
        require(rows >= 2 && cols >= 2 && heights.size == rows * cols) { "Grid needs rows*cols heights" }
    }

    /** Height at [p]; null outside the grid. */
    fun at(p: LatLng): Double? {
        val fy = (p.lat - bounds.south) / (bounds.north - bounds.south) * (rows - 1)
        val fx = (p.lon - bounds.west) / (bounds.east - bounds.west) * (cols - 1)
        if (fy < 0 || fx < 0 || fy > rows - 1 || fx > cols - 1) return null
        val r = fy.toInt().coerceAtMost(rows - 2)
        val c = fx.toInt().coerceAtMost(cols - 2)
        val ty = fy - r
        val tx = fx - c
        fun h(row: Int, col: Int) = heights[row * cols + col]
        val southEdge = h(r, c) * (1 - tx) + h(r, c + 1) * tx
        val northEdge = h(r + 1, c) * (1 - tx) + h(r + 1, c + 1) * tx
        return southEdge * (1 - ty) + northEdge * ty
    }

    /** How much higher [to] is than [from], in meters; null if either is off the grid. */
    fun rise(from: LatLng, to: LatLng): Double? {
        val a = at(from) ?: return null
        val b = at(to) ?: return null
        return b - a
    }

    companion object {
        /** About the resolution of the free 90 m elevation model. */
        const val SPACING_M = 90.0
        const val MAX_SIDE = 20

        /** Grid size for [bounds]: one point every [SPACING_M], 2 to [MAX_SIDE] per side. */
        fun size(bounds: Bounds): Pair<Int, Int> {
            fun n(meters: Double) = (ceil(meters / SPACING_M).toInt() + 1).coerceIn(2, MAX_SIDE)
            return n(bounds.heightMeters) to n(bounds.widthMeters)
        }

        /** The points to look up, in the order [ElevationGrid.heights] expects. */
        fun points(bounds: Bounds, rows: Int, cols: Int): List<LatLng> = buildList {
            for (r in 0 until rows) for (c in 0 until cols) {
                add(
                    LatLng(
                        bounds.south + (bounds.north - bounds.south) * r / (rows - 1),
                        bounds.west + (bounds.east - bounds.west) * c / (cols - 1),
                    ),
                )
            }
        }
    }
}
