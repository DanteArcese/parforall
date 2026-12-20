package app.parforall.feature.backup

import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundStatus
import app.parforall.domain.stats.RoundStats
import app.parforall.feature.round.holesLabel
import app.parforall.feature.round.results
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Rounds as CSV for spreadsheets: one row per player per finished round, totals first, then
 * strokes on holes 1–18 (empty where not played).
 */
object RoundsCsv {
    val HEADER = listOf(
        "date", "course", "holes", "tee", "player", "strokes", "to_par", "holes_played", "putts",
        "fairways_hit", "fairway_holes", "greens_hit", "green_holes", "penalties", "course_handicap",
    ) + (1..18).map { "h$it" }

    fun export(rounds: List<RoundDetails>, dateFormat: SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)): String =
        buildString {
            appendLine(HEADER.joinToString(","))
            rounds.filter { it.round.status == RoundStatus.FINISHED }.sortedBy { it.round.startedAt }.forEach { d ->
                d.sortedPlayers.forEach { p ->
                    val results = d.results(p)
                    val s = RoundStats.of(results)
                    val byHole = results.associateBy { it.number }
                    val row = listOf(
                        dateFormat.format(Date(d.round.startedAt)), d.round.courseName, d.holesLabel(), p.player.teeName,
                        p.player.playerName,
                        if (s.holesPlayed == 0) "" else "${s.strokes}", if (s.holesPlayed == 0) "" else "${s.toPar}",
                        "${s.holesPlayed}", s.putts?.toString().orEmpty(),
                        "${s.fairwaysHit}", "${s.fairwayHoles}", "${s.girs}", "${s.girHoles}", "${s.penalties}",
                        p.player.courseHandicap?.toString().orEmpty(),
                    ) + (1..18).map { n -> byHole[n]?.strokes?.toString().orEmpty() }
                    appendLine(row.joinToString(",") { escape(it) })
                }
            }
        }

    /** Quotes a field when it holds a comma, quote or line break; also defuses spreadsheet formulas. */
    fun escape(v: String): String {
        val safe = if (v.isNotEmpty() && v[0] in "=+-@" && v.toDoubleOrNull() == null) "'$v" else v
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
