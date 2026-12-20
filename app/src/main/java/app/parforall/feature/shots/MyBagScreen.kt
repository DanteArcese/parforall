package app.parforall.feature.shots

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.ClubEntity
import app.parforall.data.db.ClubType
import app.parforall.data.settings.DistanceUnit
import app.parforall.domain.shots.ClubDistance
import app.parforall.domain.shots.ClubStats
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.components.SectionHeader
import kotlinx.coroutines.launch

val ClubType.label: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyBagScreen(onBack: () -> Unit) {
    val c = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { c.clubs.seedDefaultsIfEmpty() }
    val clubs by remember { c.clubs.observeClubs() }.collectAsStateWithLifecycle(emptyList())
    val distances by remember { c.shots.observeClubDistances() }.collectAsStateWithLifecycle(emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(null)
    val yards = settings?.units != DistanceUnit.METERS
    var editing by remember { mutableStateOf<ClubEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Bag") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = ClubEntity(name = "", type = ClubType.IRON, sortOrder = clubs.size) }) {
                Icon(Icons.Filled.Add, "Add club")
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item { SectionHeader("Club distances", Modifier.padding(horizontal = 16.dp)) }
            if (distances.isEmpty()) {
                item {
                    Text(
                        "Mark your shots during a round (on the GPS card) to learn how far you hit each club.",
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            } else {
                item { DistanceHeader(if (yards) "yds" else "m") }
                items(distances, key = { "d-${it.clubId}-${it.clubName}" }) { DistanceRow(it, yards) }
                item {
                    Text(
                        "Typical is the middle half of your shots. Shots under 10 m and obvious mishits are left out.",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { SectionHeader("Clubs", Modifier.padding(horizontal = 16.dp)) }
            itemsIndexed(clubs, key = { _, it -> it.id }) { i, club ->
                ListItem(
                    headlineContent = { Text(club.name) },
                    supportingContent = { Text(club.type.label) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { scope.launch { c.clubs.reorder(clubs.move(i, i - 1)) } }, enabled = i > 0) {
                                Icon(Icons.Filled.KeyboardArrowUp, "Move ${club.name} up")
                            }
                            IconButton(onClick = { scope.launch { c.clubs.reorder(clubs.move(i, i + 1)) } }, enabled = i < clubs.lastIndex) {
                                Icon(Icons.Filled.KeyboardArrowDown, "Move ${club.name} down")
                            }
                        }
                    },
                    modifier = Modifier.clickable { editing = club },
                )
            }
        }
    }

    editing?.let { club ->
        ClubDialog(
            club = club,
            onDismiss = { editing = null },
            onSave = { scope.launch { c.clubs.save(it) }; editing = null },
            onDelete = if (club.id != 0L) ({ scope.launch { c.clubs.delete(club) }; editing = null }) else null,
        )
    }
}

fun <T> List<T>.move(from: Int, to: Int): List<T> {
    if (to !in indices || from !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

@Composable
private fun DistanceHeader(unit: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        listOf("Club" to 2f, "Avg" to 1f, "Typical" to 1.6f, "Max" to 1f, "Shots" to 1f).forEach { (t, w) ->
            Text(
                if (t == "Avg") "Avg ($unit)" else t, Modifier.weight(w),
                style = MaterialTheme.typography.labelMedium, textAlign = if (t == "Club") TextAlign.Start else TextAlign.End,
            )
        }
    }
    HorizontalDivider()
}

@Composable
private fun DistanceRow(d: ClubDistance, yards: Boolean) {
    fun r(m: Double) = ClubStats.rounded(m, yards).toString()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(d.clubName, Modifier.weight(2f), fontWeight = FontWeight.Medium)
        Text(r(d.average), Modifier.weight(1f), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
        Text("${r(d.low)}–${r(d.high)}", Modifier.weight(1.6f), textAlign = TextAlign.End)
        Text(r(d.longest), Modifier.weight(1f), textAlign = TextAlign.End)
        Text("${d.shots}", Modifier.weight(1f), textAlign = TextAlign.End)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClubDialog(club: ClubEntity, onDismiss: () -> Unit, onSave: (ClubEntity) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(club.name) }
    var type by remember { mutableStateOf(club.type) }
    var open by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (club.id == 0L) "Add club" else "Edit club") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                    OutlinedTextField(
                        type.label, {}, readOnly = true, label = { Text("Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).width(220.dp),
                    )
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        ClubType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.label) }, onClick = { type = t; open = false }) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(club.copy(name = name.trim(), type = type)) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Delete club") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
