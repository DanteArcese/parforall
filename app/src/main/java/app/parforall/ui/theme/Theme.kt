package app.parforall.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FairwayGreen = Color(0xFF1B5E20)
private val LightGreen = Color(0xFF81C784)
private val FlagYellow = Color(0xFFFFD54F)
private val Sand = Color(0xFFE8D9A8)

private val LightColors = lightColorScheme(
    primary = FairwayGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF002204),
    secondary = Color(0xFF5D4037),
    secondaryContainer = Sand,
    tertiary = Color(0xFF00658E),
    background = Color(0xFFFBFDF7),
    surface = Color(0xFFFBFDF7),
)

private val DarkColors = darkColorScheme(
    primary = LightGreen,
    onPrimary = Color(0xFF00390A),
    primaryContainer = Color(0xFF1E5223),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = Sand,
    tertiary = FlagYellow,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun ParForAllTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

/** Score colors shared by scorecards. */
object ScoreColors {
    val Eagle = Color(0xFFF9A825)
    val Birdie = Color(0xFFC62828)
    val Par = Color.Unspecified
    val Bogey = Color(0xFF1565C0)
    val Double = Color(0xFF283593)
}
