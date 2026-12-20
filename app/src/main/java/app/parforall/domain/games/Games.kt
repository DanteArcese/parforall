package app.parforall.domain.games

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How a head-to-head game is decided. */
@Serializable
enum class Scoring { MATCH, STROKE }

@Serializable
enum class ScrambleFormat(val label: String, val teamSizes: List<Int>) {
    /** Everyone on one team, against the course. */
    FOUR_PERSON("4-person scramble", listOf(4)),
    TWO_V_TWO("2 v 2 scramble", listOf(2, 2)),
    /** A team of three scrambles against one player on their own ball. */
    THREE_V_ONE("3 v 1 scramble", listOf(3, 1)),
}

/**
 * A game played in a round. Players are referred to by their position in the round (0 = first
 * listed, usually you), because that's stable from setup to the end of the round.
 */
@Serializable
sealed interface Game {
    val net: Boolean
    val label: String

    /** True if every player keeps playing their own ball (so the round can count for handicap). */
    fun ownBall(position: Int): Boolean = true

    @Serializable @SerialName("stableford")
    data class Stableford(override val net: Boolean = true) : Game {
        override val label get() = if (net) "Stableford (net)" else "Stableford"
    }

    @Serializable @SerialName("skins")
    data class Skins(override val net: Boolean = true, val carryOver: Boolean = true) : Game {
        override val label get() = if (net) "Skins (net)" else "Skins"
    }

    /** 1 v 1, or best ball 2 v 2: the better score of each side counts on each hole. */
    @Serializable @SerialName("match")
    data class BestBall(
        val sideA: List<Int>,
        val sideB: List<Int>,
        override val net: Boolean = true,
        val scoring: Scoring = Scoring.MATCH,
    ) : Game {
        override val label get() = (if (sideA.size > 1) "Best ball" else "Head to head") +
            (if (scoring == Scoring.MATCH) " match play" else " stroke play") + if (net) " (net)" else ""
    }

    /** Three bets: front nine, back nine and overall (18-hole rounds). */
    @Serializable @SerialName("nassau")
    data class Nassau(
        val sideA: List<Int>,
        val sideB: List<Int>,
        override val net: Boolean = true,
        val scoring: Scoring = Scoring.MATCH,
    ) : Game {
        override val label get() = "Nassau" + (if (scoring == Scoring.STROKE) " stroke play" else "") + if (net) " (net)" else ""
    }

    /**
     * A scramble: each team plays one ball, entering one score per hole. In 3 v 1, side B is
     * the single player on their own ball.
     */
    @Serializable @SerialName("scramble")
    data class Scramble(
        val format: ScrambleFormat,
        val sideA: List<Int>,
        val sideB: List<Int> = emptyList(),
        override val net: Boolean = false,
        val scoring: Scoring = Scoring.STROKE,
    ) : Game {
        override val label get() = format.label + (if (format != ScrambleFormat.FOUR_PERSON && scoring == Scoring.MATCH) ", match play" else "") +
            if (net) " (net)" else ""

        /** Teams that share one ball (the 3 v 1 single player is not one). */
        val teams: List<List<Int>> get() = when (format) {
            ScrambleFormat.FOUR_PERSON -> listOf(sideA)
            ScrambleFormat.TWO_V_TWO -> listOf(sideA, sideB)
            ScrambleFormat.THREE_V_ONE -> listOf(sideA)
        }

        override fun ownBall(position: Int): Boolean = teams.none { position in it }
    }
}

object GameCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; classDiscriminator = "type" }

    fun encode(games: List<Game>): String = if (games.isEmpty()) "" else json.encodeToString(games)

    /** Reads saved games; unreadable data (e.g. from a newer version) gives no games. */
    fun decode(text: String): List<Game> =
        if (text.isBlank()) emptyList() else runCatching { json.decodeFromString<List<Game>>(text) }.getOrDefault(emptyList())

    /** Whether the player at [position] played their own ball in every game. */
    fun ownBall(games: List<Game>, position: Int): Boolean = games.all { it.ownBall(position) }
}
