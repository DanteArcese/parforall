package app.parforall.domain.geo

enum class HazardKind { BUNKER, WATER }

data class Hazard(val kind: HazardKind, val outline: List<LatLng>)

/** Where a label goes; [rightSide] labels start there and extend right, the others end there. */
data class LabelSpot(val at: LatLng, val rightSide: Boolean)

/** Distances in meters from where you stand to the near edge (reach) and far edge (carry). */
data class HazardDistance(val hazard: Hazard, val reach: Double, val carry: Double)

object Hazards {
    /**
     * Reach is the hazard's closest point; carry is its farthest point. Only hazards still in
     * play are kept: their middle is no farther from the green than you are (with 20 m slack).
     */
    fun distances(from: LatLng, green: LatLng?, hazards: List<Hazard>): List<HazardDistance> {
        val toGreen = green?.let { Geo.distance(from, it) }
        return hazards.mapNotNull { h ->
            if (h.outline.size < 3) return@mapNotNull null
            val reach = Geo.distanceToArea(from, h.outline)
            val carry = h.outline.maxOf { Geo.distance(from, it) }
            val center = Geo.centroid(h.outline) ?: return@mapNotNull null
            val inPlay = green == null || toGreen == null || Geo.distance(center, green) < toGreen + 20
            if (inPlay) HazardDistance(h, reach, carry) else null
        }.sortedBy { it.reach }
    }

    /**
     * Where to put a hazard's label: beside it, on the side away from the line from [from] to
     * [green] (right when it straddles the line), [gap] meters clear of its edge.
     */
    fun labelSpot(from: LatLng, green: LatLng?, outline: List<LatLng>, gap: Double = 4.0): LabelSpot? {
        val center = Geo.centroid(outline) ?: return null
        val proj = LocalProjection(from)
        val (gx, gy) = proj.toXY(green ?: center)
        val len = kotlin.math.sqrt(gx * gx + gy * gy).takeIf { it > 0 } ?: return LabelSpot(center, rightSide = true)
        val (ux, uy) = gx / len to gy / len            // along the line of play
        val (rx, ry) = uy to -ux                       // to its right
        val across = outline.map { p -> proj.toXY(p).let { (x, y) -> x * rx + y * ry } }
        val side = if (across.max() < 0) -1.0 else 1.0 // wholly left goes left; right or straddling goes right
        val (cx, cy) = proj.toXY(center)
        val edge = if (side > 0) across.max() else -across.min()
        val along = cx * ux + cy * uy
        val out = edge + gap
        return LabelSpot(proj.fromXY(ux * along + rx * out * side, uy * along + ry * out * side), rightSide = side > 0)
    }
}
