package app.parforall.domain.practice

/** Where on the practice ground a drill is done. */
enum class PracticeArea(val label: String) { PUTTING("Putting"), SHORT_GAME("Short game"), RANGE("Range") }

/** How a drill's distance is shown: feet on the green, yards (or meters) elsewhere. */
enum class DrillDistance { NONE, FEET, YARDS }

/**
 * A practice drill: [attempts] balls by default, each one a success ([success], e.g. "Holed")
 * or not. [distances] (meters) are suggestions to pick from; [club] asks which club was used.
 */
data class Drill(
    val id: String,
    val area: PracticeArea,
    val name: String,
    val how: String,
    val success: String,
    val attempts: Int,
    val distance: DrillDistance = DrillDistance.NONE,
    val distances: List<Double> = emptyList(),
    val club: Boolean = false,
)

object Drills {
    const val CUSTOM = "custom"
    private const val FT = 0.3048
    private const val YD = 0.9144

    val all = listOf(
        Drill(
            "short-putts", PracticeArea.PUTTING, "Short putts",
            "Putt from short range around the hole. Every one should drop.",
            success = "Holed", attempts = 10, distance = DrillDistance.FEET, distances = listOf(3, 4, 5).map { it * FT },
        ),
        Drill(
            "ladder", PracticeArea.PUTTING, "Distance ladder",
            "Work out from the hole, one distance per set.",
            success = "Holed", attempts = 5, distance = DrillDistance.FEET, distances = listOf(6, 10, 15, 20).map { it * FT },
        ),
        Drill(
            "lag", PracticeArea.PUTTING, "Lag putting",
            "Long putts: a success finishes within 3 feet of the hole.",
            success = "Inside 3 ft", attempts = 10, distance = DrillDistance.FEET, distances = listOf(25, 35, 45).map { it * FT },
        ),
        Drill(
            "chip-close", PracticeArea.SHORT_GAME, "Chip it close",
            "Chip or pitch from off the green: a success finishes within 6 feet.",
            success = "Inside 6 ft", attempts = 10, distance = DrillDistance.YARDS, distances = listOf(10, 20, 30, 50).map { it * YD }, club = true,
        ),
        Drill(
            "bunker", PracticeArea.SHORT_GAME, "Bunker escapes",
            "From a greenside bunker: a success is out and on the green.",
            success = "On the green", attempts = 10,
        ),
        Drill(
            "up-and-down", PracticeArea.SHORT_GAME, "Up and down",
            "Drop a ball around the green, chip, then putt out: a success takes two shots or fewer.",
            success = "Up and down", attempts = 9,
        ),
        Drill(
            "target", PracticeArea.RANGE, "Target practice",
            "Pick a flag or target for the club: a success lands near enough to putt from.",
            success = "On target", attempts = 10, distance = DrillDistance.YARDS, club = true,
        ),
        Drill(
            "fairway", PracticeArea.RANGE, "Fairway finder",
            "Pick two markers about 30 yards apart as a fairway: a success finishes between them.",
            success = "In the fairway", attempts = 10, club = true,
        ),
        Drill(
            "free", PracticeArea.RANGE, "Free practice",
            "Hit balls with any club; count the ones you're happy with.",
            success = "Good shot", attempts = 20, club = true,
        ),
    )

    fun byId(id: String): Drill? = all.firstOrNull { it.id == id }

    /** A drill the golfer names themselves. */
    fun custom(name: String, area: PracticeArea) = Drill(CUSTOM, area, name.trim().ifEmpty { "Your drill" }, "", "Success", 10, club = area != PracticeArea.PUTTING)
}
