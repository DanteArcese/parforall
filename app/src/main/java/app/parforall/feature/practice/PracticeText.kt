package app.parforall.feature.practice

import app.parforall.data.db.PracticeSetEntity
import app.parforall.domain.practice.DrillDistance
import app.parforall.domain.practice.DrillProgress
import app.parforall.domain.practice.Drills
import app.parforall.domain.practice.PracticeArea
import app.parforall.domain.practice.PracticeStats
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

object PracticeText {
    /** Feet on the green; yards (or meters) elsewhere. */
    fun distance(meters: Double, area: PracticeArea, yards: Boolean): String = when {
        kind(area) == DrillDistance.FEET -> "${(meters / 0.3048).roundToInt()} ft"
        yards -> "${(meters / 0.9144).roundToInt()} yds"
        else -> "${meters.roundToInt()} m"
    }

    private fun kind(area: PracticeArea) = if (area == PracticeArea.PUTTING) DrillDistance.FEET else DrillDistance.YARDS

    /** "Short putts · 3 ft · 7 Iron". */
    fun label(name: String, area: PracticeArea, distanceMeters: Double?, club: String, yards: Boolean): String =
        listOfNotNull(name, distanceMeters?.let { distance(it, area, yards) }, club.ifBlank { null }).joinToString(" · ")

    fun label(s: PracticeSetEntity, yards: Boolean) = label(s.name, s.area, s.distanceMeters, s.clubName, yards)
    fun label(p: DrillProgress, yards: Boolean) = label(p.name, p.area, p.distanceMeters, p.clubName, yards)

    /** "8/10 (80%)". */
    fun score(successes: Int, attempts: Int): String =
        if (attempts == 0) "0/0" else "$successes/$attempts (${PracticeStats.percent(successes.toDouble() / attempts)}%)"

    /** "78% of 58 · up 12 points lately" and the like. */
    fun progress(p: DrillProgress): String {
        val base = "${PracticeStats.percent(p.rate)}% of ${p.attempts} · ${p.sessions} ${if (p.sessions == 1) "session" else "sessions"}"
        val change = p.change ?: return base
        return base + when {
            change > 0 -> " · up $change points lately"
            change < 0 -> " · down ${-change} points lately"
            else -> " · steady lately"
        }
    }

    fun date(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

    /** What a success is called for a set's drill. */
    fun successWord(drillId: String): String = Drills.byId(drillId)?.success ?: "Success"
}
