package app.parforall.domain.scoring

/** A player's results for the leaderboard, with handicap strokes per hole number. */
data class LeaderboardInput(
    val key: Long,
    val name: String,
    val results: List<HoleResult>,
    val strokesReceived: Map<Int, Int> = emptyMap(),
)

data class LeaderboardEntry(
    val key: Long,
    val name: String,
    val thru: Int,
    val gross: Int,
    val grossToPar: Int,
    val net: Int,
    val netToPar: Int,
    /** 1-based position; tied players share it. */
    val position: Int = 0,
    val tied: Boolean = false,
)

object Leaderboard {
    /** One entry per player, over the holes they've played. Strokes received count only on played holes. */
    fun entry(p: LeaderboardInput): LeaderboardEntry {
        val played = p.results.filter { it.played }
        val gross = played.sumOf { it.strokes!! }
        val par = played.sumOf { it.par }
        val strokes = played.sumOf { p.strokesReceived[it.number] ?: 0 }
        return LeaderboardEntry(p.key, p.name, played.size, gross, gross - par, gross - strokes, gross - strokes - par)
    }

    /**
     * Sorted by score to par ([net] or gross), so players who have played different numbers of
     * holes compare fairly. Players with no holes played go last.
     */
    fun rank(players: List<LeaderboardInput>, net: Boolean): List<LeaderboardEntry> {
        val entries = players.map(::entry)
        fun score(e: LeaderboardEntry) = if (net) e.netToPar else e.grossToPar
        val sorted = entries.sortedWith(compareBy<LeaderboardEntry>({ it.thru == 0 }, { score(it) }, { -it.thru }, { it.name }))
        return sorted.map { e ->
            if (e.thru == 0) return@map e.copy(position = 0)
            val better = sorted.count { it.thru > 0 && score(it) < score(e) }
            val same = sorted.count { it.thru > 0 && score(it) == score(e) }
            e.copy(position = better + 1, tied = same > 1)
        }
    }
}
