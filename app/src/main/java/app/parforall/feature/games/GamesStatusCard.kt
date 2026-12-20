package app.parforall.feature.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.parforall.data.db.RoundDetails

/** Live status of every game in the round (hole pages and the round summary). */
@Composable
fun GamesStatusCard(d: RoundDetails, modifier: Modifier = Modifier, detailed: Boolean = false) {
    val statuses = d.gameStatuses()
    if (statuses.isEmpty()) return
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Games", style = MaterialTheme.typography.titleMedium)
            statuses.forEach { s ->
                Text(s.title, style = MaterialTheme.typography.labelLarge)
                Text(s.headline, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                if (detailed || s.lines.size <= 3) s.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
