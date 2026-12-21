package app.parforall.feature.lockscreen

import app.parforall.domain.geo.GreenDistances
import app.parforall.domain.geo.Rangefinder
import app.parforall.domain.playslike.PlaysLike
import app.parforall.domain.playslike.PlaysLikeDistance

/** What the round notification says. */
data class LockScreenText(val title: String, val text: String)

object LockScreenTexts {
    fun of(hole: Int, par: Int, distances: GreenDistances?, playsLike: PlaysLikeDistance?, yards: Boolean, waiting: String?): LockScreenText {
        val title = "Hole $hole · Par $par"
        if (distances == null) return LockScreenText(title, waiting ?: "Waiting for GPS…")
        fun n(m: Double?) = m?.let { Rangefinder.toUnits(it, yards).toString() } ?: "–"
        val unit = if (yards) "yds" else "m"
        val plays = playsLike?.takeIf { PlaysLike.differs(it) }?.let { " · plays ${n(it.total)}" }.orEmpty()
        return LockScreenText(
            "$title · ${n(distances.center)} $unit",
            "Front ${n(distances.front)} · Center ${n(distances.center)} · Back ${n(distances.back)}$plays",
        )
    }
}
