package app.parforall.feature.map

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.data.location.Fix
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.DrawnStyle
import app.parforall.data.settings.MapLayer
import app.parforall.data.settings.UserSettings
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.Hazard
import app.parforall.domain.geo.HazardKind
import app.parforall.domain.geo.Hazards
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.Rangefinder
import app.parforall.domain.geo.RingMode
import app.parforall.domain.geo.Rings
import app.parforall.data.imagery.PhotoJob
import app.parforall.domain.imagery.ImagerySources
import app.parforall.domain.imagery.OfflinePhotos
import app.parforall.feature.coursefix.PositionKind
import app.parforall.feature.coursefix.SetPositionDialog
import androidx.compose.material3.OutlinedButton
import app.parforall.feature.round.PlayRoundViewModel
import app.parforall.feature.round.holeNumbers
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.components.KeepScreenOn
import app.parforall.ui.appViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import app.parforall.domain.playslike.PlaysLike
import app.parforall.feature.playslike.PlaysLikeText
import app.parforall.feature.playslike.rememberPlaysLike
import app.parforall.feature.shots.ClubSuggestion
import app.parforall.feature.shots.rememberClubReaches

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoleMapScreen(roundId: Long, startHole: Int, onBack: (hole: Int) -> Unit) {
    val vm = appViewModel("map-$roundId") { PlayRoundViewModel(roundId, it) }
    val geo by vm.geo.collectAsStateWithLifecycle()
    val details by vm.details.collectAsStateWithLifecycle()
    var hole by rememberSaveable { mutableIntStateOf(startHole) }
    val holes = details?.round?.holeNumbers ?: listOf(hole)
    val at = holes.indexOf(hole)
    BackHandler { onBack(hole) }
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val yards = settings.units == DistanceUnit.YARDS
    KeepScreenOn(settings.keepScreenOn)
    val fixFlow: Flow<Fix?> = remember { if (container.location.hasPermission()) container.location.updates() else flowOf(null) }
    val fix by fixFlow.collectAsStateWithLifecycle(null)
    var target by remember(hole) { mutableStateOf<LatLng?>(null) }
    var pressed by remember(hole) { mutableStateOf<LatLng?>(null) }
    val courseId = details?.round?.courseId
    var tracing by remember(hole) { mutableStateOf(false) }
    var traceKind by rememberSaveable { mutableStateOf(TraceKind.BUNKER) }
    var tracePoints by remember(hole) { mutableStateOf(emptyList<LatLng>()) }
    var selected by remember(hole) { mutableStateOf<CourseFeatureEntity?>(null) }
    var layerMenu by remember { mutableStateOf(false) }
    var greenView by rememberSaveable(hole) { mutableStateOf(false) }
    val clubs by remember { container.shots.observeClubDistances() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val here = geo?.greenCenter(hole) ?: geo?.tee(hole)
    val layer = MapStyle.layerFor(settings.mapLayer, here)
    val photoSource = ImagerySources.forLocation(here)
    val savedPhotos = rememberSavedPhotos(courseId)
    val playsLike = rememberPlaysLike(courseId, geo)
    val reaches = rememberClubReaches()
    val photoJob = container.photos.jobs.collectAsStateWithLifecycle().value[courseId]
    val photoTarget = courseId?.let { id ->
        geo?.let { g -> CoursePhotoTarget.of(id, here, g.features.flatMap { it.points } + g.holes.values.flatMap { listOfNotNull(it.tee, it.greenCenter) }) }
    }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val palette = MapStyle.palette(layer, MapStyle.drawnFor(settings.drawnStyle, dark, settings.highContrast))

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { hole = holes[at - 1] }, enabled = at > 0) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous hole")
                        }
                        val par = geo?.holes?.get(hole)?.par
                        Text(if (par != null) "Hole $hole · Par $par" else "Hole $hole")
                        IconButton(onClick = { hole = holes[at + 1] }, enabled = at in 0 until holes.lastIndex) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next hole")
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = { onBack(hole) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { layerMenu = true }) { Icon(Icons.Filled.Layers, "Map layer") }
                    DropdownMenu(expanded = layerMenu, onDismissRequest = { layerMenu = false }) {
                        MapLayer.entries.forEach { l ->
                            val available = l != MapLayer.SATELLITE || MapStyle.satelliteAvailable(here)
                            DropdownMenuItem(
                                text = { Text(MapStyle.label(l) + if (available) "" else " (not available here)") },
                                leadingIcon = { RadioButton(selected = l == layer, onClick = null) },
                                enabled = available,
                                onClick = {
                                    layerMenu = false
                                    scope.launch { container.settings.setMapLayer(l) }
                                },
                            )
                        }
                        val t = photoTarget
                        if (layer == MapLayer.SATELLITE && t != null && t.source.offline != OfflinePhotos.NONE) {
                            val job = photoJob
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when {
                                            job is PhotoJob.Running -> "Saving sharp photos… ${if (job.total == 0) 0 else job.done * 100 / job.total}%"
                                            job is PhotoJob.Failed -> "Saving photos failed. Try again"
                                            savedPhotos != null -> "Sharp photos saved on this phone"
                                            else -> "Save sharp photos for this course (${megabytes(t.estimateBytes)})"
                                        },
                                    )
                                },
                                enabled = job !is PhotoJob.Running && savedPhotos == null,
                                onClick = {
                                    layerMenu = false
                                    container.photos.start(t.courseId, t.source, t.area)
                                },
                            )
                        }
                        HorizontalDivider()
                        Text("Drawn map style", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                        DrawnStyle.entries.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(MapStyle.label(d)) },
                                leadingIcon = { RadioButton(selected = layer == MapLayer.COURSE && d == settings.drawnStyle, onClick = null) },
                                onClick = {
                                    layerMenu = false
                                    scope.launch { container.settings.setDrawnStyle(d) }
                                },
                            )
                        }
                        HorizontalDivider()
                        Text("Distance rings", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                        RingMode.entries.forEach { r ->
                            val available = r != RingMode.CLUBS || clubs.isNotEmpty()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when (r) {
                                            RingMode.OFF -> "Off"
                                            RingMode.DISTANCES -> "Every 50 ${if (yards) "yards" else "meters"}"
                                            RingMode.CLUBS -> if (available) "My clubs" else "My clubs (mark some shots first)"
                                        },
                                    )
                                },
                                leadingIcon = { RadioButton(selected = r == settings.ringMode, onClick = null) },
                                enabled = available,
                                onClick = {
                                    layerMenu = false
                                    scope.launch { container.settings.setRingMode(r) }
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
        fun n(m: Double) = Rangefinder.toUnits(m, yards).toString()
        val hazards = if (from == null) emptyList() else Hazards.distances(from, green, g.featuresFor(hole).mapNotNull { f ->
            when (f.type) {
                FeatureType.BUNKER -> Hazard(HazardKind.BUNKER, f.points)
                FeatureType.WATER, FeatureType.LATERAL_WATER -> Hazard(HazardKind.WATER, f.points)
                else -> null
            }
        })
        val distanceLabels = buildList {
            val t = target
            if (from != null && t != null) {
                val d = Geo.distance(from, t)
                val plays = PlaysLikeText.short(playsLike?.distance(from, t), yards)
                add(MapLabel(Geo.interpolate(from, t, d / 2), listOfNotNull(n(d), plays), MapLabel.Kind.DISTANCE, anchorX = -0.3f))
            }
            if (t != null && green != null) {
                val d = Geo.distance(t, green)
                add(MapLabel(Geo.interpolate(t, green, d / 2), listOf(n(d)), MapLabel.Kind.GREEN_DISTANCE, anchorX = -0.3f))
            }
        }
        val labels = distanceLabels + hazards.mapNotNull { h ->
            Hazards.labelSpot(from!!, green, h.hazard.outline)?.let { spot ->
                MapLabel(spot.at, listOf("carry ${n(h.carry)}", "reach ${n(h.reach)}"), MapLabel.Kind.HAZARD, anchorX = if (spot.rightSide) 0f else 1f)
            }
        }
        val outline = g.greenOutline(hole)
        val greenPoints = if (from != null && green != null) Rangefinder.greenPoints(from, green, outline) else null
        val closeUp = greenView && green != null
        val greenLabels = if (closeUp && greenPoints != null) buildList {
            val gd = greenPoints.distances
            greenPoints.front?.let { add(MapLabel(it, listOf("Front ${n(gd.front!!)}"), MapLabel.Kind.GREEN_DISTANCE, anchorX = -0.25f)) }
            add(MapLabel(greenPoints.center, listOf("Center ${n(gd.center)}"), MapLabel.Kind.GREEN_DISTANCE, anchorX = -0.25f))
            greenPoints.back?.let { add(MapLabel(it, listOf("Back ${n(gd.back!!)}"), MapLabel.Kind.GREEN_DISTANCE, anchorX = -0.25f)) }
        } else emptyList()
        val rings = if (closeUp) emptyList() else if (from != null && green != null) {
            val toGreen = Geo.distance(from, green)
            val round = { Rings.roundDistances(toGreen, yards) }
            when (settings.ringMode) {
                RingMode.OFF -> emptyList()
                RingMode.DISTANCES -> Rings.rings(from, green, round())
                RingMode.CLUBS -> Rings.rings(from, green, Rings.clubDistances(clubs, toGreen, yards).ifEmpty { round() })
            }
        } else emptyList()
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) { // a turned map must not draw under the panel
                key(hole) { HoleMapView( // a fresh map per hole, framed on that hole
                    features = g.features,
                    tee = tee, green = green, me = me, target = target, layer = layer, palette = palette,
                    onTap = { at ->
                        if (tracing) tracePoints = tracePoints + at
                        else { target = at; pressed = null; selected = Tracing.tracedAt(g.features, hole, at) }
                    },
                    onLongPress = if (tracing) null else ({ pressed = it }),
                    modifier = Modifier.fillMaxSize(),
                    rings = rings,
                    labels = if (closeUp) distanceLabels + greenLabels else labels,
                    onTargetMoved = { target = it },
                    focus = if (closeUp) Rangefinder.greenArea(green!!, outline) else null,
                    greenMarks = listOfNotNull(greenPoints?.front, greenPoints?.back),
                    holePath = g.featuresFor(hole).filter { it.type == FeatureType.HOLE_PATH }.flatMap { it.points },
                    trace = if (tracing) tracePoints else emptyList(),
                    satellite = photoSource,
                    savedPhotos = savedPhotos?.file,
                ) }
                if (courseId != null && !tracing) {
                    FilledTonalButton(
                        onClick = { tracing = true; target = null; pressed = null; selected = null },
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    ) { Text("Trace") }
                }
                if (green != null) {
                    FilledTonalButton(
                        onClick = { greenView = !greenView },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) { Text(if (closeUp) "Whole hole" else "Green") }
                }
                Surface(
                    Modifier.align(Alignment.BottomStart).padding(4.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = MaterialTheme.shapes.extraSmall,
                ) {
                    Text(MapStyle.attribution(layer, ImagerySources.byId(savedPhotos?.sourceId) ?: photoSource, saved = savedPhotos != null), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
            Surface(tonalElevation = 3.dp) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (tracing && courseId != null) {
                        TracePanel(
                            kind = traceKind,
                            points = tracePoints.size,
                            onKind = { traceKind = it },
                            onUndo = { tracePoints = tracePoints.dropLast(1) },
                            onFinish = {
                                val shape = tracePoints
                                scope.launch { container.courses.addTracedFeature(courseId, hole, traceKind.type, shape) }
                                tracePoints = emptyList()
                                tracing = false
                            },
                            onCancel = { tracePoints = emptyList(); tracing = false },
                        )
                        return@Column
                    }
                    selected?.let { f ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("You traced this ${TraceKind.labelFor(f.type).lowercase()}.", Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch { container.courses.deleteTracedFeature(f) }
                                selected = null
                            }) { Text("Delete shape") }
                        }
                    }
                    fun d(m: Double) = "${Rangefinder.toUnits(m, yards)} ${if (yards) "yds" else "m"}"
                    fun plays(a: LatLng, b: LatLng) = PlaysLikeText.short(playsLike?.distance(a, b), yards)?.let { " · $it" }.orEmpty()
                    val fromLabel = if (me != null) "You" else "Tee"
                    when {
                        from == null -> Text("Tap the map to measure. Turn on GPS distances to measure from where you stand.")
                        target != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("$fromLabel → target: ${d(Geo.distance(from, target!!))}${plays(from, target!!)}", style = MaterialTheme.typography.titleMedium)
                                if (green != null) Text("Target → green: ${d(Geo.distance(target!!, green))}${plays(target!!, green)}", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = { target = null }) { Text("Clear") }
                        }
                        green != null -> Text("$fromLabel → green center: ${d(Geo.distance(from, green))}${plays(from, green)}. Tap the map to place a target; long-press the target to drag it.",
                            style = MaterialTheme.typography.titleMedium)
                        else -> Text("Tap the map to measure.")
                    }
                    greenPoints?.distances?.takeIf { it.front != null || it.back != null }?.let { gd ->
                        Text(
                            listOfNotNull(gd.front?.let { "front ${d(it)}" }, "center ${d(gd.center)}", gd.back?.let { "back ${d(it)}" })
                                .joinToString(" · ", prefix = "Green: "),
                        )
                    }
                    val aim = from?.let { a -> (target ?: green)?.let { b -> a to b } }
                    val plan = aim?.let { (a, b) -> playsLike?.distance(a, b) }
                    if (plan != null && PlaysLike.differs(plan)) {
                        Text("Plays like: ${PlaysLikeText.breakdown(plan, yards)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (aim != null) ClubSuggestion(reaches, plan?.total ?: Geo.distance(aim.first, aim.second), yards)
                    playsLike?.weather?.let { Text(PlaysLikeText.weather(it, yards), style = MaterialTheme.typography.bodySmall) }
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
