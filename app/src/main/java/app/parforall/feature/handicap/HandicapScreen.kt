package app.parforall.feature.handicap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.RoundDetails
import app.parforall.domain.course.parseDecimal
import app.parforall.domain.handicap.Differential
import app.parforall.domain.handicap.IndexPoint
import app.parforall.feature.games.myOwnBall
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

const val UNOFFICIAL_NOTE =
    "This is an unofficial estimate using World Handicap System rules. It is not an official " +
        "handicap index; only a golf association can issue one."

/** Plain text for an index: plus handicaps (below zero) are shown with a "+". */
fun formatIndex(index: Double?): String = when {
    index == null -> "–"
    index < 0 -> "+" + "%.1f".format(-index)
    else -> "%.1f".format(index)
}

/** Parses an index as typed: "12.4", "12,4" or "+1.5" (a plus handicap). Null if invalid or out of range. */
fun parseIndex(text: String): Double? {
    val t = text.trim()
    val v = if (t.startsWith("+")) parseDecimal(t.drop(1))?.let { -it } else parseDecimal(t)
    return v?.takeIf { it in -10.0..54.0 }
}

/** Home card: current index and its trend. */
@Composable
fun HandicapCard(onOpen: () -> Unit) {
    val tracker = LocalAppContainer.current.handicap
    val h by remember { tracker.observe() }.collectAsStateWithLifecycle(null)
    val my = h ?: return
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Handicap index", style = MaterialTheme.typography.labelLarge)
                Text(formatIndex(my.index), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(statusLine(my), style = MaterialTheme.typography.bodySmall)
            }
            if (my.result.history.size >= 2) {
                IndexChart(my.result.history.takeLast(20), Modifier.weight(1f).height(64.dp))
            }
        }
    }
}

private fun statusLine(my: MyHandicap): String {
    val n = my.result.all.size
    return when {
        my.manualIndex != null -> "Entered by you"
        my.result.index == null -> "${3 - n.coerceAtMost(2)} more ${if (3 - n == 1) "score" else "scores"} for an index"
        else -> "Unofficial · from $n ${if (n == 1) "score" else "scores"}"
    }
}

