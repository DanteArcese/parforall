package app.parforall.feature.players

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.PlayerEntity
import app.parforall.feature.handicap.formatIndex
import app.parforall.feature.handicap.parseIndex
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** Friends you play with, each with an optional handicap index. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayersScreen(onBack: () -> Unit) {
    val c = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val players by remember { c.players.observePlayers() }.collectAsStateWithLifecycle(emptyList())
    val friends = players.filter { !it.isMe }
    var editing by remember { mutableStateOf<PlayerEntity?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Players") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = PlayerEntity(name = "") }) { Icon(Icons.Filled.PersonAdd, "Add player") }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (friends.isEmpty()) {
                item {
                    Text(
                        "Add the people you play with. You can then add up to three of them to a round and keep everyone's score.",
                        Modifier.padding(16.dp),
                    )
                }
            }
            items(friends, key = { it.id }) { p ->
                ListItem(
                    headlineContent = { Text(p.name) },
                    supportingContent = { Text(p.handicapIndex?.let { "Index ${formatIndex(it)}" } ?: "No handicap") },
                    modifier = Modifier.clickable { editing = p },
                )
            }
        }
    }
    editing?.let { p ->
        PlayerDialog(
            initial = p,
            onDismiss = { editing = null },
            onSave = { name, index -> scope.launch { c.players.save(p.copy(name = name, handicapIndex = index)) }; editing = null },
            onDelete = if (p.id != 0L) ({ scope.launch { c.players.delete(p) }; editing = null }) else null,
        )
    }
}

/** Name and optional handicap index for a playing partner. */
@Composable
fun PlayerDialog(
    initial: PlayerEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, index: Double?) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var index by rememberSaveable { mutableStateOf(initial?.handicapIndex?.let { formatIndex(it) }.orEmpty()) }
    val parsed = parseIndex(index)
    val indexOk = index.isBlank() || parsed != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null || initial.id == 0L) "New player" else "Edit player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(
                    index, { index = it }, label = { Text("Handicap index (optional)") }, singleLine = true,
                    isError = !indexOk, supportingText = { Text("Write a plus handicap as +1.5") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), parsed) }, enabled = name.isNotBlank() && indexOk) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
