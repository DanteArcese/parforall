package app.parforall.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.parforall.feature.settings.UpdateBanner

@Composable
fun HomeScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Par For All", style = MaterialTheme.typography.headlineMedium)
        UpdateBanner(Modifier.fillMaxWidth())
        Text(
            "Free golf scoring, GPS and stats. Nothing behind a paywall.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
