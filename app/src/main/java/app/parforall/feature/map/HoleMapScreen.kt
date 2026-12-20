package app.parforall.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.FeatureType
import app.parforall.data.location.Fix
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.MapLayer
import app.parforall.data.settings.UserSettings
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.Hazard
import app.parforall.domain.geo.HazardKind
import app.parforall.domain.geo.Hazards
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.Rangefinder
import app.parforall.feature.coursefix.PositionKind
import app.parforall.feature.coursefix.SetPositionDialog
import androidx.compose.material3.OutlinedButton
import app.parforall.feature.round.PlayRoundViewModel
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.components.KeepScreenOn
import app.parforall.ui.appViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoleMapScreen(roundId: Long, hole: Int, onBack: () -> Unit) {
    val vm = appViewModel("map-$roundId") { PlayRoundViewModel(roundId, it) }
    val geo by vm.geo.collectAsStateWithLifecycle()
    val details by vm.details.collectAsStateWithLifecycle()
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val yards = settings.units == DistanceUnit.YARDS
    KeepScreenOn(settings.keepScreenOn)
    val fixFlow: Flow<Fix?> = remember { if (container.location.hasPermission()) container.location.updates() else flowOf(null) }
    val fix by fixFlow.collectAsStateWithLifecycle(null)
    var target by remember { mutableStateOf<LatLng?>(null) }
    var pressed by remember { mutableStateOf<LatLng?>(null) }
    var layerMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val here = geo?.greenCenter(hole) ?: geo?.tee(hole)
    val layer = MapStyle.layerFor(settings.mapLayer, here)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hole $hole") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { layerMenu = true }) { Icon(Icons.Filled.Layers, "Map layer") }
                    DropdownMenu(expanded = layerMenu, onDismissRequest = { layerMenu = false }) {
                        MapLayer.entries.forEach { l ->
                            val available = l != MapLayer.SATELLITE || MapStyle.satelliteAvailable(here)
                            DropdownMenuItem(
                                text = { Text(MapStyle.label(l) + if (available) "" else " (US only)") },
                                leadingIcon = { RadioButton(selected = l == layer, onClick = null) },
                                enabled = available,
                                onClick = {
                                    layerMenu = false
                                    scope.launch { container.settings.setMapLayer(l) }
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val g = geo ?: return@Scaffold
        val me = fix?.position
        val green = g.greenCenter(hole)
        val tee = g.tee(hole)
        val from = me ?: tee
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                HoleMapView(
                    features = g.features,
                    tee = tee, green = green, me = me, target = target, layer = layer,
                    onTap = { target = it; pressed = null },
                    onLongPress = { pressed = it },
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    Modifier.align(Alignment.BottomStart).padding(4.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Text(MapStyle.attribution(layer), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
            Surface(tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    fun d(m: Double) = "${Rangefinder.toUnits(m, yards)} ${if (yards) "yds" else "m"}"
                    val fromLabel = if (me != null) "You" else "Tee"
                    when {
                        from == null -> Text("Tap the map to measure. Turn on GPS distances to measure from where you stand.")
                        target != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("$fromLabel → target: ${d(Geo.distance(from, target!!))}", style = MaterialTheme.typography.titleMedium)
                                if (green != null) Text("Target → green: ${d(Geo.distance(target!!, green))}", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = { target = null }) { Text("Clear") }
                        }
                        green != null -> Text("$fromLabel → green center: ${d(Geo.distance(from, green))}. Tap the map to measure a layup.",
                            style = MaterialTheme.typography.titleMedium)
                        else -> Text("Tap the map to measure.")
                    }
                    val courseId = details?.round?.courseId
                    val p = pressed
                    if (courseId != null && p != null) {
                        var asking by remember(p) { mutableStateOf<PositionKind?>(null) }
                        Text("Pressed point: ${if (from != null) d(Geo.distance(from, p)) + " from ${fromLabel.lowercase()}" else ""}",
                            style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { asking = PositionKind.GREEN }) { Text("Green center here") }
                            OutlinedButton(onClick = { asking = PositionKind.TEE }) { Text("Tee here") }
                            TextButton(onClick = { pressed = null }) { Text("Cancel") }
                        }
                        asking?.let { kind ->
                            SetPositionDialog(courseId, hole, kind, p, how = "The point you pressed on the map is used.") {
                                asking = null
                                pressed = null
                            }
                        }
                    } else if (courseId != null) {
                        Text("Long-press the map to place this hole's green center or tee.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (from != null) {
                        val hazards = Hazards.distances(from, green, g.featuresFor(hole).mapNotNull { f ->
                            when (f.type) {
                                FeatureType.BUNKER -> Hazard(HazardKind.BUNKER, f.points)
                                FeatureType.WATER, FeatureType.LATERAL_WATER -> Hazard(HazardKind.WATER, f.points)
                                else -> null
                            }
                        })
                        if (hazards.isNotEmpty()) {
                            Text("Hazards from ${fromLabel.lowercase()}", style = MaterialTheme.typography.titleSmall)
                            hazards.forEach { h ->
                                val name = if (h.hazard.kind == HazardKind.WATER) "Water" else "Bunker"
                                Text("$name: reach ${d(h.reach)} · carry ${d(h.carry)}")
                            }
                        }
                    }
                }
            }
        }
    }
}
