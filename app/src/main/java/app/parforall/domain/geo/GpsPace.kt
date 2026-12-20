package app.parforall.domain.geo

/**
 * Chooses how often to ask for GPS fixes: often while you walk, rarely while you stand still
 * (waiting on a tee or green), to save battery. Feed it every fix; it returns a new interval
 * when the pace should change, else null.
 */
class GpsPace(
    val fastMillis: Long = 2_000,
    val slowMillis: Long = 10_000,
    /** How long without moving before slowing down. */
    val stillAfterMillis: Long = 45_000,
    /** Movement smaller than this (or than the fix's accuracy) is GPS noise, not walking. */
    val moveMeters: Double = 8.0,
) {
    var interval: Long = fastMillis
        private set
    private var anchor: LatLng? = null
    private var anchorTime = 0L

    fun onFix(position: LatLng, timeMillis: Long, accuracyMeters: Float? = null): Long? {
        val a = anchor
        val threshold = maxOf(moveMeters, accuracyMeters?.toDouble() ?: 0.0)
        if (a == null || Geo.distance(a, position) > threshold) {
            anchor = position
            anchorTime = timeMillis
            return switchTo(fastMillis)
        }
        return if (timeMillis - anchorTime >= stillAfterMillis) switchTo(slowMillis) else null
    }

    private fun switchTo(value: Long): Long? = if (value == interval) null else value.also { interval = it }
}
