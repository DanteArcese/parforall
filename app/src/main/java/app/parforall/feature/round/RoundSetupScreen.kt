package app.parforall.feature.round

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.parforall.data.db.CourseDetails
import app.parforall.feature.players.PlayerDialog
import app.parforall.feature.games.GamesSection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.HolesPlayed
import app.parforall.feature.handicap.formatIndex
import app.parforall.feature.courses.ColorDot
import app.parforall.ui.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoundSetupScreen(
    courseId: Long,
    onStarted: (Long) -> Unit,
    onBack: () -> Unit,
    onAddCourse: () -> Unit,
) {
    val vm = appViewModel("setup-$courseId") { RoundSetupViewModel(courseId, it) }
    val setup by vm.setup.collectAsStateWithLifecycle()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val course by vm.course.collectAsStateWithLifecycle()
    LaunchedEffect(setup.startedRoundId) { setup.startedRoundId?.let(onStarted) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New round") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val d = course
            if (d == null) {
                Text("Choose a course", style = MaterialTheme.typography.titleMedium)
                if (courses.isEmpty()) {
                    Text("You haven't added any courses yet.")
                }
                courses.forEach { c ->
                    ListItem(
                        modifier = Modifier.clickable { vm.selectCourse(c.id) },
                        headlineContent = { Text(c.name) },
                        supportingContent = { Text(listOf(c.location, "${c.holeCount} holes").filter { it.isNotBlank() }.joinToString(" · ")) },
                    )
                    HorizontalDivider()
                }
                OutlinedButton(onClick = onAddCourse) { Text("Add a course") }
                return@Column
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(d.course.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (courseId == 0L) OutlinedButton(onClick = { vm.selectCourse(0) }) { Text("Change") }
            }

            if (d.sortedTees.isNotEmpty()) {
                Text("Tees", style = MaterialTheme.typography.titleMedium)
                val selectedTee = setup.teeId ?: d.sortedTees.first().id
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    d.sortedTees.forEach { t ->
                        FilterChip(
                            selected = t.id == selectedTee,
                            onClick = { vm.selectTee(t.id) },
                            leadingIcon = { ColorDot(t.color, selected = false, size = 16) },
                            label = { Text(t.name) },
                        )
                    }
                }
            }

            if (d.course.holeCount == 18) {
                Text("Holes", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(HolesPlayed.ALL to "18 holes", HolesPlayed.FRONT_NINE to "Front 9", HolesPlayed.BACK_NINE to "Back 9")
                        .forEach { (h, label) ->
                            FilterChip(selected = setup.holes == h, onClick = { vm.selectHoles(h) }, label = { Text(label) })
                        }
                }
            }

            PlayersSection(vm, d, setup)
            val friendsById by vm.friends.collectAsStateWithLifecycle()
            val roster = listOf("You") + setup.guests.map { g -> friendsById.firstOrNull { it.id == g.playerId }?.name ?: "Player" }
            GamesSection(roster, setup.games, onAdd = vm::addGame, onRemove = vm::removeGame)

            val index by vm.index.collectAsStateWithLifecycle()
            index?.let { hi ->
                val p = RoundSetupViewModel.playerFor(d, setup, hi)
                Text(
                    "Course handicap ${p.courseHandicap} · index ${formatIndex(hi)}" +
                        if (p.slope == null) " (tee has no rating, using par)" else "",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Counts for handicap", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (setup.ownBall) "Turn off for practice or casual rounds"
                        else "Off: you're in a scramble, so you don't play your own ball on every hole",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = setup.counts, onCheckedChange = vm::setCounts, enabled = setup.ownBall)
            }

            Button(onClick = vm::start, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Start round", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayersSection(vm: RoundSetupViewModel, d: CourseDetails, setup: RoundSetup) {
    val friends by vm.friends.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val byId = friends.associateBy { it.id }
    Text("Players", style = MaterialTheme.typography.titleMedium)
    Text("You", style = MaterialTheme.typography.bodyLarge)
    setup.guests.forEach { g ->
        val f = byId[g.playerId] ?: return@forEach
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    f.name + (f.handicapIndex?.let { " · ${formatIndex(it)}" } ?: ""),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                )
                IconButton(onClick = { vm.removeGuest(g.playerId) }) { Icon(Icons.Filled.Close, "Remove ${f.name}") }
            }
            if (d.sortedTees.size > 1) {
                val selected = g.teeId ?: setup.teeId ?: d.sortedTees.first().id
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.sortedTees.forEach { t ->
                        FilterChip(
                            selected = t.id == selected, onClick = { vm.setGuestTee(g.playerId, t.id) },
                            leadingIcon = { ColorDot(t.color, selected = false, size = 12) },
                            label = { Text(t.name) },
                        )
                    }
                }
            }
        }
    }
    if (setup.guests.size < RoundSetupViewModel.MAX_GUESTS) {
        OutlinedButton(onClick = { if (friends.any { f -> setup.guests.none { it.playerId == f.id } }) adding = true else creating = true }) {
            Icon(Icons.Filled.PersonAdd, null)
            Text("Add a player", Modifier.padding(start = 8.dp))
        }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Add a player") },
            text = {
                Column {
                    friends.filter { f -> setup.guests.none { it.playerId == f.id } }.forEach { f ->
                        ListItem(
                            headlineContent = { Text(f.name) },
                            supportingContent = { Text(f.handicapIndex?.let { "Index ${formatIndex(it)}" } ?: "No handicap") },
                            modifier = Modifier.clickable { vm.addGuest(f.id); adding = false },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { adding = false; creating = true }) { Text("New player") } },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
    }
    if (creating) {
        PlayerDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { name, index -> vm.createGuest(name, index); creating = false },
        )
    }
}
