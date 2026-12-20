package app.parforall.domain.osm

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng

/** A hole as currently saved on the phone. */
data class SavedHole(
    val number: Int,
    val par: Int,
    val strokeIndex: Int,
    val green: LatLng?,
    val greenEdited: Boolean,
    val tee: LatLng?,
    val teeEdited: Boolean,
)

/**
 * Combines a fresh download with what's saved. Your own green/tee positions always win;
 * mapped par and stroke index replace saved values, estimated ones never do.
 */
object ImportMerge {
    fun merge(saved: List<SavedHole>, imported: ImportedCourse): List<SavedHole> {
        val old = saved.associateBy { it.number }
        return imported.holes.map { h ->
            val o = old[h.number]
            SavedHole(
                number = h.number,
                par = if (o != null && !h.parFromMap) o.par else h.par,
                strokeIndex = if (o != null && !h.strokeIndexFromMap) o.strokeIndex else h.strokeIndex,
                green = if (o?.greenEdited == true) o.green else h.greenCenter,
                greenEdited = o?.greenEdited == true,
                tee = if (o?.teeEdited == true) o.tee else h.tee,
                teeEdited = o?.teeEdited == true,
            )
        }
    }

    /** Plain-language list of what a re-download changes. */
    fun changes(saved: List<SavedHole>, merged: List<SavedHole>, yards: Boolean = true): List<String> = buildList {
        val old = saved.associateBy { it.number }
        merged.forEach { m ->
            val o = old[m.number] ?: run { add("Hole ${m.number} is added."); return@forEach }
            if (o.par != m.par) add("Hole ${m.number}: par ${o.par} → ${m.par}")
            if (o.strokeIndex != m.strokeIndex) add("Hole ${m.number}: stroke index ${o.strokeIndex} → ${m.strokeIndex}")
            if (m.greenEdited) add("Hole ${m.number}: your green position is kept")
            else if (o.green != null && m.green != null) {
                val moved = Geo.distance(o.green, m.green)
                if (moved >= 3) {
                    val v = Math.round(if (yards) moved * Geo.YARDS_PER_METER else moved)
                    add("Hole ${m.number}: green center moves $v ${if (yards) "yds" else "m"}")
                }
            } else if (o.green == null && m.green != null) add("Hole ${m.number}: green position added")
            if (m.teeEdited) add("Hole ${m.number}: your tee position is kept")
        }
        val removed = saved.map { it.number }.filter { n -> merged.none { it.number == n } }
        if (removed.isNotEmpty()) add(if (removed.size == 1) "Hole ${removed[0]} is removed." else "Holes ${removed.joinToString(", ")} are removed.")
    }
}
