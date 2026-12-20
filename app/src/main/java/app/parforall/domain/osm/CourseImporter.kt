package app.parforall.domain.osm

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng

/**
 * Builds a course from Overpass elements: numbers holes from `golf=hole` lines, matches
 * greens and tees to the ends of those lines, and assigns hazards to the nearest hole.
 */
object CourseImporter {
    private const val GREEN_MATCH_M = 50.0
    private const val TEE_MATCH_M = 60.0
    private const val FEATURE_MATCH_M = 90.0

    fun build(osmType: String, osmId: Long, elements: List<OsmElement>): ImportedCourse {
        val course = elements.firstOrNull { it.type == osmType && it.id == osmId }
        val name = course?.name ?: "Unnamed golf course"
        val location = listOfNotNull(course?.tags?.get("addr:city"), course?.tags?.get("addr:state")).joinToString(", ")

        // Hole lines, keyed by their number. Duplicates (e.g. 27-hole complexes) keep the first.
        val paths = elements.filter { it.golf == "hole" && it.geometry.size >= 2 }
            .mapNotNull { e -> holeNumber(e)?.let { it to e } }
            .filter { it.first in 1..18 }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.first() }
        if (paths.isEmpty()) {
            throw CourseImportException(
                "$name has no holes mapped in OpenStreetMap yet. You can add it by hand and set each green on the course.",
            )
        }
        val holeCount = if (paths.keys.max() <= 9) 9 else 18
        val notes = mutableListOf<String>()

        val greens = elements.filter { it.golf == "green" && it.geometry.size >= 3 }
        val tees = elements.filter { it.golf == "tee" && it.geometry.isNotEmpty() }
        val pins = elements.filter { it.golf == "pin" && it.type == "node" }.mapNotNull { it.geometry.firstOrNull() }

        val features = mutableListOf<ImportedFeature>()
        val holes = (1..holeCount).map { n ->
            val path = paths[n]
            val end = path?.geometry?.last()
            val start = path?.geometry?.first()
            val green = end?.let { e ->
                greens.firstOrNull { Geo.contains(it.geometry, e) }
                    ?: greens.minByOrNull { Geo.distanceToArea(e, it.geometry) }?.takeIf { Geo.distanceToArea(e, it.geometry) <= GREEN_MATCH_M }
            }
            val pin = green?.let { g -> pins.firstOrNull { Geo.contains(g.geometry, it) } }
            val greenCenter = pin ?: green?.let { Geo.centroid(it.geometry) } ?: end
            if (path != null) features += ImportedFeature(n, OsmFeatureKind.HOLE_PATH, path.geometry, closed = false)
            if (green != null) features += ImportedFeature(n, OsmFeatureKind.GREEN, green.geometry, closed = true)

            val length = path?.geometry?.let(Geo::lineLength)
            val mappedPar = path?.tags?.get("par")?.trim()?.toIntOrNull()?.takeIf { it in 3..6 }
            val mappedSi = path?.tags?.get("handicap")?.trim()?.toIntOrNull()?.takeIf { it in 1..18 }
            ImportedHole(
                number = n,
                par = mappedPar ?: estimatePar(length),
                parFromMap = mappedPar != null,
                strokeIndex = mappedSi ?: 0,
                strokeIndexFromMap = mappedSi != null,
                greenCenter = greenCenter,
                tee = start,
                lengthMeters = length,
            ) to (green != null)
        }

        val missingHoles = (1..holeCount).filter { it !in paths }
        if (missingHoles.isNotEmpty()) notes += "${holesText(missingHoles)} ${isAre(missingHoles)} not mapped. Enter par on the course page and set the green on the course."
        val noGreen = holes.filter { (h, hasGreen) -> !hasGreen && h.number in paths }.map { it.first.number }
        if (noGreen.isNotEmpty()) notes += "${holesText(noGreen)} ${if (noGreen.size == 1) "has" else "have"} no green mapped, so distances use the end of the hole line. You can set the green on the course."
        val estimated = holes.filter { !it.first.parFromMap }.map { it.first.number }
        if (estimated.isNotEmpty()) notes += "Par for ${holesText(estimated).lowercaseFirst()} was estimated from the hole length. Check it against the scorecard."

