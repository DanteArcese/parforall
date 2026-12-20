package app.parforall.feature.shots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.ClubEntity
import app.parforall.data.db.ClubType
import app.parforall.data.db.Lie
import app.parforall.data.db.RoundDetails
import app.parforall.data.location.Fix
import app.parforall.domain.geo.LatLng
import app.parforall.domain.shots.ClubStats
import app.parforall.domain.shots.ShotDistances
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

val Lie.label: String get() = when (this) {
    Lie.TEE -> "Tee"
    Lie.FAIRWAY -> "Fairway"
    Lie.ROUGH -> "Rough"
    Lie.SAND -> "Sand"
    Lie.RECOVERY -> "Trouble"
    Lie.GREEN -> "Green"
}

/**
 * On the GPS card: the club that usually fits the distance to the green, the shots marked
 * on this hole with their lengths, and "Mark shot".
 */
@Composable
fun ShotSection(
    d: RoundDetails, hole: Int, fix: Fix?, greenCenter: LatLng?, greenMeters: Double?, yards: Boolean,
    trailing: @Composable () -> Unit = {},
) {
    val c = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val unit = if (yards) "yds" else "m"
    val distances by remember { c.shots.observeClubDistances() }.collectAsStateWithLifecycle(emptyList())
    val me = d.me ?: return
    val shots = me.shots.filter { it.holeNumber == hole }.sortedBy { it.sequence }
    var marking by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (greenMeters != null) {
            ClubStats.suggest(distances, greenMeters)?.let { club ->
                Text(
                    "Usually ${club.clubName} (avg ${ClubStats.rounded(club.average, yards)} $unit)",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (shots.isNotEmpty()) {
            val measured = ShotDistances.measure(shots.map { it.toMarked() }, greenCenter).associateBy { it.shot.id }
            shots.forEach { s ->
                val m = measured[s.id]
                Text(
                    "${s.sequence}. ${s.clubName.ifBlank { "Shot" }} · ${s.lie.label}" +
                        (m?.let { " · ${ClubStats.rounded(it.meters, yards)} $unit" + if (it.toGreen) " to green" else "" }).orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { marking = true }, enabled = fix != null) {
                Icon(Icons.Filled.AddLocation, null)
                Text("Mark shot")
            }
            if (shots.isNotEmpty()) {
                TextButton(onClick = { scope.launch { c.shots.delete(shots.last()) } }) { Text("Undo") }
            }
            trailing()
        }
    }

    if (marking && fix != null) {
        MarkShotDialog(
            shotsSoFar = shots.size,
            onDismiss = { marking = false },
            onSave = { club, lie ->
                marking = false
                scope.launch { c.shots.mark(me.player.id, hole, fix.position, club, lie) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkShotDialog(shotsSoFar: Int, onDismiss: () -> Unit, onSave: (ClubEntity?, Lie) -> Unit) {
    val c = LocalAppContainer.current
    var bag by remember { mutableStateOf<List<ClubEntity>>(emptyList()) }
    LaunchedEffect(Unit) { bag = c.shots.bag() }
    var club by remember { mutableStateOf<ClubEntity?>(null) }
    var lie by remember { mutableStateOf(ShotTracker.defaultLie(shotsSoFar, null)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shot ${shotsSoFar + 1} from here") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Club", style = MaterialTheme.typography.labelLarge)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    bag.forEach { b ->
                        FilterChip(
                            selected = club?.id == b.id,
                            onClick = {
                                club = b
                                if (b.type == ClubType.PUTTER || lie == Lie.GREEN) lie = ShotTracker.defaultLie(shotsSoFar, b)
                            },
                            label = { Text(b.name) },
                        )
                    }
                }
                Text("Lie", style = MaterialTheme.typography.labelLarge)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Lie.entries.forEach { l -> FilterChip(selected = lie == l, onClick = { lie = l }, label = { Text(l.label) }) }
                }
                Text(
                    "Mark each shot where you hit it from. Its length is measured to your next mark, or to the green center.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(club, lie) }, enabled = club != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
