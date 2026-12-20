package app.parforall.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** A simple line through [values] (oldest first), scaled to fit. Higher values are drawn higher. */
@Composable
fun LineChart(values: List<Double>, description: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.semantics { contentDescription = description }) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val max = values.max()
        val span = (max - min).takeIf { it > 0.01 } ?: 1.0
        val pad = 6.dp.toPx()
        val h = size.height - 2 * pad
        val stepX = size.width / (values.size - 1)
        fun pos(i: Int) = Offset(i * stepX, (pad + h * (1 - (values[i] - min) / span)).toFloat())
        drawLine(grid, Offset(0f, pad), Offset(size.width, pad))
        drawLine(grid, Offset(0f, pad + h), Offset(size.width, pad + h))
        val path = Path().apply {
            moveTo(pos(0).x, pos(0).y)
            for (i in 1 until values.size) lineTo(pos(i).x, pos(i).y)
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
        values.indices.forEach { drawCircle(color, 3.dp.toPx(), pos(it)) }
    }
}