/** Line chart of the index over time (lower is better, so lower is drawn lower). */
@Composable
fun IndexChart(points: List<IndexPoint>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val desc = "Handicap index trend from ${formatIndex(points.firstOrNull()?.index)} to ${formatIndex(points.lastOrNull()?.index)}"
    Canvas(modifier.semantics { contentDescription = desc }) {
        if (points.size < 2) return@Canvas
        val min = points.minOf { it.index }
        val max = points.maxOf { it.index }
        val span = (max - min).takeIf { it > 0.01 } ?: 1.0
        val stepX = size.width / (points.size - 1)
        fun pos(i: Int) = Offset(i * stepX, (size.height * (1 - (points[i].index - min) / span)).toFloat())
        val path = Path().apply {
            moveTo(pos(0).x, pos(0).y)
            for (i in 1 until points.size) lineTo(pos(i).x, pos(i).y)
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
        drawCircle(color, 4.dp.toPx(), pos(points.size - 1))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandicapScreen(onBack: () -> Unit, onOpenRound: (Long) -> Unit) {
    val tracker = LocalAppContainer.current.handicap
    val h by remember { tracker.observe() }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Handicap") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        val my = h ?: return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(formatIndex(my.index), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                    Text(statusLine(my), style = MaterialTheme.typography.bodyMedium)
                    my.result.lowIndex?.let { Text("Low index (last 12 months): ${formatIndex(it)}") }
                    if (my.result.capped) Text("Your index rose quickly, so the soft or hard cap is limiting it.")
                    if (my.result.waitingNine != null) Text("A 9-hole score is waiting for a second nine to combine with.")
                    if (my.result.history.size >= 2) IndexChart(my.result.history, Modifier.fillMaxWidth().height(140.dp).padding(vertical = 8.dp))
                    Text(UNOFFICIAL_NOTE, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { editing = true }) {
                        Text(if (my.manualIndex == null) "Enter an index by hand" else "Change or clear the index you entered")
                    }
                    Text("Recent scores", style = MaterialTheme.typography.titleMedium)
                    if (my.result.all.isEmpty()) {
                        Text("Finish a round that counts for handicap, with a tee that has a rating and slope, to get a score here.")
                    } else {
                        Text("Scores marked ★ are the best ${my.result.used.size} of the last ${my.result.recent.size}; they make up your index.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            itemsIndexed(my.result.all) { i, diff ->
                DifferentialRow(diff, used = i in my.result.used, rounds = my.rounds, onOpenRound = onOpenRound)
            }
        }
        if (editing) {
            ManualIndexDialog(
                current = my.manualIndex,
                onDismiss = { editing = false },
                onSave = { v -> scope.launch { tracker.setManualIndex(v) }; editing = false },
            )
        }
    }
}

@Composable
private fun DifferentialRow(diff: Differential, used: Boolean, rounds: Map<Long, RoundDetails>, onOpenRound: (Long) -> Unit) {
    val names = diff.roundIds.mapNotNull { rounds[it]?.round?.courseName }.distinct().joinToString(" + ")
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(diff.dateMillis))
    ListItem(
        headlineContent = { Text(names.ifEmpty { "Round" }) },
        supportingContent = {
            Text("$date · adjusted score ${diff.adjustedGross}" + if (diff.nineHole) " · 9 holes" else "")
        },
        trailingContent = {
            Text((if (used) "★ " else "") + "%.1f".format(diff.value), style = MaterialTheme.typography.titleMedium)
        },
        modifier = Modifier.clickable { diff.roundIds.lastOrNull()?.let(onOpenRound) }
            .semantics { if (used) stateDescription = "Counts toward index" },
    )
}

@Composable
private fun ManualIndexDialog(current: Double?, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current?.let { formatIndex(it) }.orEmpty()) }
    val parsed = parseIndex(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your handicap index") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Use this if you already have an index. It replaces the calculated one until you clear it. Write a plus handicap as +1.5.")
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true, label = { Text("Index") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = text.isNotBlank() && (parsed == null || parsed !in -10.0..54.0),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(parsed) }, enabled = parsed != null && parsed in -10.0..54.0) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** On a round's summary: its score differential and whether it counts. */
@Composable
fun RoundHandicapPanel(d: RoundDetails) {
    val c = LocalAppContainer.current
    val h by remember { c.handicap.observe() }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val me = d.me ?: return
    val diff = h?.result?.all?.firstOrNull { d.round.id in it.roundIds }
    val ownBall = d.myOwnBall()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Counts for handicap", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = d.round.countsForHandicap && ownBall,
                    onCheckedChange = { v -> scope.launch { c.rounds.update(d.round.copy(countsForHandicap = v)) } },
                    enabled = ownBall,
                )
            }
            if (!ownBall) Text("Scramble rounds don't count: you didn't play your own ball on every hole.")
            me.player.courseHandicap?.let { Text("Course handicap ${it} · index ${formatIndex(me.player.handicapIndex)} at the start") }
            when {
                !d.round.countsForHandicap -> {}
                me.player.courseRating == null || me.player.slope == null ->
                    Text("No score differential: the tee has no course rating and slope.")
                diff != null -> Text(
                    "Score differential ${"%.1f".format(diff.value)} (adjusted score ${diff.adjustedGross})" +
                        if (diff.roundIds.size > 1) ", combined with another 9-hole round" else "",
                )
                h?.result?.waitingNine == d.round.id -> Text("Waiting for another 9-hole round to combine with.")
                h?.result?.skipped?.contains(d.round.id) == true ->
                    Text("Not enough holes played for a handicap score.")
            }
        }
    }
}
