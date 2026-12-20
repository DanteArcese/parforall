package app.parforall.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A value with − and + buttons. [big] makes glove-friendly buttons for the main score. */
@Composable
fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    caption: String? = null,
    valueColor: Color = Color.Unspecified,
    onValueClick: (() -> Unit)? = null,
) {
    val buttonSize = if (big) 64.dp else 48.dp
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        FilledTonalIconButton(onClick = onMinus, modifier = Modifier.size(buttonSize)) {
            Icon(Icons.Filled.Remove, contentDescription = "Less $label")
        }
        val text = @Composable {
            Text(
                value,
                modifier = Modifier.widthIn(min = if (big) 56.dp else 40.dp),
                textAlign = TextAlign.Center,
                color = valueColor,
                style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
            )
        }
        if (onValueClick != null) androidx.compose.material3.TextButton(onClick = onValueClick) { text() } else text()
        FilledTonalIconButton(onClick = onPlus, modifier = Modifier.size(buttonSize)) {
            Icon(Icons.Filled.Add, contentDescription = "More $label")
        }
    }
}
