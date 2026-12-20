package app.parforall.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.RoundDetails
import app.parforall.domain.scoring.Scoring
import app.parforall.domain.stats.CareerStats
import app.parforall.domain.stats.Ratio
import app.parforall.domain.stats.StatsFilter
import app.parforall.domain.stats.StatsRound
import app.parforall.feature.round.StatTile
import app.parforall.feature.games.myOwnBall
import app.parforall.feature.round.myResults
import app.parforall.feature.sg.SgCard
import app.parforall.feature.sg.sgByRound
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.components.LineChart
import app.parforall.ui.components.SectionHeader
import app.parforall.ui.theme.ScoreColors
import kotlin.math.roundToInt

fun RoundDetails.toStatsRound(): StatsRound = StatsRound(round.id, round.startedAt, myResults())

private fun Double?.one(): String = this?.let { "%.1f".format(it) } ?: "–"
private fun Ratio.text(): String = percent?.let { "${it.roundToInt()}%" } ?: "–"
private fun signed(v: Double?): String = when {
    v == null -> "–"
    v > 0.05 -> "+%.1f".format(v)
    v < -0.05 -> "−%.1f".format(-v)
    else -> "E"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(onOpenBag: () -> Unit = {}) {
    val c = LocalAppContainer.current
    val details by remember { c.rounds.observeFinished() }.collectAsStateWithLifecycle(null)
    val holes by remember { c.courses.observeAllHoles() }.collectAsStateWithLifecycle(emptyList())
    var last by rememberSaveable { mutableStateOf<Int?>(10) }
    var eighteenOnly by rememberSaveable { mutableStateOf(false) }
    // Your stats only use rounds where you played your own ball.
    val rawList = details?.filter { it.myOwnBall() } ?: return
    val list = remember(rawList) { rawList.map { it.toStatsRound() } }
    val chosen = remember(list, last, eighteenOnly) { StatsFilter(last, eighteenOnly).apply(list) }
    val stats = remember(chosen) { CareerStats.of(chosen) }
    val sg = remember(chosen, rawList, holes) {
        val ids = chosen.map { it.id }.toSet()
        sgByRound(rawList.filter { it.round.id in ids }, holes)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Stats", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = onOpenBag, modifier = Modifier.fillMaxWidth()) { Text("Club distances (My Bag)") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 20, null).forEach { n ->
                FilterChip(selected = last == n, onClick = { last = n }, label = { Text(n?.let { "Last $it" } ?: "All") })
            }
            FilterChip(selected = eighteenOnly, onClick = { eighteenOnly = !eighteenOnly }, label = { Text("18 holes only") })
        }
        if (stats.rounds == 0) {
            Text("Finish a round to see your stats here.")
            return@Column
        }
        Text("${stats.rounds} ${if (stats.rounds == 1) "round" else "rounds"}", style = MaterialTheme.typography.bodyMedium)

        SectionHeader("Scoring")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Avg 18 holes", stats.scoringAverage.one())
            if (stats.nineHoleAverage != null) StatTile("Avg 9 holes", stats.nineHoleAverage.one())
            StatTile("To par / 18", signed(stats.toParPer18))
            listOf(3, 4, 5).forEach { p -> StatTile("Par $p avg", stats.parAverages[p].one()) }
        }
        if (stats.trend.size >= 2) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Score to par, oldest to newest", style = MaterialTheme.typography.labelLarge)
                    val values = stats.trend.map { it.toPar * 18.0 / it.holes }
                    LineChart(
                        values,
                        description = "Score trend: " + stats.trend.joinToString { Scoring.formatToPar(it.toPar) },
                        modifier = Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp),
                    )
                    Text("9-hole rounds are doubled to compare with 18.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        DistributionCard(stats)

        if (sg.isNotEmpty()) {
            SectionHeader("Strokes gained")
            SgCard(
                sg.map { it.second }.reduce { a, b -> a + b },
                title = "Average per round (${sg.size} ${if (sg.size == 1) "round" else "rounds"})",
                rounds = sg.size,
            )
        }

        SectionHeader("Long game")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Fairways", stats.fairways.text())
            StatTile("Greens (GIR)", stats.greens.text())
            StatTile("Penalties / 18", stats.penaltiesPer18.one())
        }
        SectionHeader("Short game")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile("Putts / 18", stats.puttsPer18.one())
            StatTile("Putts / GIR", stats.puttsPerGir?.let { "%.2f".format(it) } ?: "–")
            StatTile("Scrambling", stats.scrambling.text())
            StatTile("Sand saves", stats.sandSaves.text())
        }
        Text(
            "Greens, putts and scrambling need putts entered; fairways need the fairway result; sand saves need sand shots.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DistributionCard(stats: CareerStats) {
    val d = stats.distribution
    if (d.total == 0) return
    val parColor = MaterialTheme.colorScheme.outline
    val parts = listOf(
        Triple("Eagle+", d.eaglesOrBetter, ScoreColors.Eagle),
        Triple("Birdie", d.birdies, ScoreColors.Birdie),
        Triple("Par", d.pars, parColor),
        Triple("Bogey", d.bogeys, ScoreColors.Bogey),
        Triple("Double+", d.doublesOrWorse, ScoreColors.Double),
    )
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Scores on ${d.total} holes", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().height(16.dp).clip(MaterialTheme.shapes.small)) {
                parts.filter { it.second > 0 }.forEach { (_, n, color) ->
                    Box(Modifier.weight(n.toFloat()).fillMaxSize().background(color))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                parts.forEach { (label, n, color) -> Legend(label, n, d.total, color) }
            }
        }
    }
}

@Composable
private fun Legend(label: String, n: Int, total: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text("$label $n (${(n * 100.0 / total).roundToInt()}%)", style = MaterialTheme.typography.bodySmall)
    }
}
