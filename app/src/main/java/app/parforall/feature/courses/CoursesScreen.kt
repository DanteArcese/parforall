package app.parforall.feature.courses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.CourseSource
import app.parforall.ui.LocalAppContainer

@Composable
fun CoursesScreen(
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onFindOnline: (() -> Unit)? = null,
) {
    val courses by LocalAppContainer.current.courses.observeCourses().collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    val shown = courses.filter {
        query.isBlank() || it.name.contains(query, true) || it.location.contains(query, true)
    }
    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add by hand") },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text("Courses", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search my courses") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (onFindOnline != null) {
                OutlinedButton(onClick = onFindOnline, modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                    Icon(Icons.Filled.TravelExplore, contentDescription = null)
                    Text("Find a course on OpenStreetMap", Modifier.padding(start = 8.dp))
                }
            }
            if (shown.isEmpty()) {
                Text(
                    if (courses.isEmpty()) "No courses yet. Add one to start keeping score." else "No courses match.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.id }) { c ->
                    ListItem(
                        modifier = Modifier.clickable { onOpen(c.id) },
                        headlineContent = { Text(c.name) },
                        supportingContent = {
                            val parts = listOfNotNull(
                                c.location.takeIf { it.isNotBlank() },
                                "${c.holeCount} holes",
                                if (c.source == CourseSource.OSM) "OpenStreetMap" else null,
                            )
                            Text(parts.joinToString(" · "))
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