        val withSi = fixStrokeIndexes(holes.map { it.first }, holeCount)
        if (withSi.any { !it.strokeIndexFromMap }) {
            notes += "Stroke indexes aren't all in the map data; missing ones were filled in. Check them against the scorecard."
        }

        // Tees, fairways and hazards go to the nearest hole.
        val starts = withSi.mapNotNull { h -> h.tee?.let { h.number to it } }
        tees.forEach { t ->
            val c = Geo.centroid(t.geometry) ?: return@forEach
            val nearest = starts.minByOrNull { Geo.distance(c, it.second) }?.takeIf { Geo.distance(c, it.second) <= TEE_MATCH_M }
            features += ImportedFeature(nearest?.first, OsmFeatureKind.TEE, t.geometry, t.closed)
        }
        val lines = paths.filterKeys { it <= holeCount }.mapValues { it.value.geometry }
        elements.forEach { e ->
            val kind = when {
                e.golf == "fairway" -> OsmFeatureKind.FAIRWAY
                e.golf == "bunker" -> OsmFeatureKind.BUNKER
                e.golf == "water_hazard" || (e.golf == null && e.tags["natural"] == "water") -> OsmFeatureKind.WATER
                e.golf == "lateral_water_hazard" -> OsmFeatureKind.LATERAL_WATER
                e.golf == "rough" -> OsmFeatureKind.ROUGH
                else -> null
            } ?: return@forEach
            if (e.geometry.size < 3) return@forEach
            features += ImportedFeature(nearestHole(e.geometry, lines), kind, e.geometry, closed = true)
        }

        return ImportedCourse(
            osmType = osmType, osmId = osmId, name = name, location = location,
            center = course?.center ?: withSi.firstNotNullOfOrNull { it.greenCenter },
            holeCount = holeCount, holes = withSi, features = features, notes = notes,
        )
    }

    private fun holeNumber(e: OsmElement): Int? =
        e.tags["ref"]?.trim()?.toIntOrNull() ?: e.tags["name"]?.let { Regex("""\b(\d{1,2})\b""").find(it)?.groupValues?.get(1)?.toIntOrNull() }

    /** Par from hole length when the map has none (men's tees rule of thumb). */
    fun estimatePar(lengthMeters: Double?): Int {
        val yards = (lengthMeters ?: return 4) * Geo.YARDS_PER_METER
        return when {
            yards <= 250 -> 3
            yards <= 470 -> 4
            else -> 5
        }
    }

    /**
     * Keeps mapped stroke indexes when they are unique and fills the rest with the unused
     * numbers in hole order, so the result uses 1..holeCount (or 1..18 for 9 holes) once each.
     */
    fun fixStrokeIndexes(holes: List<ImportedHole>, holeCount: Int): List<ImportedHole> {
        val maxSi = if (holeCount == 9 && holes.any { it.strokeIndex > 9 }) 18 else holeCount
        val used = mutableSetOf<Int>()
        val kept = holes.map { h ->
            if (h.strokeIndexFromMap && h.strokeIndex <= maxSi && used.add(h.strokeIndex)) h
            else h.copy(strokeIndex = 0, strokeIndexFromMap = false)
        }
        val free = ArrayDeque((1..maxSi).filter { it !in used })
        return kept.map { if (it.strokeIndex == 0) it.copy(strokeIndex = free.removeFirst()) else it }
    }

    private fun nearestHole(area: List<LatLng>, lines: Map<Int, List<LatLng>>): Int? {
        val c = Geo.centroid(area) ?: return null
        return lines.minByOrNull { Geo.distanceToLine(c, it.value) }
            ?.takeIf { Geo.distanceToLine(c, it.value) <= FEATURE_MATCH_M }?.key
    }

    private fun holesText(numbers: List<Int>): String = when (numbers.size) {
        1 -> "Hole ${numbers[0]}"
        else -> "Holes ${numbers.dropLast(1).joinToString(", ")} and ${numbers.last()}"
    }

    private fun isAre(n: List<Int>) = if (n.size == 1) "is" else "are"
    private fun String.lowercaseFirst() = replaceFirstChar { it.lowercase() }
}
