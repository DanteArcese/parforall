package app.parforall.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.feature.settings.UpdateBanner
import app.parforall.ui.LocalAppContainer

/** Extra Home cards contributed by features (last round, handicap…). */
typealias HomeCards = @Composable () -> Unit

@Composable
fun HomeScreen(
    onStartRound: () -> Unit,
    onResume: (Long) -> Unit,
    cards: HomeCards = {},
) {
    val rounds = LocalAppContainer.current.rounds
    val inProgress by remember { rounds.observeInProgress() }.collectAsStateWithLifecycle(null)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Par For All", style = MaterialTheme.typography.headlineMedium)
        UpdateBanner(Modifier.fillMaxWidth())
        val current = inProgress
        if (current != null) {
            Card(
                onClick = { onResume(current.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Round in progress", style = MaterialTheme.typography.labelLarge)
                    Text(current.courseName, style = MaterialTheme.typography.titleLarge)
                    Text("Tap to continue on hole ${current.currentHole}")
                }
            }
        } else {
            Button(onClick = onStartRound, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Icon(Icons.Filled.GolfCourse, null)
                Text("Start a round", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
        cards()
    }
}
