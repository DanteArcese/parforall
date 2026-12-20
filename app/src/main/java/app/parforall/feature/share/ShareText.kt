package app.parforall.feature.share

import app.parforall.data.db.RoundDetails
import app.parforall.domain.scoring.Leaderboard
import app.parforall.domain.scoring.Scoring
import app.parforall.feature.games.gameStatuses
import app.parforall.feature.round.holeNumbers
import app.parforall.feature.round.holesLabel
import app.parforall.feature.round.leaderboardInputs
import app.parforall.feature.round.par
import app.parforall.feature.round.results
import java.text.DateFormat
import java.util.Date

/** A plain-text scorecard for sharing: course, date, totals, hole-by-hole scores and games. */
fun RoundDetails.shareText(dateFormat: DateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)): String = buildString {
    appendLine("${round.courseName} · ${dateFormat.format(Date(round.startedAt))} · ${holesLabel()}")
    val holes = round.holeNumbers
    appendLine("Par ${holes.sumOf { round.par(it) }}")
    val board = Leaderboard.rank(leaderboardInputs(), net = false).associateBy { it.key }
    sortedPlayers.forEach { p ->
        val e = board[p.player.id] ?: return@forEach
        appendLine()
        val name = p.player.playerName
        if (e.thru == 0) {
            appendLine("$name: no scores")
            return@forEach
        }
        val thru = if (e.thru < holes.size) " thru ${e.thru}" else ""
        val net = if (p.player.playingHandicap != null) " · net ${e.net} (${Scoring.formatToPar(e.netToPar)})" else ""
        appendLine("$name: ${e.gross} (${Scoring.formatToPar(e.grossToPar)})$thru$net")
        val r = results(p).associateBy { it.number }
        holes.chunked(9).forEach { nine ->
            appendLine(nine.joinToString("  ") { n -> "$n:${r[n]?.strokes ?: "-"}" })
        }
    }
    val games = gameStatuses()
    if (games.isNotEmpty()) {
        appendLine()
        games.forEach { appendLine("${it.title}: ${it.headline}") }
    }
    appendLine()
    append("Kept with Par For All")
}
