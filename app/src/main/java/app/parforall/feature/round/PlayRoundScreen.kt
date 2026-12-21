package app.parforall.feature.round

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.FairwayResult
import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundPlayerDetails
import app.parforall.data.db.RoundStatus
import app.parforall.domain.scoring.Scoring
import app.parforall.data.location.Fix
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.UserSettings
import app.parforall.domain.geo.HoleAdvance
import app.parforall.domain.geo.Rangefinder
import app.parforall.feature.coursefix.SetHereButtons
import app.parforall.feature.gps.GpsStatus
import app.parforall.feature.gps.RangefinderCard
import app.parforall.feature.playslike.rememberPlaysLike
import app.parforall.feature.lockscreen.LockScreenDistances
import app.parforall.feature.shots.ShotSection
import app.parforall.feature.games.GamesStatusCard
import app.parforall.feature.games.scrambleTeams
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.components.KeepScreenOn
import app.parforall.ui.appViewModel
import app.parforall.ui.components.rememberLocationRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import app.parforall.ui.components.ScorecardGrid
import app.parforall.ui.components.ScorecardRow
import app.parforall.ui.components.Stepper
import kotlinx.coroutines.launch

/** Extra content shown on each hole page above the score (GPS distances etc.). */
typealias HoleExtras = @Composable (details: RoundDetails, hole: Int) -> Unit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayRoundScreen(
    roundId: Long,
    onFinished: (Long) -> Unit,
    onExit: () -> Unit,
    holeExtras: HoleExtras = { _, _ -> },
    editing: Boolean = false,
    startHole: Int? = null,
    onOpenMap: ((Int) -> Unit)? = null,
    returnHole: Int? = null,
    onReturnHoleShown: () -> Unit = {},
) {
    val vm = appViewModel("play-$roundId") { PlayRoundViewModel(roundId, it) }
    val details by vm.details.collectAsStateWithLifecycle()
    val d = details ?: return
    val holes = d.round.holeNumbers
    val pager = rememberPagerState(initialPage = holes.indexOf(startHole ?: d.round.currentHole).coerceAtLeast(0)) { holes.size }
    val scope = rememberCoroutineScope()
    var showCard by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(returnHole) {
        val page = returnHole?.let { holes.indexOf(it) } ?: -1
        if (page >= 0) pager.scrollToPage(page)
        if (returnHole != null) onReturnHoleShown()
    }

    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { if (!editing) vm.setCurrentHole(holes[it]) }
    }

    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val geo by vm.geo.collectAsStateWithLifecycle()
    var gpsAllowed by remember { mutableStateOf(container.location.hasPermission()) }
    val requestGps = rememberLocationRequest(onGranted = { gpsAllowed = true })
    val fixFlow: Flow<Fix?> = remember(gpsAllowed, editing) {
        if (gpsAllowed && !editing) container.location.updates() else flowOf(null)
    }
    val fix by fixFlow.collectAsStateWithLifecycle(null)
    val yards = settings.units == DistanceUnit.YARDS
    // Only while GPS distances are shown: plays-like needs the golfer's live position.
    val playsLike = rememberPlaysLike(d.round.courseId.takeIf { gpsAllowed && !editing }, geo)
    LockScreenDistances(roundId, on = gpsAllowed && !editing && settings.lockScreenDistances && d.round.status == RoundStatus.IN_PROGRESS)
    KeepScreenOn(settings.keepScreenOn && !editing)

    val me = d.me
    val myResults = me?.let { d.results(it) }.orEmpty()
    val played = myResults.filter { it.played }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(d.round.courseName, maxLines = 1)
                        val status = when {
                            editing -> "Editing scores"
                            played.isEmpty() -> "Not started"
                            else -> "Thru ${played.size} · ${Scoring.formatToPar(Scoring.toPar(played))}"
                        }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                    }
                },
                navigationIcon = { IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, if (editing) "Done" else "Leave round") } },
                actions = {
                    IconButton(onClick = { showCard = true }) { Icon(Icons.Filled.GridOn, "Scorecard") }
                    if (!editing) IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Finish round") }, onClick = { menu = false; confirmFinish = true })
                        DropdownMenuItem(text = { Text("Discard round") }, onClick = { menu = false; confirmDiscard = true })
                    }
                },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val page = pager.currentPage
                OutlinedButton(
                    onClick = { scope.launch { pager.animateScrollToPage(page - 1) } },
                    enabled = page > 0,
                    modifier = Modifier.height(56.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    if (page > 0) Text(" Hole ${holes[page - 1]}")
                }
                if (page < holes.lastIndex) {
                    Button(onClick = { scope.launch { pager.animateScrollToPage(page + 1) } }, modifier = Modifier.height(56.dp)) {
                        Text("Hole ${holes[page + 1]} ")
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                    }
                } else if (editing) {
                    Button(onClick = onExit, modifier = Modifier.height(56.dp)) { Text("Done") }
                } else {
                    Button(onClick = { confirmFinish = true }, modifier = Modifier.height(56.dp)) { Text("Finish round") }
                }
            }
        },
    ) { padding ->
        HorizontalPager(pager, Modifier.fillMaxSize().padding(padding)) { page ->
            val hole = holes[page]
            HolePage(d, hole, vm) {
                if (!editing && geo != null) {
                    val g = geo!!
                    val status = when {
                        !gpsAllowed -> GpsStatus.NoPermission
                        g.greenCenter(hole) == null -> GpsStatus.NoGreen
                        fix == null -> if (container.location.isEnabled()) GpsStatus.Waiting else GpsStatus.LocationOff
                        else -> GpsStatus.Live(fix!!, Rangefinder.green(fix!!.position, g.greenCenter(hole)!!, g.greenOutline(hole)))
                    }
                    val suggestion = fix?.takeIf { settings.autoAdvanceHoles && holes.getOrNull(pager.currentPage) == hole }?.let { f ->
                        HoleAdvance.suggest(f.position, f.accuracyMeters, hole, holes, me?.score(hole)?.strokes != null, g.tees)
                    }
                    RangefinderCard(
                        status = status, yards = yards, hole = hole, suggestion = suggestion,
                        playsLike = if (status is GpsStatus.Live) playsLike?.distance(status.fix.position, g.greenCenter(hole)!!) else null,
                        weather = playsLike?.weather,
                        onEnableGps = requestGps,
                        onGoToHole = { n -> scope.launch { pager.animateScrollToPage(holes.indexOf(n)) } },
                        extra = {
                            val courseId = d.round.courseId
                            if (courseId != null && fix != null) {
                                var fixing by remember { mutableStateOf(false) }
                                if (status is GpsStatus.NoGreen || fixing) {
                                    SetHereButtons(courseId, hole, fix?.position,
                                        fix?.accuracyMeters?.let { "±${Rangefinder.toUnits(it.toDouble(), yards)} ${if (yards) "yds" else "m"}" })
                                } else {
                                    TextButton(onClick = { fixing = true }) { Text("Green or tee in the wrong place?") }
                                }
                            }
                            val mapButton: @Composable () -> Unit = {
                                if (onOpenMap != null) {
                                    OutlinedButton(onClick = { onOpenMap(hole) }) {
                                        Icon(Icons.Filled.Map, null)
                                        Text("Hole map", Modifier.padding(start = 8.dp))
                                    }
                                }
                            }
                            if (gpsAllowed) {
                                ShotSection(
                                    d, hole, fix, g.greenCenter(hole),
                                    (status as? GpsStatus.Live)?.distances?.center, yards,
                                    playsMeters = (status as? GpsStatus.Live)?.let { playsLike?.distance(it.fix.position, g.greenCenter(hole)!!)?.total },
                                    trailing = mapButton,
                                )
                            } else {
                                mapButton()
                            }
                        },
                    )
                }
                holeExtras(d, hole)
            }
        }
    }

    if (showCard) {
        ModalBottomSheet(onDismissRequest = { showCard = false }) {
            Column(Modifier.padding(16.dp)) {
                Text("Scorecard", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                ScorecardGrid(
                    holes = holes,
                    pars = holes.associateWith { d.round.par(it) },
                    rows = d.sortedPlayers.map { d.scorecardRow(it) },
                    currentHole = holes.getOrNull(pager.currentPage),
                    onHoleClick = { h ->
                        showCard = false
                        scope.launch { pager.scrollToPage(holes.indexOf(h)) }
                    },
                )
                Spacer(Modifier.height(12.dp))
                LeaderboardCard(d)
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (confirmFinish) {
        val missing = holes.count { h -> me?.score(h)?.strokes == null }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finish round?") },
            text = {
                Text(
                    if (missing == 0) "Your round will be saved to your history."
                    else "$missing ${if (missing == 1) "hole has" else "holes have"} no score. Finish anyway?",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmFinish = false; vm.finish { onFinished(roundId) } }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep playing") } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this round?") },
            text = { Text("All scores for this round are deleted. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; vm.discard(onExit) }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Cancel") } },
        )
    }

    // A finished round opened here (e.g. from a stale back stack) goes straight to its summary.
    LaunchedEffect(d.round.status) {
        if (!editing && d.round.status == RoundStatus.FINISHED) onFinished(roundId)
    }
}

