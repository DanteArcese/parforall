package app.parforall.domain.osm

import app.parforall.domain.geo.LatLng

/** A simplified OpenStreetMap element from an Overpass `out geom` / `out center` response. */
data class OsmElement(
    val type: String,
    val id: Long,
    val tags: Map<String, String>,
    /** Way geometry, or the outer ring(s) of a relation joined together, or a node's position. */
    val geometry: List<LatLng>,
    val center: LatLng? = null,
) {
    val closed: Boolean get() = geometry.size > 3 && geometry.first() == geometry.last()
    val golf: String? get() = tags["golf"]
    val name: String? get() = tags["name"]
}

/** A course found by a search. */
data class CourseSearchResult(
    val osmType: String,
    val osmId: Long,
    val name: String,
    val description: String,
    val position: LatLng?,
)

enum class OsmFeatureKind { HOLE_PATH, GREEN, TEE, FAIRWAY, BUNKER, WATER, LATERAL_WATER, ROUGH }

data class ImportedFeature(
    val holeNumber: Int?,
    val kind: OsmFeatureKind,
    val points: List<LatLng>,
    val closed: Boolean,
)

data class ImportedHole(
    val number: Int,
    val par: Int,
    val parFromMap: Boolean,
    val strokeIndex: Int,
    val strokeIndexFromMap: Boolean,
    val greenCenter: LatLng?,
    val tee: LatLng?,
    /** Length along the mapped hole line, in meters. */
    val lengthMeters: Double?,
)

data class ImportedCourse(
    val osmType: String,
    val osmId: Long,
    val name: String,
    val location: String,
    val center: LatLng?,
    val holeCount: Int,
    val holes: List<ImportedHole>,
    val features: List<ImportedFeature>,
    /** Plain-language notes about missing or estimated data. */
    val notes: List<String>,
)

class CourseImportException(message: String) : Exception(message)
