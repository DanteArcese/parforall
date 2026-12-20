package app.parforall.domain.geo

enum class HazardKind { BUNKER, WATER }

data class Hazard(val kind: HazardKind, val outline: List<LatLng>)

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
}