@Composable
private fun HolePage(d: RoundDetails, hole: Int, vm: PlayRoundViewModel, top: @Composable () -> Unit) {
    val par = d.round.par(hole)
    val me = d.me
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Hole $hole", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            val yards = me?.player?.yardages?.getOrNull(hole - 1)?.takeIf { it > 0 }
            Text(
                listOfNotNull("Par $par", "SI ${d.round.strokeIndex(hole)}", yards?.let { "$it yds" }).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        top()
        val teams = d.scrambleTeams()
        val byPos = d.sortedPlayers.associateBy { it.player.position }
        d.sortedPlayers.forEach { p ->
            val team = teams.firstOrNull { p.player.position in it }
            when {
                team == null -> if (p == me) MyScoreCard(p, hole, par, vm) else OtherPlayerRow(p, hole, par, vm)
                team.first() == p.player.position -> TeamScoreCard(team.mapNotNull { byPos[it] }, hole, par, vm)
            }
        }
        GamesStatusCard(d)
    }
}

@Composable
private fun MyScoreCard(p: RoundPlayerDetails, hole: Int, par: Int, vm: PlayRoundViewModel) {
    val s = p.score(hole)
    val rp = p.player.id
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Stepper(
                label = if (p.player.isMe) "Score" else p.player.playerName,
                value = s?.strokes?.toString() ?: "–",
                caption = s?.strokes?.let { Scoring.scoreName(it, par) },
                big = true,
                onMinus = { vm.stepStrokes(rp, hole, par, -1) },
                onPlus = { vm.stepStrokes(rp, hole, par, +1) },
                onValueClick = { if (s?.strokes == null) vm.stepStrokes(rp, hole, par, +1) },
            )
            HorizontalDivider()
            Stepper(
                label = "Putts",
                value = s?.putts?.toString() ?: "–",
                onMinus = { vm.stepPutts(rp, hole, -1) },
                onPlus = { vm.stepPutts(rp, hole, +1) },
            )
            if ((s?.putts ?: 0) > 0) {
                Stepper(
                    label = "First putt",
                    value = s?.firstPuttFeet?.let { "$it ft" } ?: "–",
                    caption = if (s?.firstPuttFeet == null) "Optional, for putting stats" else null,
                    onMinus = { vm.stepFirstPutt(rp, hole, -1) },
                    onPlus = { vm.stepFirstPutt(rp, hole, +1) },
                )
            }
            if (par > 3) {
                Text("Tee shot", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FairwayResult.LEFT to "← Left", FairwayResult.HIT to "Fairway",
                        FairwayResult.RIGHT to "Right →", FairwayResult.SHORT to "Short",
                    ).forEach { (f, label) ->
                        FilterChip(
                            selected = s?.fairway == f,
                            onClick = { vm.setFairway(rp, hole, if (s?.fairway == f) null else f) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            Stepper("Penalties", "${s?.penalties ?: 0}", { vm.stepPenalties(rp, hole, -1) }, { vm.stepPenalties(rp, hole, +1) })
            Stepper("Sand shots", "${s?.sandShots ?: 0}", { vm.stepSand(rp, hole, -1) }, { vm.stepSand(rp, hole, +1) })
            val gir = s?.strokes?.let { st -> s.putts?.let { pu -> st - pu <= par - 2 } }
            if (gir != null) {
                Text(
                    if (gir) "Green in regulation ✓" else "Green missed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (gir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One shared score for a scramble team. */
@Composable
private fun TeamScoreCard(members: List<RoundPlayerDetails>, hole: Int, par: Int, vm: PlayRoundViewModel) {
    val s = members.firstOrNull()?.score(hole)
    Card {
        Stepper(
            label = "Team: " + members.joinToString(" & ") { if (it.player.isMe) "You" else it.player.playerName },
            value = s?.strokes?.toString() ?: "–",
            caption = s?.strokes?.let { Scoring.scoreName(it, par) },
            onMinus = { vm.stepTeamStrokes(members.map { it.player.id }, hole, par, -1) },
            onPlus = { vm.stepTeamStrokes(members.map { it.player.id }, hole, par, +1) },
            modifier = Modifier.padding(12.dp),
        )
    }
}

/** Compact score entry for playing partners. */
@Composable
private fun OtherPlayerRow(p: RoundPlayerDetails, hole: Int, par: Int, vm: PlayRoundViewModel) {
    val s = p.score(hole)
    Card {
        Stepper(
            label = p.player.playerName,
            value = s?.strokes?.toString() ?: "–",
            caption = s?.strokes?.let { Scoring.scoreName(it, par) },
            onMinus = { vm.stepStrokes(p.player.id, hole, par, -1) },
            onPlus = { vm.stepStrokes(p.player.id, hole, par, +1) },
            modifier = Modifier.padding(12.dp),
        )
    }
}
