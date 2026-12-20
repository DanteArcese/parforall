package app.parforall.feature.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundStatus
import app.parforall.domain.scoring.Scoring
import app.parforall.feature.round.holesLabel
import app.parforall.feature.round.myResults
import app.parforall.ui.LocalAppContainer
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(onOpen: (RoundDetails) -> Unit) {
    val repo = LocalAppContainer.current.rounds
    val rounds by remember { repo.observeAllDetails() }.collectAsStateWithLifecycle(emptyList())
    Column(Modifier.fillMaxSize()) {
        Text("History", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))
        if (rounds.isEmpty()) {
            Text("Rounds you play show up here.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        }
        LazyColumn {
            items(rounds, key = { it.round.id }) { d ->
                RoundListItem(d, Modifier.clickable { onOpen(d) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun RoundListItem(d: RoundDetails, modifier: Modifier = Modifier) {
    val results = d.myResults()
    val played = results.filter { it.played }
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(d.round.startedAt))
    ListItem(
        modifier = modifier,
        headlineContent = { Text(d.round.courseName) },
        supportingContent = {
            val status = if (d.round.status == RoundStatus.IN_PROGRESS) " · in progress" else ""
            Text("$date · ${d.holesLabel()}$status")
        },
        trailingContent = {
            if (played.isNotEmpty()) {
                Column {
                    Text("${Scoring.strokes(played)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(Scoring.formatToPar(Scoring.toPar(played)), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
    )
}
