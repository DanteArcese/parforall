package app.parforall.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.BuildConfig
import app.parforall.feature.lockscreen.DistanceService
import app.parforall.data.settings.DistanceUnit
import app.parforall.data.settings.UserSettings
import app.parforall.ui.LocalAppContainer
import app.parforall.feature.about.Feedback
import app.parforall.feature.backup.DataSection
import app.parforall.ui.components.SectionHeader
import app.parforall.ui.theme.ThemeMode
import app.parforall.update.UpdateState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onOpenBag: () -> Unit = {}, onOpenPlayers: () -> Unit = {}, onOpenAbout: () -> Unit = {}) {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle(UserSettings())
    val scope = rememberCoroutineScope()
    val repo = container.settings

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(16.dp))

        SectionHeader("Distances")
        DistanceUnit.entries.forEach { unit ->
            RadioRow(
                label = if (unit == DistanceUnit.YARDS) "Yards" else "Meters",
                selected = settings.units == unit,
            ) { scope.launch { repo.setUnits(unit) } }
        }

        SectionHeader("On the course")
        ListItem(
            headlineContent = { Text("Players") },
            supportingContent = { Text("People you play with and their handicaps") },
            modifier = Modifier.clickable(onClick = onOpenPlayers),
        )
        ListItem(
            headlineContent = { Text("My Bag") },
            supportingContent = { Text("Your clubs and how far you hit them") },
            modifier = Modifier.clickable(onClick = onOpenBag),
        )
        SwitchRow(
            label = "Suggest the next hole",
            supporting = "When you've scored a hole and walk onto the next tee",
            checked = settings.autoAdvanceHoles,
        ) { scope.launch { repo.setAutoAdvance(it) } }
        SwitchRow(
            label = "Plays-like distances",
            supporting = "Adjusts distances for slope, wind and temperature. Gets the weather and ground heights " +
                "for the course's location (never your own position) from Open-Meteo.",
            checked = settings.playsLike,
        ) { scope.launch { repo.setPlaysLike(it) } }
        SwitchRow(
            label = "Distances on the lock screen",
            supporting = "During a round with GPS distances on, front, center and back stay in a notification you can see " +
                "without unlocking. GPS stays on until the round ends or you tap Stop.",
            checked = settings.lockScreenDistances,
        ) { on ->
            scope.launch { repo.setLockScreenDistances(on) }
            if (!on) DistanceService.stop(context)
        }
        SwitchRow(
            label = "Keep screen on during a round",
            supporting = "Uses a little more battery; the screen still turns off when you leave the round",
            checked = settings.keepScreenOn,
        ) { scope.launch { repo.setKeepScreenOn(it) } }

        SectionHeader("Theme")
        ThemeMode.entries.forEach { mode ->
            RadioRow(
                label = when (mode) {
                    ThemeMode.SYSTEM -> "Follow system"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                },
                selected = settings.theme == mode,
            ) { scope.launch { repo.setTheme(mode) } }
        }
        SwitchRow(
            label = "High contrast",
            supporting = "Bolder colors that are easier to read in bright sunlight",
            checked = settings.highContrast,
        ) { scope.launch { repo.setHighContrast(it) } }

        SectionHeader("Your data")
        DataSection()

        SectionHeader("Updates")
        SwitchRow(
            label = "Check for updates automatically",
            supporting = "Once a day, from this app's GitHub Releases page",
            checked = settings.autoCheckUpdates,
        ) { scope.launch { repo.setAutoCheckUpdates(it) } }
        UpdateSection(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        SectionHeader("About")
        ListItem(
            headlineContent = { Text("Send feedback") },
            supportingContent = { Text("Report a problem or suggest something, on GitHub") },
            modifier = Modifier.clickable { Feedback.open(context) },
        )
        ListItem(
            headlineContent = { Text("About Par For All") },
            supportingContent = { Text("Version ${BuildConfig.VERSION_NAME} · licenses and credits") },
            modifier = Modifier.clickable(onClick = onOpenAbout),
        )
    }
}

@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun SwitchRow(label: String, supporting: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        modifier = Modifier.clickable { onChange(!checked) },
        headlineContent = { Text(label) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
    )
}

@Composable
private fun UpdateSection(modifier: Modifier = Modifier) {
    val updates = LocalAppContainer.current.updates
    val state by updates.state.collectAsStateWithLifecycle()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (val s = state) {
            UpdateState.Checking -> Text("Checking…")
            UpdateState.UpToDate -> Text("You have the latest version.")
            is UpdateState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error)
            else -> Unit
        }
        if (state !is UpdateState.Available && state !is UpdateState.Downloading) {
            Button(onClick = updates::checkNow, enabled = state != UpdateState.Checking) {
                Text("Check for updates")
            }
        }
        UpdateBanner(Modifier.fillMaxWidth())
    }
}

/** Shown when an update is available or downloading. Renders nothing otherwise. */
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    val updates = LocalAppContainer.current.updates
    val state by updates.state.collectAsStateWithLifecycle()
    val s = state
    if (s !is UpdateState.Available && s !is UpdateState.Downloading && s !is UpdateState.Installing) return
    Card(
        modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (s) {
                is UpdateState.Available -> {
                    Text("Version ${s.update.version} is available", style = MaterialTheme.typography.titleMedium)
                    if (s.update.notes.isNotBlank()) Text(s.update.notes, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { updates.downloadAndInstall(s.update) }) { Text("Install") }
                        TextButton(onClick = updates::dismiss) { Text("Later") }
                    }
                }
                is UpdateState.Downloading -> {
                    Text("Downloading version ${s.update.version}…")
                    LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                }
                else -> Text("Opening the installer…")
            }
        }
    }
}
