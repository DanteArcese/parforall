package app.parforall.feature.coursefix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.parforall.domain.geo.LatLng
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

enum class PositionKind { GREEN, TEE }

/** Asks before saving a green/tee position and saves it to the course. */
@Composable
fun SetPositionDialog(
    courseId: Long,
    hole: Int,
    kind: PositionKind,
    at: LatLng,
    how: String,
    onDone: () -> Unit,
) {
    val courses = LocalAppContainer.current.courses
    val scope = rememberCoroutineScope()
    val what = if (kind == PositionKind.GREEN) "green center" else "tee"
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Set the $what for hole $hole?") },
        text = { Text("$how It's saved to this course as your own position, and updates from OpenStreetMap keep it.") },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    if (kind == PositionKind.GREEN) courses.setHolePosition(courseId, hole, green = at)
                    else courses.setHolePosition(courseId, hole, tee = at)
                    onDone()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

/** "Set green here" / "Set tee here" buttons that use the current GPS fix. */
@Composable
fun SetHereButtons(courseId: Long, hole: Int, me: LatLng?, accuracyText: String?) {
    var asking by remember { mutableStateOf<PositionKind?>(null) }
    if (me == null) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { asking = PositionKind.GREEN }) { Text("Set green here") }
        OutlinedButton(onClick = { asking = PositionKind.TEE }) { Text("Set tee here") }
    }
    asking?.let { kind ->
        val stand = if (kind == PositionKind.GREEN) "Stand in the middle of the green." else "Stand on the tee."
        SetPositionDialog(
            courseId, hole, kind, me,
            how = "$stand Your current GPS position${accuracyText?.let { " ($it)" }.orEmpty()} is used.",
        ) { asking = null }
    }
}
