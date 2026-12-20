package app.parforall.feature.sg

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.RoundDetails
import app.parforall.domain.sg.SgCategory
import app.parforall.domain.sg.SgResult
import app.parforall.ui.LocalAppContainer
import kotlin.math.abs

const val SG_EXPLANATION =
    "Strokes gained compares each shot with how many strokes a skilled golfer would need from the " +
        "same spot. Above zero means better than that baseline, below zero means strokes lost. The " +
        "baseline in this app is an approximate one, so look at which area is lowest rather than at " +
        "the exact numbers. Mark your shots on the GPS card to get tee, approach and short-game " +
        "numbers; enter the first-putt distance for more accurate putting."

fun formatSg(v: Double): String = when {
    v > 0.05 -> "+%.1f".format(v)
    v < -0.05 -> "−%.1f".format(-v)
    else -> "0.0"
}

/**
 * Strokes gained by category. Totals are divided by [rounds] (for averages on the Stats
 * tab).
 */
@Composable
fun SgCard(result: SgResult, title: String, modifier: Modifier = Modifier, rounds: Int = 1) {
    var explain by rememberSaveable { mutableStateOf(false) }
    val div = rounds.coerceAtLeast(1)
    val values = SgCategory.entries.associateWith { (result.totals[it] ?: 0.0) / div }
    val scale = values.values.maxOf { abs(it) }.coerceAtLeast(1.0)
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text(formatSg(result.total / div), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            SgCategory.entries.forEach { c ->
                val v = values.getValue(c)
                val n = result.shots[c] ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.label, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
                    Bar(v, scale, Modifier.weight(2f).height(14.dp))
                    Text(
                        if (n == 0) "–" else formatSg(v), Modifier.width(56.dp),
                        textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            TextButton(onClick = { explain = !explain }) { Text(if (explain) "Hide explanation" else "What is this?") }
            if (explain) Text(SG_EXPLANATION, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A bar growing right from the middle for gains, left for losses. */
@Composable
private fun Bar(value: Double, scale: Double, modifier: Modifier) {
    val frac = (abs(value) / scale).toFloat().coerceIn(0f, 1f)
    val color = if (value >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
            if (value < 0 && frac > 0f) Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(color))
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
            if (value > 0 && frac > 0f) Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(color))
        }
    }
}

/** On a round summary: this round's strokes gained, when there's data for it. */
@Composable
fun RoundSgCard(d: RoundDetails) {
    val c = LocalAppContainer.current
    val holes by remember { c.courses.observeAllHoles() }.collectAsStateWithLifecycle(emptyList())
    val result = remember(d, holes) { d.strokesGained(holes) }
    if (result.shots.values.sum() == 0) return
    SgCard(result, title = "Strokes gained this round")
}
