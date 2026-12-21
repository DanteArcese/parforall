package app.parforall.feature.practice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.UserSettings
import app.parforall.domain.practice.PracticeStats
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** Practice home: start or continue a session, progress per drill, past sessions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(onOpenSession: (Long) -> Unit, onBack: () -> Unit) {
    val c = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val sessions by remember { c.practice.observeSessions() }.collectAsStateWithLifecycle(emptyList())
    val results by remember { c.practice.observeResults() }.collectAsStateWithLifecycle(emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val yards = settings.units == DistanceUnit.YARDS
    val progress = remember(results) { PracticeStats.progress(results) }
    val going = sessions.firstOrNull { it.session.finishedAt == null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Practice") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { scope.launch { onOpenSession(c.practice.startOrContinue()) } },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text(if (going != null) "Continue practice" else "Start practice", style = MaterialTheme.typography.titleMedium) }
                    Text(
                        "Putting, short game and range drills. Count makes and misses, and see your progress per drill.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (progress.isNotEmpty()) {
                item { Header("Your progress") }
                items(progress, key = { "p-" + PracticeText.label(it, yards) }) { p ->
                    ListItem(
                        headlineContent = { Text(PracticeText.label(p, yards)) },
                        supportingContent = { Text(PracticeText.progress(p)) },
                        overlineContent = { Text(p.area.label) },
                    )
                }
            }
            if (sessions.isNotEmpty()) {
                item { Header("Sessions") }
                items(sessions, key = { "s-${it.session.id}" }) { s ->
                    ListItem(
                        headlineContent = { Text(PracticeText.date(s.session.startedAt) + if (s.session.finishedAt == null) " · in progress" else "") },
                        supportingContent = {
                            Text("${s.sets.size} ${if (s.sets.size == 1) "drill" else "drills"} · ${PracticeText.score(s.successes, s.attempts)}")
                        },
                        modifier = Modifier.clickable { onOpenSession(s.session.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
