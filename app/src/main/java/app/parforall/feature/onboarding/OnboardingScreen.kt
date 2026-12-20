package app.parforall.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.parforall.AppContainer
import app.parforall.data.settings.DistanceUnit
import app.parforall.feature.handicap.parseIndex
import app.parforall.feature.settings.RadioRow
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.launch

object Onboarding {
    /** Saves the first-run answers. A blank name keeps "Me"; a blank index leaves the handicap to be calculated. */
    suspend fun finish(c: AppContainer, name: String, units: DistanceUnit, index: Double?) {
        val me = c.players.me()
        c.players.save(me.copy(name = name.trim().ifBlank { me.name }))
        if (index != null) c.handicap.setManualIndex(index)
        c.settings.setUnits(units)
        c.settings.setOnboardingDone(true)
    }

    /** People who used the app before onboarding existed skip it. */
    suspend fun alreadyInUse(c: AppContainer): Boolean =
        c.database.courses().allCourses().isNotEmpty() || c.database.rounds().allDetails().isNotEmpty()
}

@Composable
fun OnboardingScreen() {
    val c = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var units by rememberSaveable { mutableStateOf(DistanceUnit.YARDS) }
    var indexText by rememberSaveable { mutableStateOf("") }
    val index = parseIndex(indexText)
    val indexError = indexText.isNotBlank() && index == null

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Welcome to Par For All", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Scoring, GPS distances, stats, handicap and games: all free, with no account. " +
                    "Everything stays on your phone.",
                style = MaterialTheme.typography.bodyLarge,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Your name") },
                supportingText = { Text("Shown on scorecards. You can change it later in Players.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Distances in", style = MaterialTheme.typography.titleMedium)
            Column {
                DistanceUnit.entries.forEach { u ->
                    RadioRow(if (u == DistanceUnit.YARDS) "Yards" else "Meters", units == u) { units = u }
                }
            }
            OutlinedTextField(
                value = indexText,
                onValueChange = { indexText = it },
                label = { Text("Handicap index (optional)") },
                supportingText = {
                    Text(
                        if (indexError) "Enter a number from +10.0 to 54.0, like 14.2"
                        else "Leave blank and the app works one out from your rounds. You can change it later.",
                    )
                },
                isError = indexError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { scope.launch { Onboarding.finish(c, name, units, index) } },
                enabled = !indexError,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text("Get started") }
            TextButton(
                onClick = { scope.launch { c.settings.setOnboardingDone(true) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Skip for now") }
        }
    }
}
