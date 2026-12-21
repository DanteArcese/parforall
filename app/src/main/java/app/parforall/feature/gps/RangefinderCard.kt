package app.parforall.feature.gps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.parforall.data.location.Fix
import app.parforall.domain.geo.GreenDistances
import app.parforall.domain.geo.HoleAdvance
import app.parforall.domain.geo.Rangefinder
import app.parforall.domain.playslike.PlaysLike
import app.parforall.domain.playslike.PlaysLikeDistance
import app.parforall.domain.playslike.Weather
import app.parforall.feature.playslike.PlaysLikeText

/** What the rangefinder can show right now. */
sealed interface GpsStatus {
    data object NoPermission : GpsStatus
    data object LocationOff : GpsStatus
    data object Waiting : GpsStatus
    data object NoGreen : GpsStatus
    data class Live(val fix: Fix, val distances: GreenDistances) : GpsStatus
}

@Composable
fun RangefinderCard(
    status: GpsStatus,
    yards: Boolean,
    hole: Int,
    suggestion: Int?,
    onEnableGps: () -> Unit,
    onGoToHole: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** How far the green center plays, when plays-like distances are on. */
    playsLike: PlaysLikeDistance? = null,
    weather: Weather? = null,
    extra: @Composable () -> Unit = {},
) {
    val unit = if (yards) "yds" else "m"
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (status) {
                GpsStatus.NoPermission -> {
                    Text("GPS distances", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "See how far you are from the front, middle and back of the green. Your location stays on this phone and is never sent anywhere.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = onEnableGps) { Text("Turn on GPS distances") }
                }
                GpsStatus.LocationOff -> Text("Location is off. Turn it on in your phone's settings to see distances.")
                GpsStatus.Waiting -> Text("Waiting for GPS…", style = MaterialTheme.typography.titleMedium)
                GpsStatus.NoGreen -> Text(
                    "No green position for hole $hole yet. Set it on the course to get distances.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                is GpsStatus.Live -> {
                    val d = status.distances
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                        Distance("Front", d.front?.let { Rangefinder.toUnits(it, yards) }, small = true)
                        Distance("Center", Rangefinder.toUnits(d.center, yards), small = false)
                        Distance("Back", d.back?.let { Rangefinder.toUnits(it, yards) }, small = true)
                    }
                    if (playsLike != null && PlaysLike.differs(playsLike)) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Plays like ${Rangefinder.toUnits(playsLike.total, yards)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(PlaysLikeText.breakdown(playsLike, yards), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val q = HoleAdvance.quality(status.fix.accuracyMeters)
                        Box(Modifier.size(10.dp).background(q.color(), CircleShape))
                        val acc = status.fix.accuracyMeters?.let { " ±${Rangefinder.toUnits(it.toDouble(), yards)} $unit" }.orEmpty()
                        Text("GPS$acc · distances in $unit", style = MaterialTheme.typography.bodySmall)
                    }
                    if (weather != null) Text(PlaysLikeText.weather(weather, yards), style = MaterialTheme.typography.bodySmall)
                    if (d.center > 1500) {
                        Text("You're a long way from this hole.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            extra()
            if (suggestion != null) {
                FilledTonalButton(onClick = { onGoToHole(suggestion) }, modifier = Modifier.fillMaxWidth()) {
                    Text("On the tee of hole $suggestion? Go to hole $suggestion")
                }
            }
        }
    }
}

@Composable
private fun Distance(label: String, value: Int?, small: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value?.toString() ?: "–",
            style = if (small) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private fun HoleAdvance.Quality.color() = when (this) {
    HoleAdvance.Quality.GOOD -> Color(0xFF2E7D32)
    HoleAdvance.Quality.FAIR -> Color(0xFFF9A825)
    HoleAdvance.Quality.POOR -> Color(0xFFC62828)
}
