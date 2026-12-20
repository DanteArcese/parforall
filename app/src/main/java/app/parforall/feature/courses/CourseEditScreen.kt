package app.parforall.feature.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.domain.course.TeeColors
import app.parforall.domain.course.TeeDraft
import app.parforall.ui.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseEditScreen(courseId: Long, onDone: (Long) -> Unit, onBack: () -> Unit) {
    val vm = appViewModel("course-edit-$courseId") { CourseEditViewModel(courseId, it.courses) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.savedId) { state.savedId?.let(onDone) }
    val d = state.draft

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (courseId == 0L) "New course" else "Edit course") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = vm::save, enabled = !state.loading) { Text("Save") } },
            )
        },
    ) { padding ->
        if (state.loading) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.errors.isNotEmpty()) item {
                Card { Column(Modifier.padding(12.dp)) {
                    state.errors.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
                } }
            }
            item {
                OutlinedTextField(d.name, { v -> vm.edit { it.copy(name = v) } }, Modifier.fillMaxWidth(),
                    label = { Text("Course name") }, singleLine = true)
            }
            item {
                OutlinedTextField(d.location, { v -> vm.edit { it.copy(location = v) } }, Modifier.fillMaxWidth(),
                    label = { Text("Town or area (optional)") }, singleLine = true)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Holes", style = MaterialTheme.typography.titleMedium)
                    listOf(9, 18).forEach { n ->
                        FilterChip(selected = d.holeCount == n, onClick = { vm.setHoleCount(n) }, label = { Text("$n") })
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth()) {
                    Text("Hole", Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge)
                    Text("Par", Modifier.width(140.dp), style = MaterialTheme.typography.labelLarge)
                    Text("Stroke index", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(d.holeCount) { i ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", Modifier.width(56.dp), style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.width(140.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.setPar(i, d.pars[i] - 1) }) { Icon(Icons.Filled.Remove, "Lower par") }
                        Text("${d.pars[i]}", style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = { vm.setPar(i, d.pars[i] + 1) }) { Icon(Icons.Filled.Add, "Raise par") }
                    }
                    OutlinedTextField(
                        d.strokeIndexes[i], { vm.setStrokeIndex(i, it) }, Modifier.width(88.dp),
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
            item { Text("Tees", style = MaterialTheme.typography.titleMedium) }
            items(d.tees.size) { i ->
                TeeEditor(
                    tee = d.tees[i],
                    holeCount = d.holeCount,
                    canRemove = d.tees.size > 1,
                    onChange = { t -> vm.editTee(i) { t } },
                    onRemove = { vm.removeTee(i) },
                )
            }
            item {
                OutlinedButton(onClick = vm::addTee) {
                    Icon(Icons.Filled.Add, null)
                    Text("Add tees", Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun TeeEditor(tee: TeeDraft, holeCount: Int, canRemove: Boolean, onChange: (TeeDraft) -> Unit, onRemove: () -> Unit) {
    var showNine by rememberSaveable { mutableStateOf(tee.frontRating.isNotBlank() || tee.backRating.isNotBlank()) }
    var showYards by rememberSaveable { mutableStateOf(false) }
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    tee.name, { onChange(tee.copy(name = it, color = if (tee.name.isBlank()) TeeColors.forName(it) else tee.color)) },
                    Modifier.weight(1f), label = { Text("Tee name") }, singleLine = true,
                )
                if (canRemove) IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, "Remove tees") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TeeColors.all.forEach { c ->
                    ColorDot(c, selected = tee.color == c) { onChange(tee.copy(color = c)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(tee.rating, { onChange(tee.copy(rating = it)) }, Modifier.weight(1f),
                    label = { Text("Course rating") }, singleLine = true, keyboardOptions = number)
                OutlinedTextField(tee.slope, { onChange(tee.copy(slope = it.filter(Char::isDigit).take(3))) }, Modifier.weight(1f),
                    label = { Text("Slope") }, singleLine = true, keyboardOptions = number)
            }
            if (holeCount == 18) {
                TextButton(onClick = { showNine = !showNine }) { Text(if (showNine) "Hide 9-hole ratings" else "9-hole ratings (optional)") }
                if (showNine) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(tee.frontRating, { onChange(tee.copy(frontRating = it)) }, Modifier.weight(1f),
                            label = { Text("Front rating") }, singleLine = true, keyboardOptions = number)
                        OutlinedTextField(tee.frontSlope, { onChange(tee.copy(frontSlope = it.filter(Char::isDigit).take(3))) }, Modifier.weight(1f),
                            label = { Text("Front slope") }, singleLine = true, keyboardOptions = number)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(tee.backRating, { onChange(tee.copy(backRating = it)) }, Modifier.weight(1f),
                            label = { Text("Back rating") }, singleLine = true, keyboardOptions = number)
                        OutlinedTextField(tee.backSlope, { onChange(tee.copy(backSlope = it.filter(Char::isDigit).take(3))) }, Modifier.weight(1f),
                            label = { Text("Back slope") }, singleLine = true, keyboardOptions = number)
                    }
                }
            }
            TextButton(onClick = { showYards = !showYards }) { Text(if (showYards) "Hide hole lengths" else "Hole lengths (yards, optional)") }
            if (showYards) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(holeCount) { i ->
                        OutlinedTextField(
                            tee.yardages.getOrElse(i) { "" },
                            { v -> onChange(tee.copy(yardages = List(holeCount) { j -> if (j == i) v.filter(Char::isDigit).take(3) else tee.yardages.getOrElse(j) { "" } })) },
                            Modifier.width(84.dp), label = { Text("${i + 1}") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorDot(color: Long, selected: Boolean, size: Int = 32, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.size(size.dp)
            .background(Color(color), CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}
