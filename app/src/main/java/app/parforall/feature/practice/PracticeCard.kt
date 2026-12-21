package app.parforall.feature.practice

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.ui.LocalAppContainer

/** Home card: go to practice, or straight back into a session that's going on. */
@Composable
fun PracticeCard(onOpen: () -> Unit, onContinue: (Long) -> Unit) {
    val practice = LocalAppContainer.current.practice
    val going by remember { practice.observeInProgress() }.collectAsStateWithLifecycle(null)
    val g = going
    Card(onClick = { if (g != null) onContinue(g.id) else onOpen() }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(if (g != null) "Practice in progress" else "Practice", style = MaterialTheme.typography.titleMedium)
            Text(
                if (g != null) "Tap to carry on counting" else "Putting, short game and range drills, with your progress",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
