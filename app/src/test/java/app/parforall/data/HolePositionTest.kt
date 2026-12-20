package app.parforall.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.CourseEntity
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
}
