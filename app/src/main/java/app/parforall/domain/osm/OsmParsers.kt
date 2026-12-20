package app.parforall.domain.osm

import app.parforall.domain.geo.LatLng
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Forgiving parsers for Overpass and Nominatim JSON. Unknown or broken parts are skipped. */
object OsmParsers {
    private val json = Json { ignoreUnknownKeys = true }

    fun overpass(text: String): List<OsmElement> {
        val root = json.parseToJsonElement(text).jsonObject
        val elements = root["elements"] as? JsonArray ?: return emptyList()
        return elements.mapNotNull { (it as? JsonObject)?.let(::element) }
    }

    private fun element(o: JsonObject): OsmElement? {
        val type = o.str("type") ?: return null
        val id = o["id"]?.jsonPrimitive?.longOrNull ?: return null
        val tags = (o["tags"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.contentOrNull.orEmpty() }.orEmpty()
        val geometry: List<LatLng> = when (type) {
            "node" -> listOfNotNull(point(o))
            "way" -> points(o["geometry"])
            "relation" -> {
                val members = (o["members"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
                val outer = members.filter { it.str("role") == "outer" }.ifEmpty { members }
                outer.flatMap { points(it["geometry"]) }
            }
            else -> emptyList()
        }
        val center = (o["center"] as? JsonObject)?.let(::point) ?: if (type == "node") geometry.firstOrNull() else null
        return OsmElement(type, id, tags, geometry, center)
    }

    private fun points(e: JsonElement?): List<LatLng> =
        (e as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::point) }

    private fun point(o: JsonObject): LatLng? {
        val lat = o["lat"]?.jsonPrimitive?.doubleOrNull ?: return null
        val lon = o["lon"]?.jsonPrimitive?.doubleOrNull ?: return null
        return LatLng(lat, lon)
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull

    /** Golf courses from an Overpass `out center tags` search. */
    fun overpassSearch(text: String): List<CourseSearchResult> = overpass(text)
        .filter { it.tags["leisure"] == "golf_course" && it.type != "node" }
        .map { e ->
            CourseSearchResult(
                osmType = e.type, osmId = e.id,
                name = e.name ?: "Unnamed golf course",
                description = listOfNotNull(e.tags["addr:city"], e.tags["addr:state"], e.tags["addr:country"]).joinToString(", "),
                position = e.center,
            )
        }

    /** Golf courses from a Nominatim `format=jsonv2` search. */
    fun nominatim(text: String): List<CourseSearchResult> {
        val arr = json.parseToJsonElement(text) as? JsonArray ?: return emptyList()
        return arr.mapNotNull { it as? JsonObject }
            .filter { (it.str("category") ?: it.str("class")) == "leisure" && it.str("type") == "golf_course" }
            .mapNotNull { o ->
                val type = o.str("osm_type") ?: return@mapNotNull null
                if (type == "node") return@mapNotNull null
                val id = o["osm_id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                val display = o.str("display_name").orEmpty()
                val name = o.str("name")?.takeIf { it.isNotBlank() } ?: display.substringBefore(',')
                val lat = o.str("lat")?.toDoubleOrNull()
                val lon = o.str("lon")?.toDoubleOrNull()
                CourseSearchResult(
                    osmType = type, osmId = id, name = name,
                    description = display.substringAfter(", ", ""),
                    position = if (lat != null && lon != null) LatLng(lat, lon) else null,
                )
            }
    }

    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()
}

/** Overpass QL queries. */
object OverpassQueries {
    fun nearby(center: LatLng, radiusMeters: Int = 25_000): String =
        """[out:json][timeout:25];
           |(way["leisure"="golf_course"](around:$radiusMeters,${center.lat},${center.lon});
           |relation["leisure"="golf_course"](around:$radiusMeters,${center.lat},${center.lon}););
           |out center tags;""".trimMargin()

    /** The course outline (with center) plus every golf feature inside it. */
    fun course(osmType: String, osmId: Long): String {
        require(osmType == "way" || osmType == "relation") { "Unsupported OSM type $osmType" }
        return """[out:json][timeout:60];
           |$osmType($osmId)->.c;
           |.c out center tags;
           |.c map_to_area->.a;
           |(way["golf"](area.a);node["golf"="pin"](area.a);relation["golf"](area.a);way["natural"="water"](area.a););
           |out geom tags;""".trimMargin()
    }
}
