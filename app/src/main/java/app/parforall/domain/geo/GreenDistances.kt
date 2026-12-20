package app.parforall.domain.geo

/** Distances in meters from the golfer to the green. Front/back are null without an outline. */
data class GreenDistances(val front: Double?, val center: Double, val back: Double?)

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

    fun toUnits(meters: Double, yards: Boolean): Int =
        Math.round(if (yards) meters * Geo.YARDS_PER_METER else meters).toInt()
}
