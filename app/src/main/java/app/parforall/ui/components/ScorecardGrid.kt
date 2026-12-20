package app.parforall.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.parforall.domain.scoring.HoleResult
import app.parforall.domain.scoring.Scoring
import app.parforall.ui.theme.ScoreColors

data class ScorecardRow(
    val name: String,
    val results: List<HoleResult>,
    /** Handicap strokes received per hole number (shown as dots), optional. */
    val strokesReceived: Map<Int, Int> = emptyMap(),
)

private sealed interface Column2 {
    data class Hole(val number: Int) : Column2
    data class Total(val label: String, val holes: List<Int>) : Column2
}

/**
 * Horizontal scorecard: hole numbers, par, then one row per player. Adds Out / In / Total
 * columns. Birdies are circled, bogeys boxed.
 */
@Composable
fun ScorecardGrid(
    holes: List<Int>,
    pars: Map<Int, Int>,
    rows: List<ScorecardRow>,
    modifier: Modifier = Modifier,
    currentHole: Int? = null,
    onHoleClick: ((Int) -> Unit)? = null,
) {
    val columns = buildList<Column2> {
        val front = holes.filter { it <= 9 }
        val back = holes.filter { it > 9 }
        front.forEach { add(Column2.Hole(it)) }
        if (front.isNotEmpty() && back.isNotEmpty()) add(Column2.Total("Out", front))
        back.forEach { add(Column2.Hole(it)) }
        if (front.isNotEmpty() && back.isNotEmpty()) add(Column2.Total("In", back))
        add(Column2.Total("Tot", holes))
    }
    val labelWidth = 72.dp
    val cellWidth = 40.dp
    Column(modifier.horizontalScroll(rememberScrollState())) {
        Row {
            Text("Hole", Modifier.width(labelWidth).padding(4.dp), fontWeight = FontWeight.Bold)
            columns.forEach { col ->
                val text = when (col) { is Column2.Hole -> "${col.number}"; is Column2.Total -> col.label }
                val highlighted = col is Column2.Hole && col.number == currentHole
                Text(
                    text,
                    Modifier.width(cellWidth)
                        .background(if (highlighted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .then(if (col is Column2.Hole && onHoleClick != null) Modifier.clickable { onHoleClick(col.number) } else Modifier)
                        .padding(vertical = 4.dp),
                    textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                )
            }
        }
        Row {
            Text("Par", Modifier.width(labelWidth).padding(4.dp))
            columns.forEach { col ->
                val text = when (col) {
                    is Column2.Hole -> "${pars[col.number] ?: ""}"
                    is Column2.Total -> "${col.holes.sumOf { pars[it] ?: 0 }}"
                }
                Text(text, Modifier.width(cellWidth).padding(vertical = 4.dp), textAlign = TextAlign.Center)
            }
        }
        rows.forEach { row ->
            val byHole = row.results.associateBy { it.number }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.name, Modifier.width(labelWidth).padding(4.dp), maxLines = 1, fontWeight = FontWeight.SemiBold)
                columns.forEach { col ->
                    Box(Modifier.width(cellWidth).padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
                        when (col) {
                            is Column2.Hole -> {
                                val r = byHole[col.number]
                                ScoreCell(r?.strokes, r?.par ?: 0, row.strokesReceived[col.number] ?: 0,
                                    if (onHoleClick != null) ({ onHoleClick(col.number) }) else null)
                            }
                            is Column2.Total -> {
                                val played = col.holes.mapNotNull { byHole[it]?.strokes }
                                Text(if (played.isEmpty()) "" else "${played.sum()}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScoreCell(strokes: Int?, par: Int, dots: Int = 0, onClick: (() -> Unit)? = null) {
    val diff = strokes?.let { it - par }
    val shape = if (diff != null && diff < 0) CircleShape else RoundedCornerShape(2.dp)
    val (fill, border, textColor) = when {
        diff == null || diff == 0 -> Triple(Color.Transparent, Color.Transparent, Color.Unspecified)
        diff <= -2 -> Triple(ScoreColors.Eagle, ScoreColors.Eagle, Color.White)
        diff == -1 -> Triple(Color.Transparent, ScoreColors.Birdie, ScoreColors.Birdie)
        diff == 1 -> Triple(Color.Transparent, ScoreColors.Bogey, ScoreColors.Bogey)
        else -> Triple(ScoreColors.Double, ScoreColors.Double, Color.White)
    }
    Box(
        Modifier.size(30.dp)
            .background(fill, shape)
            .border(1.5.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(strokes?.toString() ?: "·", color = textColor, fontWeight = FontWeight.SemiBold)
        if (dots > 0) {
            Text(
                "•".repeat(dots.coerceAtMost(3)),
                Modifier.align(Alignment.TopEnd),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

/** Summary line like "86 (+14)" for completed or partial rounds. */
fun scoreSummary(results: List<HoleResult>): String {
    val played = results.filter { it.played }
    if (played.isEmpty()) return "–"
    return "${Scoring.strokes(played)} (${Scoring.formatToPar(Scoring.toPar(played))})"
}
