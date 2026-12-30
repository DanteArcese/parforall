package app.parforall.domain

import app.parforall.domain.geo.Geo
import app.parforall.domain.osm.CourseImportException
import app.parforall.domain.osm.CourseImporter
import app.parforall.domain.osm.ImportedHole
import app.parforall.domain.osm.OsmFeatureKind
import app.parforall.domain.osm.OsmParsers
import app.parforall.domain.osm.OverpassQueries
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class CourseImporterTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource("osm/$name")!!.readText()

    private val course by lazy { CourseImporter.build("way", 100, OsmParsers.overpass(fixture("maple_hollow.json"))) }

    @Test fun readsNameLocationAndHoleCount() {
        assertThat(course.name).isEqualTo("Maple Hollow Golf Club")
        assertThat(course.location).isEqualTo("Springfield")
        assertThat(course.holeCount).isEqualTo(9)
        assertThat(course.holes.map { it.number }).containsExactlyElementsIn(1..9).inOrder()
    }

    @Test fun parsFromMapOrEstimatedFromLength() {
        assertThat(course.holes.map { it.par }).containsExactly(4, 3, 5, 4, 4, 3, 5, 4, 4).inOrder()
        assertThat(course.holes.last().parFromMap).isFalse()
        assertThat(course.notes).contains("Par for hole 9 was estimated from the hole length. Check it against the scorecard.")
    }

    @Test fun strokeIndexesAreUniqueWithGapsFilled() {
        val si = course.holes.map { it.strokeIndex }
        assertThat(si.toSet()).hasSize(9)
        assertThat(si[0]).isEqualTo(5)
        assertThat(si[6]).isNotEqualTo(3) // duplicate of hole 5 replaced
        assertThat(course.notes.any { it.startsWith("Stroke indexes aren't all") }).isTrue()
    }

    @Test fun greenCenterIsMiddleOfGreenThenLineEnd() {
        val h1 = course.holes[0]
        val h2 = course.holes[1]
        val h4 = course.holes[3]
        // Hole 1 has a flag mapped 3 m east of the green's center; flags move, so it is ignored.
        val green1 = course.features.first { it.kind == OsmFeatureKind.GREEN && it.holeNumber == 1 }
        assertThat(Geo.distance(h1.greenCenter!!, Geo.centroid(green1.points)!!)).isLessThan(0.1)
        val green2 = course.features.first { it.kind == OsmFeatureKind.GREEN && it.holeNumber == 2 }
        assertThat(Geo.distance(h2.greenCenter!!, Geo.centroid(green2.points)!!)).isLessThan(0.5)
        assertThat(course.features.none { it.kind == OsmFeatureKind.GREEN && it.holeNumber == 4 }).isTrue()
        assertThat(h4.greenCenter).isNotNull()
        assertThat(course.notes).contains(
            "Hole 4 has no green mapped, so distances use the end of the hole line. You can set the green on the course.",
        )
    }

    @Test fun hazardsAndTeesGoToNearestHole() {
        fun hole(kind: OsmFeatureKind) = course.features.filter { it.kind == kind }.map { it.holeNumber }
        assertThat(hole(OsmFeatureKind.BUNKER)).containsExactly(2)
        assertThat(hole(OsmFeatureKind.WATER)).containsExactly(5)
        assertThat(hole(OsmFeatureKind.FAIRWAY)).containsExactly(1)
        assertThat(hole(OsmFeatureKind.TEE)).containsExactlyElementsIn(1..9)
        assertThat(course.features.count { it.kind == OsmFeatureKind.HOLE_PATH }).isEqualTo(9)
    }

    @Test fun holeLengthMeasuredAlongLine() {
        assertThat(course.holes[2].lengthMeters!!).isWithin(1.0).of(480.1)
    }

    @Test fun noHolesIsAPlainError() {
        val e = assertThrows(CourseImportException::class.java) {
            CourseImporter.build("way", 100, OsmParsers.overpass(fixture("nearby.json")))
        }
        assertThat(e.message).startsWith("Maple Hollow Golf Club has no holes mapped")
    }

    @Test fun fixStrokeIndexesFillsInHoleOrder() {
        fun h(n: Int, si: Int?) = ImportedHole(n, 4, true, si ?: 0, si != null, null, null, null)
        val fixed = CourseImporter.fixStrokeIndexes(listOf(h(1, 2), h(2, null), h(3, 2)), 3)
        assertThat(fixed.map { it.strokeIndex }).containsExactly(2, 1, 3).inOrder()
    }

    @Test fun estimatePar() {
        assertThat(CourseImporter.estimatePar(150.0)).isEqualTo(3)
        assertThat(CourseImporter.estimatePar(380.0)).isEqualTo(4)
        assertThat(CourseImporter.estimatePar(470.0)).isEqualTo(5)
        assertThat(CourseImporter.estimatePar(null)).isEqualTo(4)
    }

    @Test fun nearbySearchSkipsNodes() {
        val r = OsmParsers.overpassSearch(fixture("nearby.json"))
        assertThat(r.map { it.name }).containsExactly("Maple Hollow Golf Club", "Riverbend Links").inOrder()
        assertThat(r[0].description).isEqualTo("Springfield")
        assertThat(r[1].osmType).isEqualTo("relation")
        assertThat(r[1].position).isNotNull()
    }

    @Test fun nominatimKeepsGolfCoursesOnly() {
        val r = OsmParsers.nominatim(fixture("nominatim.json"))
        assertThat(r.map { it.osmId }).containsExactly(100L, 8L).inOrder()
        assertThat(r[1].name).isEqualTo("Maple Hollow North")
        assertThat(r[0].description).isEqualTo("Springfield, Minnesota, United States")
    }

    @Test fun brokenJsonPiecesAreSkipped() {
        val r = OsmParsers.overpass("""{"elements":[{"type":"way"},{"type":"node","id":1,"lat":1.0,"lon":2.0,"tags":{"golf":"pin"}}, 5]}""")
        assertThat(r).hasSize(1)
    }

    @Test fun queriesMentionTheCourse() {
        assertThat(OverpassQueries.course("relation", 42)).contains("relation(42)")
        assertThrows(IllegalArgumentException::class.java) { OverpassQueries.course("node", 1) }
    }
}
