package app.parforall.feature.courses

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import app.parforall.feature.map.CoursePhotosCard
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseSource
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    courseId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onPlay: (() -> Unit)?,
    extraActions: @Composable (CourseDetails) -> Unit = {},
) {
    val repo = LocalAppContainer.current.courses
    val photos = LocalAppContainer.current.photos
    val conditions = LocalAppContainer.current.conditions
    val details by remember(courseId) { repo.observeDetails(courseId) }.collectAsStateWithLifecycle(null)
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val d = details

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(d?.course?.name.orEmpty()) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Edit course") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete course") }
                },
            )
        },
    ) { padding ->
        if (d == null) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val sub = listOfNotNull(
                d.course.location.takeIf { it.isNotBlank() },
                "${d.course.holeCount} holes",
                "Par ${d.sortedHoles.sumOf { it.par }}",
            ).joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.bodyLarge)
            if (d.course.source == CourseSource.OSM) {
                Text("Map data © OpenStreetMap contributors", style = MaterialTheme.typography.bodySmall)
            }
            if (onPlay != null) Button(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.GolfCourse, null)
                Text("Play this course", Modifier.padding(start = 8.dp))
            }
            extraActions(d)
            CoursePhotosCard(d)
            CourseCard(d)
            d.sortedTees.forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorDot(t.color, selected = false, size = 20)
                    val rating = listOfNotNull(t.courseRating?.let { "Rating $it" }, t.slope?.let { "Slope $it" })
                    val total = t.yardages.sum().takeIf { it > 0 }?.let { "$it yds" }
                    Text((listOf(t.name) + rating + listOfNotNull(total)).joinToString(" · "))
                }
            }
        }
    }

    if (confirmDelete && d != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${d.course.name}?") },
            text = { Text("The course and its tees are removed. Rounds you played here stay in your history.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    photos.delete(courseId)
                    conditions.delete(courseId)
                    scope.launch { repo.delete(courseId); onBack() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** Compact horizontal scorecard: hole, par, stroke index, and yardage per tee. */
@Composable
private fun CourseCard(d: CourseDetails) {
    val holes = d.sortedHoles
    val cell = Modifier.width(40.dp)
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        @Composable
        fun row(label: String, values: List<String>, bold: Boolean = false) {
            Row {
                Text(label, Modifier.width(64.dp), fontWeight = FontWeight.Bold)
                values.forEach {
                    Text(it, cell, textAlign = TextAlign.Center, fontWeight = if (bold) FontWeight.Bold else null)
                }
            }
        }
        row("Hole", holes.map { "${it.number}" }, bold = true)
        row("Par", holes.map { "${it.par}" })
        row("SI", holes.map { "${it.strokeIndex}" })
        d.sortedTees.filter { t -> t.yardages.any { it > 0 } }.forEach { t ->
            row(t.name, holes.map { h -> t.yardages.getOrNull(h.number - 1)?.takeIf { it > 0 }?.toString() ?: "–" })
        }
    }
}
