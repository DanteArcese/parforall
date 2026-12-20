package app.parforall.domain.geo

object HoleAdvance {
    const val TEE_RADIUS_M = 35.0

    /**
     * Suggests moving on when the current hole has a score and the golfer is standing near the
     * next hole's tee. Returns the hole number to move to, or null.
     */
    fun suggest(
        position: LatLng,
        accuracyMeters: Float?,
        currentHole: Int,
        holeOrder: List<Int>,
        currentHoleScored: Boolean,
        tees: Map<Int, LatLng>,
    ): Int? {
        if (!currentHoleScored) return null
        if (accuracyMeters != null && accuracyMeters > 30f) return null
        val next = holeOrder.getOrNull(holeOrder.indexOf(currentHole) + 1) ?: return null
        val tee = tees[next] ?: return null
        return next.takeIf { Geo.distance(position, tee) <= TEE_RADIUS_M }
    }

    /** Signal quality for the accuracy indicator. */
    enum class Quality { GOOD, FAIR, POOR }

    fun quality(accuracyMeters: Float?): Quality = when {
        accuracyMeters == null -> Quality.FAIR
        accuracyMeters <= 10f -> Quality.GOOD
        accuracyMeters <= 25f -> Quality.FAIR
        else -> Quality.POOR
    }
}
