package app.parforall.feature.round

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.parforall.data.db.RoundDetails
import app.parforall.domain.scoring.Leaderboard
import app.parforall.domain.scoring.LeaderboardInput
import app.parforall.domain.scoring.Scoring

fun RoundDetails.leaderboardInputs(): List<LeaderboardInput> =
    sortedPlayers.map { LeaderboardInput(it.player.id, it.player.playerName, results(it), strokesReceived(it)) }

/** Gross and net standings for a round with more than one player. */
@Composable
fun LeaderboardCard(d: RoundDetails, modifier: Modifier = Modifier) {
    if (d.players.size < 2) return
    val anyHandicap = d.players.any { it.player.playingHandicap != null }
    var net by rememberSaveable { mutableStateOf(anyHandicap) }
    val rows = Leaderboard.rank(d.leaderboardInputs(), net)
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Leaderboard", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                FilterChip(selected = !net, onClick = { net = false }, label = { Text("Gross") })
                FilterChip(selected = net, onClick = { net = true }, label = { Text("Net") })
            }
            rows.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (e.position == 0) "–" else (if (e.tied) "T" else "") + e.position,
                        Modifier.width(36.dp), style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(e.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (e.thru == 0) "" else "thru ${e.thru}", Modifier.width(64.dp),
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End,
                    )
                    Text(
                        if (e.thru == 0) "–" else "${if (net) e.net else e.gross}", Modifier.width(40.dp),
                        textAlign = TextAlign.End,
                    )
                    Text(
                        if (e.thru == 0) "" else Scoring.formatToPar(if (net) e.netToPar else e.grossToPar),
                        Modifier.width(48.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (net && !anyHandicap) Text("No one has a handicap, so net equals gross.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
