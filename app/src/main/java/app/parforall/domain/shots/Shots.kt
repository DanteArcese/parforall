package app.parforall.domain.shots

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import kotlin.math.roundToInt

/** A marked shot: where it was hit from, with what. */
data class MarkedShot(
    val id: Long,
    val hole: Int,
    val sequence: Int,
    val position: LatLng,
    val clubId: Long?,
    val clubName: String,
    /** True for a putt (from the green, or with the putter). */
    val putt: Boolean = false,
    val penalty: Boolean = false,
    val roundKey: Long = 0,
)

/** A shot with its measured length, in meters. */
data class MeasuredShot(val shot: MarkedShot, val meters: Double, val toGreen: Boolean)

object ShotDistances {
    /**
     * Measures each shot of one hole: from where it was hit to where the next shot was hit.
     * The last full shot before the green (no next position) is measured to the green center,
     * when known. Putts and penalty shots are not measured.
     */
    fun measure(shots: List<MarkedShot>, greenCenter: LatLng?): List<MeasuredShot> {
        val ordered = shots.sortedBy { it.sequence }
        return ordered.mapIndexedNotNull { i, s ->
            if (s.putt || s.penalty) return@mapIndexedNotNull null
            val next = ordered.getOrNull(i + 1)
            when {
                next != null -> MeasuredShot(s, Geo.distance(s.position, next.position), toGreen = false)
                greenCenter != null -> MeasuredShot(s, Geo.distance(s.position, greenCenter), toGreen = true)
                else -> null
            }
        }
    }
}

data class ClubDistance(
    val clubId: Long?,
    val clubName: String,
    val shots: Int,
    val average: Double,
    /** Middle 50% of shots. */
    val low: Double,
    val high: Double,
    val longest: Double,
    /** Shots left out as mishits or GPS errors. */
    val outliers: Int,
)

object ClubStats {
    /** Shots shorter than this are ignored (chips, tap-ins, mis-taps). */
    const val MIN_METERS = 10.0

    /**
     * Per-club distances. With 4 or more shots, ones outside 1.5× the interquartile range
     * (a duffed shot, a lost GPS fix) are left out.
     */
    fun of(shots: List<MeasuredShot>): List<ClubDistance> =
        shots.filter { it.meters >= MIN_METERS && it.shot.clubName.isNotBlank() }
            .groupBy { it.shot.clubId to it.shot.clubName }
            .map { (key, list) -> distance(key.first, key.second, list.map { it.meters }) }
            .sortedByDescending { it.average }

    fun distance(clubId: Long?, name: String, raw: List<Double>): ClubDistance {
        val sorted = raw.sorted()
        val kept = if (sorted.size >= 4) {
            val q1 = quantile(sorted, 0.25)
            val q3 = quantile(sorted, 0.75)
            val iqr = q3 - q1
            sorted.filter { it >= q1 - 1.5 * iqr && it <= q3 + 1.5 * iqr }
        } else sorted
        return ClubDistance(
            clubId, name, shots = kept.size, average = kept.average(),
            low = quantile(kept, 0.25), high = quantile(kept, 0.75), longest = kept.last(),
            outliers = sorted.size - kept.size,
        )
    }

    /** Linear-interpolated quantile of a sorted list. */
    fun quantile(sorted: List<Double>, q: Double): Double {
        if (sorted.size == 1) return sorted[0]
        val pos = q * (sorted.size - 1)
        val lo = pos.toInt()
        val frac = pos - lo
        return if (lo + 1 < sorted.size) sorted[lo] + (sorted[lo + 1] - sorted[lo]) * frac else sorted[lo]
    }

    /**
     * The club that typically fits a shot of [meters]: the shortest club whose average
     * reaches it (within 3%), or the longest club if none does. Null without data.
     */
    fun suggest(clubs: List<ClubDistance>, meters: Double): ClubDistance? {
        if (clubs.isEmpty()) return null
        return clubs.filter { it.average >= meters * 0.97 }.minByOrNull { it.average } ?: clubs.maxBy { it.average }
    }

    fun rounded(meters: Double, yards: Boolean): Int = (if (yards) meters / 0.9144 else meters).roundToInt()
}
