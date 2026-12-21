package app.parforall.domain.practice

import kotlin.math.roundToInt

/** One set as the stats see it. */
data class PracticeResult(
    val sessionStartedAt: Long,
    val drillId: String,
    val name: String,
    val area: PracticeArea,
    val distanceMeters: Double?,
    val clubName: String,
    val attempts: Int,
    val successes: Int,
)

/**
 * How a drill (at one distance, with one club) has gone: overall, and the last
 * [PracticeStats.RECENT] sessions against the ones before.
 */
data class DrillProgress(
    val name: String,
    val area: PracticeArea,
    val distanceMeters: Double?,
    val clubName: String,
    val attempts: Int,
    val successes: Int,
    val sessions: Int,
    val recentRate: Double?,
    val earlierRate: Double?,
    val lastPlayed: Long,
) {
    val rate: Double get() = if (attempts == 0) 0.0 else successes.toDouble() / attempts

    /** Change in percentage points from earlier to recent sessions; null until both exist. */
    val change: Int? get() = if (recentRate != null && earlierRate != null) ((recentRate - earlierRate) * 100).roundToInt() else null
}

object PracticeStats {
    /** Sessions counted as "recent". */
    const val RECENT = 3

    fun percent(rate: Double): Int = (rate * 100).roundToInt()

    /** Progress per drill, distance and club; most recently practised first. */
    fun progress(results: List<PracticeResult>): List<DrillProgress> =
        results.filter { it.attempts > 0 }
            .groupBy { Key(if (it.drillId == Drills.CUSTOM) "custom:${it.name.lowercase()}" else it.drillId, it.distanceMeters?.let { d -> Math.round(d * 10) }, it.clubName.lowercase()) }
            .map { (_, sets) ->
                val bySession = sets.groupBy { it.sessionStartedAt }.toSortedMap(compareByDescending { it })
                val recent = bySession.values.take(RECENT).flatten()
                val earlier = bySession.values.drop(RECENT).flatten()
                val last = sets.maxBy { it.sessionStartedAt }
                DrillProgress(
                    name = last.name, area = last.area, distanceMeters = last.distanceMeters, clubName = last.clubName,
                    attempts = sets.sumOf { it.attempts }, successes = sets.sumOf { it.successes },
                    sessions = bySession.size,
                    recentRate = rate(recent), earlierRate = rate(earlier),
                    lastPlayed = last.sessionStartedAt,
                )
            }
            .sortedByDescending { it.lastPlayed }

    private fun rate(sets: List<PracticeResult>): Double? {
        val a = sets.sumOf { it.attempts }
        return if (a == 0) null else sets.sumOf { it.successes }.toDouble() / a
    }

    private data class Key(val drill: String, val decimeters: Long?, val club: String)
}
