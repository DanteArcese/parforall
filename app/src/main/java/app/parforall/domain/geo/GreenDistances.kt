package app.parforall.domain.geo

/** Distances in meters from the golfer to the green. Front/back are null without an outline. */
data class GreenDistances(val front: Double?, val center: Double, val back: Double?)

/** The front, center and back of the green on the ground, with their [distances]. */
data class GreenPoints(val front: LatLng?, val center: LatLng, val back: LatLng?, val distances: GreenDistances)

object Rangefinder {
    /**
     * Front and back are where the line from [player] through the green's [center] enters
     * and leaves the [outline]. Standing on the green, front is null.
     */
    fun green(player: LatLng, center: LatLng, outline: List<LatLng>?): GreenDistances {
        val c = Geo.distance(player, center)
        if (outline == null || outline.size < 3) return GreenDistances(null, c, null)
        val hits = Geo.rayCrossings(player, center, outline)
        if (hits.isEmpty()) return GreenDistances(null, c, null)
        val inside = Geo.contains(outline, player)
        val front = if (inside) null else hits.first()
        val back = hits.last().takeIf { it >= c } ?: c
        return GreenDistances(front, c, back)
    }

    /**
     * Where the front and back of the green are on the ground, along the line from [player]
     * through [center]: the points [green] measures to. Null where that distance is null.
     */
    fun greenPoints(player: LatLng, center: LatLng, outline: List<LatLng>?): GreenPoints {
        val d = green(player, center, outline)
        return GreenPoints(
            front = d.front?.let { Geo.interpolate(player, center, it) },
            center = center,
            back = d.back?.let { Geo.interpolate(player, center, it) },
            distances = d,
        )
    }

    /** Points to frame for a close-up of the green: its outline, or 25 m around the center. */
    fun greenArea(center: LatLng, outline: List<LatLng>?): List<LatLng> =
        outline?.takeIf { it.size >= 3 } ?: listOf(0.0, 90.0, 180.0, 270.0).map { Rings.destination(center, it, 25.0) }

    fun toUnits(meters: Double, yards: Boolean): Int =
        Math.round(if (yards) meters * Geo.YARDS_PER_METER else meters).toInt()
}
