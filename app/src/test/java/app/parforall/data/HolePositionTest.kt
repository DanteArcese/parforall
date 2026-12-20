package app.parforall.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.osm.ImportedFeature
import app.parforall.domain.osm.OsmFeatureKind
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.TeeSetEntity
import app.parforall.data.repo.CourseRepository
import app.parforall.domain.geo.LatLng
import app.parforall.domain.osm.ImportedCourse
import app.parforall.domain.osm.ImportedHole
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HolePositionTest {
    @Test fun handMadeCourseBecomesAGpsCourse() = runTest {
        val db = inMemoryDb()
        val repo = CourseRepository(db)
        val id = repo.save(
            CourseEntity(name = "Backyard Nine", holeCount = 9),
            (1..9).map { HoleEntity(courseId = 0, number = it) },
            listOf(TeeSetEntity(courseId = 0, name = "White")),
        )
        val green = LatLng(45.001, -93.0)
        val tee = LatLng(45.0, -93.0)
        repo.setHolePosition(id, 3, green = green)
        repo.setHolePosition(id, 3, tee = tee)

        val d = repo.details(id)!!
        val h3 = d.sortedHoles[2]
        assertThat(h3.greenCenter).isEqualTo(green)
        assertThat(h3.tee).isEqualTo(tee)
        assertThat(h3.greenEdited).isTrue()
        assertThat(h3.teeEdited).isTrue()
        assertThat(d.sortedHoles[0].greenEdited).isFalse()
        assertThat(d.course.latitude).isEqualTo(green.lat) // course now has a location
        db.close()
    }

    @Test fun ownPositionSurvivesUpdateFromMap() = runTest {
        val db = inMemoryDb()
        val repo = CourseRepository(db)
        val mapGreen = LatLng(45.002, -93.0)
        fun imported() = ImportedCourse("way", 7, "Mapped", "", null, 9,
            (1..9).map { ImportedHole(it, 4, true, it, true, mapGreen, null, 300.0) }, emptyList(), emptyList())
        val id = repo.saveImported(imported())
        val mine = LatLng(45.0021, -93.0001)
        repo.setHolePosition(id, 1, green = mine)
        repo.saveImported(imported())
        val d = repo.details(id)!!
        assertThat(d.sortedHoles[0].greenCenter).isEqualTo(mine)
        assertThat(d.sortedHoles[1].greenCenter).isEqualTo(mapGreen)
        db.close()
    }

    @Test fun tracedShapesSurviveUpdateFromMap() = runTest {
        val db = inMemoryDb()
        val repo = CourseRepository(db)
        val green = LatLng(45.002, -93.0)
        val mapped = ImportedFeature(1, OsmFeatureKind.GREEN, listOf(LatLng(45.0019, -93.0001), LatLng(45.0021, -93.0001), LatLng(45.0021, -92.9999)), true)
        fun imported(features: List<ImportedFeature>) = ImportedCourse("way", 8, "Mapped", "", null, 9,
            (1..9).map { ImportedHole(it, 4, true, it, true, green, null, 300.0) }, features, emptyList())
        val id = repo.saveImported(imported(listOf(mapped)))
        val bunker = listOf(LatLng(45.001, -93.0), LatLng(45.0011, -93.0), LatLng(45.0011, -93.0001))
        repo.addTracedFeature(id, 1, FeatureType.BUNKER, bunker)

        // The map now has the green twice (say it was redrawn): the old copy goes, the traced bunker stays.
        repo.saveImported(imported(listOf(mapped, mapped)))
        val after = db.courses().features(id)
        assertThat(after.filter { !it.edited }).hasSize(2)
        val traced = after.single { it.edited }
        assertThat(traced.type).isEqualTo(FeatureType.BUNKER)
        assertThat(traced.points).isEqualTo(bunker)
        assertThat(traced.holeNumber).isEqualTo(1)

        // Only traced shapes can be deleted from the map.
        repo.deleteTracedFeature(after.first { !it.edited })
        repo.deleteTracedFeature(traced)
        assertThat(db.courses().features(id).map { it.edited }).containsExactly(false, false)
        db.close()
    }
}
