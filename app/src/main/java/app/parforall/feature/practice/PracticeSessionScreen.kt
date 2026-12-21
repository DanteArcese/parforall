package app.parforall.feature.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.ClubType
import app.parforall.data.db.PracticeSetEntity
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.UserSettings
import app.parforall.domain.practice.Drill
import app.parforall.domain.practice.Drills
import app.parforall.domain.practice.PracticeArea
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** One practice session: the drills done so far, adding one, finishing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeSessionScreen(sessionId: Long, onBack: () -> Unit) {
    val c = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val details by remember(sessionId) { c.practice.observeSession(sessionId) }.collectAsStateWithLifecycle(null)
    val settings by c.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val yards = settings.units == DistanceUnit.YARDS
    val bag by remember { c.clubs.observeClubs() }.collectAsStateWithLifecycle(emptyList())
    LaunchedEffect(Unit) { c.shots.bag() } // the default bag, on first use
    var drillId by rememberSaveable { mutableStateOf<String?>(null) }
    var customName by rememberSaveable { mutableStateOf("") }
    var customArea by rememberSaveable { mutableStateOf(PracticeArea.RANGE) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(drillId) { list.scrollToItem(0) } // the counter, or the sets just saved, are at the top
    val d = details
    val going = d?.session?.finishedAt == null
    val drill: Drill? = drillId?.let { if (it == Drills.CUSTOM) Drills.custom(customName, customArea) else Drills.byId(it) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(d?.let { "Practice · " + PracticeText.date(it.session.startedAt) } ?: "Practice") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (d != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete session") }
                },
            )
        },
        bottomBar = {
            if (d != null && going && drill == null) {
                Button(
                    onClick = { scope.launch { c.practice.finish(sessionId); onBack() } },
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(56.dp),
                ) { Text(if (d.sets.isEmpty()) "Leave without saving" else "Finish practice") }
            }
        },
    ) { padding ->
        if (d == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = list,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (going && drill != null) {
                item {
                    DrillCounter(
                        drill = drill,
                        clubs = bag.filter { it.active && it.type != ClubType.PUTTER }.map { it.name },
                        yards = yards,
                        onSave = { set ->
                            scope.launch {
                                c.practice.addSet(
                                    PracticeSetEntity(
                                        sessionId = sessionId, drillId = drill.id, name = drill.name, area = drill.area,
                                        distanceMeters = set.distanceMeters, clubName = set.clubName, attempts = set.attempts, successes = set.successes,
                                    ),
                                )
                            }
                            drillId = null
                        },
                        onCancel = { drillId = null },
                    )
                }
            }
            if (d.sets.isNotEmpty()) {
                item { Text("Done so far · ${PracticeText.score(d.successes, d.attempts)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
                items(d.sortedSets, key = { it.id }) { s ->
                    ListItem(
                        headlineContent = { Text(PracticeText.label(s, yards)) },
                        supportingContent = { Text("${PracticeText.successWord(s.drillId)}: ${PracticeText.score(s.successes, s.attempts)}") },
                        trailingContent = if (going) ({
                            IconButton(onClick = { scope.launch { c.practice.deleteSet(s.id) } }) { Icon(Icons.Filled.Delete, "Remove ${s.name}") }
                        }) else null,
                    )
                }
            }
            if (going && drill == null) {
                PracticeArea.entries.forEach { area ->
                    item { Text(area.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
                    items(Drills.all.filter { it.area == area }, key = { it.id }) { dr ->
                        ListItem(
                            headlineContent = { Text(dr.name) },
                            supportingContent = { Text(dr.how) },
                            modifier = Modifier.clickable { drillId = dr.id },
                        )
                    }
                }
                item {
                    OutlinedButton(onClick = { naming = true }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Your own drill") }
                }
            }
            if (!going) {
                item {
                    Column(Modifier.padding(top = 12.dp)) {
                        Text("Finished.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (naming) {
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Your own drill") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(customName, { customName = it }, label = { Text("Name") }, singleLine = true)
                    PracticeArea.entries.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().selectable(selected = customArea == a, role = Role.RadioButton) { customArea = a },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = customArea == a, onClick = null)
                            Text(a.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { naming = false; drillId = Drills.CUSTOM }, enabled = customName.isNotBlank()) { Text("Start") } },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this practice session?") },
            text = { Text("Its drills are removed from your progress too.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch { c.practice.delete(sessionId); onBack() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
