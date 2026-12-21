package app.parforall.domain.shots

/** One club and how far it goes, from the golfer's own shots or a typical figure. */
data class ClubReach(val name: String, val meters: Double, val shots: Int, val yours: Boolean)

/** The club for a shot, and the next one down when the shot sits between the two. */
data class ClubAdvice(val club: ClubReach, val orShorter: ClubReach?)

object ClubAdvisor {
    /** Own averages count once a club has this many measured shots. */
    const val MIN_SHOTS = 3

    /** Below this it's a chip or a putt: no club is suggested. */
    const val MIN_METERS = 30.0

    private const val METERS_PER_YARD = 0.9144

    /** Typical total distances (yards) for a mid-handicap golfer, used until there are enough own shots. */
    private val TYPICAL_YARDS = mapOf(
        "driver" to 220, "1w" to 220,
        "2w" to 205, "3w" to 200, "4w" to 192, "5w" to 185, "7w" to 175, "9w" to 165,
        "2h" to 190, "3h" to 180, "4h" to 170, "5h" to 160, "6h" to 150,
        "1i" to 195, "2i" to 185, "3i" to 175, "4i" to 165, "5i" to 160, "6i" to 150,
        "7i" to 140, "8i" to 130, "9i" to 120,
        "pw" to 110, "aw" to 95, "gw" to 95, "uw" to 95, "sw" to 80, "lw" to 60,
    )

    /** "7 Iron", "7i", "3 Wood", "Pitching wedge" and the like → a key of the typical table. */
    fun key(name: String): String? {
        val n = name.lowercase().replace(Regex("[^a-z0-9 ]"), " ").trim().replace(Regex("\\s+"), " ")
        if (n.isEmpty()) return null
        if (n == "driver" || n == "dr") return "driver"
        Regex("^(\\d{1,2}) ?(wood|w|hybrid|h|rescue|utility|iron|i)$").find(n)?.let { m ->
            val kind = when (m.groupValues[2]) {
                "wood", "w" -> "w"
                "hybrid", "h", "rescue", "utility" -> "h"
                else -> "i"
            }
            return "${m.groupValues[1]}$kind".takeIf { it in TYPICAL_YARDS }
        }
        val wedge = when {
            n in setOf("pw", "p") || n.startsWith("pitching") -> "pw"
            n in setOf("gw", "aw", "uw") -> n
            n.startsWith("gap") || n.startsWith("approach") -> "gw"
            n in setOf("sw", "s") || n.startsWith("sand") -> "sw"
            n == "lw" || n.startsWith("lob") -> "lw"
            else -> null
        }
        return wedge
    }

    fun typicalMeters(name: String): Double? = key(name)?.let { TYPICAL_YARDS[it] }?.let { it * METERS_PER_YARD }

    /**
     * How far each club in [bag] goes: the golfer's own average once it has [MIN_SHOTS]
     * shots, else a typical figure. Clubs with neither (putter, unknown names) are left out.
     */
    fun reaches(bag: List<String>, history: List<ClubDistance>): List<ClubReach> {
        val own = history.associateBy { it.clubName }
        return bag.distinct().mapNotNull { name ->
            val h = own[name]
            when {
                h != null && h.shots >= MIN_SHOTS -> ClubReach(name, h.average, h.shots, yours = true)
                else -> typicalMeters(name)?.let { ClubReach(name, it, h?.shots ?: 0, yours = false) }
            }
        }.sortedBy { it.meters }
    }

    /**
     * The shortest club that gets there (within 3%), or the longest if none does. When the next
     * club down reaches within 6%, it is offered too ("7 Iron or 8 Iron").
     */
    fun advise(reaches: List<ClubReach>, meters: Double): ClubAdvice? {
        if (meters < MIN_METERS || reaches.isEmpty()) return null
        val sorted = reaches.sortedBy { it.meters }
        val i = sorted.indexOfFirst { it.meters >= meters * 0.97 }.let { if (it < 0) sorted.lastIndex else it }
        val club = sorted[i]
        val shorter = sorted.getOrNull(i - 1)?.takeIf { it.meters >= meters * 0.94 && club.meters >= meters }
        return ClubAdvice(club, shorter)
    }
}
