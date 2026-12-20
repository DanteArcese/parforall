package app.parforall.feature.history

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.platform.LocalContext
import app.parforall.feature.share.RoundSharer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundStatus
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** Edit and delete buttons for a round summary's top bar. */
@Composable
fun RoundActions(d: RoundDetails, onEdit: () -> Unit, onDeleted: () -> Unit) {
    val rounds = LocalAppContainer.current.rounds
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    IconButton(onClick = { sharing = true }) { Icon(Icons.Filled.Share, "Share round") }
    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Edit scores") }
    if (sharing) {
        AlertDialog(
            onDismissRequest = { sharing = false },
            title = { Text("Share round") },
            text = { Text("Send your scorecard with any app you choose. Par For All doesn't upload it anywhere.") },
            confirmButton = {
                TextButton(onClick = { sharing = false; context.startActivity(RoundSharer.imageIntent(context, d)) }) { Text("As picture") }
            },
            dismissButton = {
                TextButton(onClick = { sharing = false; context.startActivity(RoundSharer.textIntent(d)) }) { Text("As text") }
            },
        )
    }
    IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, "Delete round") }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this round?") },
            text = { Text("The round at ${d.round.courseName} and all its scores are deleted. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    scope.launch { rounds.delete(d.round.id); onDeleted() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

/** Home card with the most recent finished round. */
@Composable
fun LastRoundCard(onOpen: (Long) -> Unit) {
    val rounds = LocalAppContainer.current.rounds
    val all by remember { rounds.observeAllDetails() }.collectAsStateWithLifecycle(emptyList())
    val last = all.firstOrNull { it.round.status == RoundStatus.FINISHED } ?: return
    Text("Last round", style = MaterialTheme.typography.titleMedium)
    Card(onClick = { onOpen(last.round.id) }, modifier = Modifier.fillMaxWidth()) {
        RoundListItem(last)
    }
}
