package app.parforall.feature.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.parforall.domain.games.Game
import app.parforall.domain.games.Scoring
import app.parforall.domain.games.ScrambleFormat

/** Kinds of game offered when adding one. */
enum class GameKind(val label: String, val minPlayers: Int) {
    STABLEFORD("Stableford", 1),
    SKINS("Skins", 2),
    MATCH("Match (1 v 1 or best ball 2 v 2)", 2),
    NASSAU("Nassau", 2),
    SCRAMBLE("Scramble", 2),
}

/** Players for a game picker: position → name. */
typealias Roster = List<String>

/** Builds the game from the picker's choices, or null if they don't make a valid game yet. */
fun buildGame(
    kind: GameKind, net: Boolean, scoring: Scoring, format: ScrambleFormat, sideB: Set<Int>, players: Int,
): Game? {
    val all = (0 until players).toList()
    val a = all.filter { it !in sideB }
    val b = all.filter { it in sideB }
    return when (kind) {
        GameKind.STABLEFORD -> Game.Stableford(net)
        GameKind.SKINS -> if (players >= 2) Game.Skins(net) else null
        GameKind.MATCH, GameKind.NASSAU -> {
            if (a.isEmpty() || b.isEmpty() || a.size != b.size || a.size > 2) return null
            if (kind == GameKind.MATCH) Game.BestBall(a, b, net, scoring) else Game.Nassau(a, b, net, scoring)
        }
        GameKind.SCRAMBLE -> when (format) {
            ScrambleFormat.FOUR_PERSON -> if (players >= 2) Game.Scramble(format, all, emptyList(), net, Scoring.STROKE) else null
            ScrambleFormat.TWO_V_TWO -> if (players == 4 && a.size == 2 && b.size == 2) Game.Scramble(format, a, b, net, scoring) else null
            ScrambleFormat.THREE_V_ONE -> if (players == 4 && b.size == 1) Game.Scramble(format, a, b, net, scoring) else null
        }
    }
}

/** The "Games" part of round setup. */
@Composable
fun GamesSection(roster: Roster, games: List<Game>, onAdd: (Game) -> Unit, onRemove: (Int) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    Text("Games", style = MaterialTheme.typography.titleMedium)
    if (games.isEmpty()) Text("Optional: Stableford, skins, match play, Nassau or a scramble.", style = MaterialTheme.typography.bodySmall)
    games.forEachIndexed { i, g ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.label, style = MaterialTheme.typography.bodyLarge)
                sidesText(g, roster)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            IconButton(onClick = { onRemove(i) }) { Icon(Icons.Filled.Close, "Remove ${g.label}") }
        }
    }
    OutlinedButton(onClick = { adding = true }) {
        Icon(Icons.Filled.Add, null)
        Text("Add a game", Modifier.padding(start = 8.dp))
    }
    if (adding) AddGameDialog(roster, onDismiss = { adding = false }, onAdd = { onAdd(it); adding = false })
}

fun sidesText(g: Game, roster: Roster): String? {
    fun names(ps: List<Int>) = ps.mapNotNull { roster.getOrNull(it) }.joinToString(" & ")
    return when (g) {
        is Game.BestBall -> "${names(g.sideA)} v ${names(g.sideB)}"
        is Game.Nassau -> "${names(g.sideA)} v ${names(g.sideB)}"
        is Game.Scramble -> if (g.sideB.isEmpty()) names(g.sideA) else "${names(g.sideA)} v ${names(g.sideB)}"
        else -> null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddGameDialog(roster: Roster, onDismiss: () -> Unit, onAdd: (Game) -> Unit) {
    val n = roster.size
    var kind by remember { mutableStateOf(GameKind.STABLEFORD) }
    var net by remember { mutableStateOf(true) }
    var scoring by remember { mutableStateOf(Scoring.MATCH) }
    var format by remember { mutableStateOf(if (n == 4) ScrambleFormat.TWO_V_TWO else ScrambleFormat.FOUR_PERSON) }
    // Players on side B; by default the second half of the group.
    val sideB = remember { mutableStateListOf<Int>().apply { addAll((n / 2 until n).toList()) } }
    val game = buildGame(kind, net, scoring, format, sideB.toSet(), n)
    val needsSides = kind == GameKind.MATCH || kind == GameKind.NASSAU ||
        (kind == GameKind.SCRAMBLE && format != ScrambleFormat.FOUR_PERSON)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a game") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameKind.entries.filter { n >= it.minPlayers }.forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k; if (k == GameKind.SCRAMBLE) net = false }, label = { Text(k.label) })
                    }
                }
                if (kind == GameKind.SCRAMBLE) {
                    Text("Format", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScrambleFormat.entries.filter { it == ScrambleFormat.FOUR_PERSON || n == 4 }.forEach { f ->
                            FilterChip(selected = format == f, onClick = {
                                format = f
                                if (f == ScrambleFormat.THREE_V_ONE) { sideB.clear(); sideB.add(n - 1) }
                                if (f == ScrambleFormat.TWO_V_TWO) { sideB.clear(); sideB.addAll(listOf(2, 3)) }
                            }, label = { Text(f.label) })
                        }
                    }
                    Text(
                        "Scramble rounds don't count for handicap, except for the single player in 3 v 1, who plays their own ball.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (needsSides) {
                    Text(
                        if (kind == GameKind.SCRAMBLE && format == ScrambleFormat.THREE_V_ONE) "Who plays alone?" else "Sides",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    roster.forEachIndexed { i, name ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name, Modifier.weight(1f))
                            if (kind == GameKind.SCRAMBLE && format == ScrambleFormat.THREE_V_ONE) {
                                FilterChip(selected = i in sideB, onClick = { sideB.clear(); sideB.add(i) }, label = { Text("Alone") })
                            } else {
                                FilterChip(selected = i !in sideB, onClick = { sideB.remove(i) }, label = { Text("Side A") })
                                FilterChip(selected = i in sideB, onClick = { if (i !in sideB) sideB.add(i) }, label = { Text("Side B") })
                            }
                        }
                    }
                    Text("How it's decided", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = scoring == Scoring.MATCH, onClick = { scoring = Scoring.MATCH }, label = { Text("Match play") })
                        FilterChip(selected = scoring == Scoring.STROKE, onClick = { scoring = Scoring.STROKE }, label = { Text("Stroke play") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use handicaps (net)")
                        Text("Strokes by stroke index; players without a handicap get none", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = net, onCheckedChange = { net = it })
                }
                if (game == null) {
                    Text(
                        when {
                            kind == GameKind.SCRAMBLE && format != ScrambleFormat.FOUR_PERSON -> "This format needs 4 players: pick the sides."
                            else -> "Pick sides of 1 or 2 players each, the same size."
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { game?.let(onAdd) }, enabled = game != null) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
