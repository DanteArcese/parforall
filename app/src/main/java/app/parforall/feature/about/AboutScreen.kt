package app.parforall.feature.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.parforall.BuildConfig
import app.parforall.ui.components.SectionHeader

data class Library(val name: String, val by: String, val license: String, val url: String)

private const val APACHE = "Apache License 2.0"
private const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

/** Open-source libraries shipped inside the app. Keep in step with gradle/libs.versions.toml. */
val LIBRARIES = listOf(
    Library("Android Jetpack (Compose, Material 3, Navigation, Room, DataStore, Lifecycle, Core)", "The Android Open Source Project", APACHE, APACHE_URL),
    Library("Kotlin standard library, kotlinx.coroutines, kotlinx.serialization", "JetBrains", APACHE, APACHE_URL),
    Library("osmdroid", "osmdroid contributors", APACHE, APACHE_URL),
)

const val SOURCE_URL = "https://github.com/${BuildConfig.GITHUB_REPO}"
const val GPL_URL = "https://www.gnu.org/licenses/gpl-3.0.html"
const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
const val USGS_URL = "https://www.usgs.gov/programs/national-geospatial-program/national-map"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About Par For All") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "A free golf app with everything included: no accounts, no ads, no tracking. " +
                        "Your rounds stay on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Link("Source code", SOURCE_URL) { openLink(context, SOURCE_URL) }
            Link(
                "License: GNU GPL version 3",
                "You may use, study, share and change this app under the GPL-3.0. It comes with no warranty.",
            ) { openLink(context, GPL_URL) }
            Link("Send feedback", "Opens a pre-filled GitHub issue with your app and Android version") { Feedback.open(context) }

            SectionHeader("Map and course data")
            Link(
                "© OpenStreetMap contributors",
                "Course data, search and map tiles come from OpenStreetMap, available under the Open Database License (ODbL).",
            ) { openLink(context, OSM_COPYRIGHT_URL) }
            Link(
                "Aerial photos: USGS The National Map",
                "Satellite layer in the continental US: USDA NAIP imagery from the U.S. Geological Survey.",
            ) { openLink(context, USGS_URL) }

            SectionHeader("Open-source libraries")
            LIBRARIES.forEach { lib ->
                Link(lib.name, "${lib.by} · ${lib.license}") { openLink(context, lib.url) }
            }
        }
    }
}

@Composable
private fun Link(title: String, supporting: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(supporting) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
