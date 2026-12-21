package app.parforall.feature.shots

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.ClubType
import app.parforall.domain.shots.ClubAdvice
import app.parforall.domain.shots.ClubAdvisor
import app.parforall.domain.shots.ClubReach
import app.parforall.domain.shots.ClubStats
import app.parforall.ui.LocalAppContainer
import kotlinx.coroutines.flow.combine

/** How far each club in the bag goes: own averages where there are enough shots, else typical. */
@Composable
fun rememberClubReaches(): List<ClubReach> {
    val c = LocalAppContainer.current
    LaunchedEffect(Unit) { c.shots.bag() } // puts the default bag in place on first use
    val reaches by remember {
        combine(c.clubs.observeClubs(), c.shots.observeClubDistances()) { bag, history ->
            ClubAdvisor.reaches(bag.filter { it.active && it.type != ClubType.PUTTER }.map { it.name }, history)
        }
    }.collectAsStateWithLifecycle(emptyList())
    return reaches
}

object ClubText {
    /** "7 Iron" or "7 Iron or 8 Iron". */
    fun clubs(a: ClubAdvice): String = a.orShorter?.let { "${a.club.name} or ${it.name}" } ?: a.club.name

    /** Where the number comes from: "your avg 150 yds" or "typical 140 yds". */
    fun source(r: ClubReach, yards: Boolean): String {
        val d = "${ClubStats.rounded(r.meters, yards)} ${if (yards) "yds" else "m"}"
        return if (r.yours) "your avg $d" else "typical $d"
    }
}

/** "Club: 7 Iron (your avg 150 yds)" for a shot that plays [meters]; nothing for chips and putts. */
@Composable
fun ClubSuggestion(reaches: List<ClubReach>, meters: Double?, yards: Boolean) {
    val advice = meters?.let { ClubAdvisor.advise(reaches, it) } ?: return
    Column {
        Text(
            "Club: ${ClubText.clubs(advice)} (${ClubText.source(advice.club, yards)})",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (!advice.club.yours) {
            Text("Typical distances until you've marked 3 shots with a club.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
