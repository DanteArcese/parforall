package app.parforall.feature.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.parforall.domain.practice.Drill

/** What one counted set came to. */
data class CountedSet(val distanceMeters: Double?, val clubName: String, val attempts: Int, val successes: Int)

/**
 * Counts one set of [drill]: pick a distance and club if the drill has them, then tap the
 * big buttons ball by ball. [clubs] are the bag's club names.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrillCounter(drill: Drill, clubs: List<String>, yards: Boolean, onSave: (CountedSet) -> Unit, onCancel: () -> Unit) {
    var distanceIndex by rememberSaveable(drill.id, drill.name) { mutableIntStateOf(if (drill.distances.isEmpty()) -1 else 0) }
    var club by rememberSaveable(drill.id, drill.name) { mutableStateOf("") }
    var made by rememberSaveable(drill.id, drill.name) { mutableIntStateOf(0) }
    var missed by rememberSaveable(drill.id, drill.name) { mutableIntStateOf(0) }
    var history by rememberSaveable(drill.id, drill.name) { mutableStateOf("") } // "1" made, "0" missed, for undo
    val total = made + missed

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(drill.name, style = MaterialTheme.typography.titleLarge)
            if (drill.how.isNotBlank()) Text(drill.how, style = MaterialTheme.typography.bodyMedium)
            if (drill.distances.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    drill.distances.forEachIndexed { i, m ->
                        FilterChip(
                            selected = i == distanceIndex,
                            onClick = { distanceIndex = if (distanceIndex == i) -1 else i },
                            label = { Text(PracticeText.distance(m, drill.area, yards)) },
                        )
                    }
                }
            }
            if (drill.club && clubs.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    clubs.forEach { name ->
                        FilterChip(selected = club == name, onClick = { club = if (club == name) "" else name }, label = { Text(name) })
                    }
                }
            }
            Text(
                "${drill.success}: $made of $total" + if (total < drill.attempts) " · ${drill.attempts - total} to go" else "",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { made++; history += "1" },
                    modifier = Modifier.weight(1f).height(72.dp),
                ) { Text("✓ ${drill.success}", style = MaterialTheme.typography.titleMedium) }
                Button(
                    onClick = { missed++; history += "0" },
                    modifier = Modifier.weight(1f).height(72.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                ) { Text("✗ Missed", style = MaterialTheme.typography.titleMedium) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        if (history.last() == '1') made-- else missed--
                        history = history.dropLast(1)
                    },
                    enabled = history.isNotEmpty(),
                ) { Text("Undo") }
                TextButton(onClick = onCancel) { Text("Cancel") }
                Spacer(Modifier.weight(1f))
                if (total >= drill.attempts) {
                    Button(onClick = { onSave(CountedSet(drill.distances.getOrNull(distanceIndex), club, total, made)) }, enabled = total > 0) { Text("Save set") }
                } else {
                    OutlinedButton(onClick = { onSave(CountedSet(drill.distances.getOrNull(distanceIndex), club, total, made)) }, enabled = total > 0) { Text("Save set") }
                }
            }
        }
    }
}
