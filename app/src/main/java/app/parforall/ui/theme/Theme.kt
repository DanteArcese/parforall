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

/** Strong contrast for bright sunlight: near-black text on white, deeper accent colors. */
private val HighContrastLight = lightColorScheme(
    primary = Color(0xFF003300),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF003300),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF3E2723),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE082),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF002F6C),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE6E6E6),
    onSurfaceVariant = Color.Black,
    surfaceContainer = Color(0xFFF0F0F0),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE0E0E0),
    surfaceContainerLow = Color(0xFFF7F7F7),
    outline = Color.Black,
    outlineVariant = Color(0xFF444444),
    error = Color(0xFF9B0000),
)

private val HighContrastDark = darkColorScheme(
    primary = Color(0xFFB9F6CA),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFFB9F6CA),
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFFFFE082),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFFFE082),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFFFFEB3B),
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color.White,
    surfaceContainer = Color(0xFF141414),
    surfaceContainerHigh = Color(0xFF1E1E1E),
    surfaceContainerHighest = Color(0xFF282828),
    surfaceContainerLow = Color(0xFF0A0A0A),
    outline = Color.White,
    outlineVariant = Color(0xFFBBBBBB),
    error = Color(0xFFFF8A80),
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun ParForAllTheme(mode: ThemeMode = ThemeMode.SYSTEM, highContrast: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = when {
        highContrast && dark -> HighContrastDark
        highContrast -> HighContrastLight
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** Score colors shared by scorecards. */
object ScoreColors {
    val Eagle = Color(0xFFF9A825)
    val Birdie = Color(0xFFC62828)
    val Par = Color.Unspecified
    val Bogey = Color(0xFF1565C0)
    val Double = Color(0xFF283593)
}
