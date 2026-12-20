package app.parforall.feature.findcourse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.UserSettings
import app.parforall.domain.osm.CourseSearchResult
import app.parforall.ui.LocalAppContainer
import app.parforall.ui.appViewModel
import app.parforall.ui.components.rememberLocationRequest

const val OSM_ATTRIBUTION = "Course data © OpenStreetMap contributors (ODbL)"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindCourseScreen(onSaved: (Long) -> Unit, onBack: () -> Unit, redownload: CourseSearchResult? = null) {
    val vm = appViewModel("find-course") { FindCourseViewModel(it) }
    LaunchedEffect(redownload) { redownload?.let(vm::download) }
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by LocalAppContainer.current.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val yards = settings.units == DistanceUnit.YARDS
    val nearby = rememberLocationRequest(onGranted = vm::searchNearby, onDenied = vm::locationDenied)
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Find a course") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    label = { Text("Course name or town") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { IconButton(onClick = vm::searchByName) { Icon(Icons.Filled.Search, "Search") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.searchByName() }),
                )
                OutlinedButton(onClick = nearby, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.MyLocation, null)
                    Text("Courses near me", Modifier.padding(start = 8.dp))
                }
                state.busy?.let {
                    Text(it)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (state.searched && state.results.isEmpty() && state.busy == null) {
                    Text("No golf courses found. Try a different name, or add the course by hand.")
                }
                Text(OSM_ATTRIBUTION, style = MaterialTheme.typography.bodySmall)
            }
            LazyColumn {
                items(state.results, key = { "${it.osmType}${it.osmId}" }) { r ->
                    ListItem(
                        modifier = Modifier.clickable(enabled = state.busy == null) { vm.download(r) },
                        headlineContent = { Text(r.name) },
                        supportingContent = { if (r.description.isNotBlank()) Text(r.description, maxLines = 2) },
                        trailingContent = { vm.distanceText(r, yards)?.let { Text(it) } },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    state.preview?.let { p ->
        AlertDialog(
            onDismissRequest = vm::closePreview,
            title = { Text(p.course.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${p.course.holeCount} holes · par ${p.course.holes.sumOf { it.par }}")
                    if (p.changes != null) {
                        Text("You already have this course. Updating it:", style = MaterialTheme.typography.titleSmall)
                        if (p.changes.isEmpty()) Text("• No changes to pars, stroke indexes or greens. Map shapes are refreshed.")
                        p.changes.forEach { Text("• $it") }
                        Text("Your tees, ratings and own green positions are kept.", style = MaterialTheme.typography.bodySmall)
                    }
                    p.course.notes.forEach { note ->
                        Card { Text(note, Modifier.padding(8.dp), style = MaterialTheme.typography.bodyMedium) }
                    }
                    Text(OSM_ATTRIBUTION, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = vm::save) { Text(if (p.changes == null) "Save course" else "Update course") } },
            dismissButton = { TextButton(onClick = vm::closePreview) { Text("Cancel") } },
        )
    }
}
