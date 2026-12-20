package app.parforall.feature.map

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng

/** The kinds of shape you can trace, in menu order. */
enum class TraceKind(val type: FeatureType, val label: String) {
    GREEN(FeatureType.GREEN, "Green"),
    TEE(FeatureType.TEE, "Tee"),
    FAIRWAY(FeatureType.FAIRWAY, "Fairway"),
    BUNKER(FeatureType.BUNKER, "Bunker"),
    WATER(FeatureType.WATER, "Water"),
    PENALTY(FeatureType.LATERAL_WATER, "Penalty area"),
    ;

    companion object {
        fun labelFor(type: FeatureType): String = entries.firstOrNull { it.type == type }?.label ?: "Shape"
    }
}

object Tracing {
    const val MIN_POINTS = 3

    /** The shape you traced on [hole] that contains [at], smallest first if they overlap. */
    fun tracedAt(features: List<CourseFeatureEntity>, hole: Int, at: LatLng): CourseFeatureEntity? =
        features.filter { it.edited && it.holeNumber == hole && it.closed && it.points.size >= MIN_POINTS && Geo.contains(it.points, at) }
            .minByOrNull { Geo.area(it.points) }
}

/** Controls under the map while tracing: what to trace, undo, finish and cancel. */
@Composable
fun TracePanel(
    kind: TraceKind,
    points: Int,
    onKind: (TraceKind) -> Unit,
    onUndo: () -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Trace a shape", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TraceKind.entries.forEach { k ->
                FilterChip(selected = k == kind, onClick = { onKind(k) }, label = { Text(k.label) })
            }
        }
        Text(
            if (points == 0) "Tap the map at points around the edge of the ${kind.label.lowercase()}. Satellite works best."
            else "$points point${if (points == 1) "" else "s"}. Keep tapping around the edge, then Finish.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onFinish, enabled = points >= Tracing.MIN_POINTS) { Text("Finish") }
            OutlinedButton(onClick = onUndo, enabled = points > 0) { Text("Undo point") }
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}
