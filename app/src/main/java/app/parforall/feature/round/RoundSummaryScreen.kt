package app.parforall.feature.round

import app.parforall.feature.games.GamesStatusCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.RoundDetails
import app.parforall.domain.scoring.Scoring
import app.parforall.domain.stats.RoundStats
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.components.ScorecardGrid
import app.parforall.ui.components.ScorecardRow
import java.text.DateFormat
import java.util.Date

/** Slot for actions on the summary (edit, share, delete…), filled in by the nav host. */
typealias SummaryActions = @Composable (RoundDetails) -> Unit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoundSummaryScreen(
    roundId: Long,
    onBack: () -> Unit,
    actions: SummaryActions = {},
    onHoleClick: ((Int) -> Unit)? = null,
    extraContent: SummaryActions = {},
) {
    val repo = LocalAppContainer.current.rounds
    val details by remember(roundId) { repo.observeDetails(roundId) }.collectAsStateWithLifecycle(null)
    val d = details
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(d?.round?.courseName.orEmpty(), maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { if (d != null) actions(d) },
            )
        },
    ) { padding ->
        if (d == null) return@Scaffold
        val me = d.me ?: return@Scaffold
        val results = d.results(me)
        val stats = RoundStats.of(results)
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(d.round.startedAt)) +
                    " · ${d.holesLabel()}" + me.player.teeName.takeIf { it.isNotBlank() }?.let { " · $it tees" }.orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (stats.holesPlayed == 0) "–" else "${stats.strokes}", style = MaterialTheme.typography.displayMedium)
                if (stats.holesPlayed > 0) {
                    Text(Scoring.formatToPar(stats.toPar), style = MaterialTheme.typography.headlineMedium)
                }
                if (stats.holesPlayed in 1 until results.size) {
                    Text("thru ${stats.holesPlayed}", style = MaterialTheme.typography.titleMedium)
                }
            }
            Card {
                ScorecardGrid(
                    holes = d.round.holeNumbers,
                    pars = d.round.holeNumbers.associateWith { d.round.par(it) },
                    rows = d.sortedPlayers.map { d.scorecardRow(it) },
                    modifier = Modifier.padding(8.dp),
                    onHoleClick = onHoleClick,
                )
            }
            LeaderboardCard(d)
            GamesStatusCard(d, detailed = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Putts", stats.putts?.toString() ?: "–")
                StatTile("Fairways", if (stats.fairwayHoles == 0) "–" else "${stats.fairwaysHit}/${stats.fairwayHoles}")
                StatTile("Greens", if (stats.girHoles == 0) "–" else "${stats.girs}/${stats.girHoles}")
                StatTile("Penalties", "${stats.penalties}")
            }
            extraContent(d)
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier.width(100.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
