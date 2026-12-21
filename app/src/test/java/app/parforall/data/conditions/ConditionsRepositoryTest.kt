package app.parforall.data.conditions

import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class ConditionsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val area = Bounds(42.0, -71.0, 42.015, -70.985) // 20 × 15 points: 3 requests

    @Test fun parsesOpenMeteoAnswers() {
        val m = OpenMeteo(FakeOpenMeteo())
        val w = m.parseWeather(FakeOpenMeteo.weather(temperatureC = -2.3, windMs = 2.28, fromDeg = 225.0, gustMs = 3.5))
        assertThat(w.temperatureC).isEqualTo(-2.3)
        assertThat(w.windSpeedMs).isEqualTo(2.28)
        assertThat(w.windFromDeg).isEqualTo(225.0)
        assertThat(w.gustMs).isEqualTo(3.5)
        assertThat(m.parseElevations("""{"elevation":[55.0, 57.0, 59.0]}""")).containsExactly(55.0, 57.0, 59.0).inOrder()
        val bad = runCatching { m.parseElevations("""{"error":true,"reason":"bad"}""") }.exceptionOrNull()
        assertThat(bad).isInstanceOf(IOException::class.java)
    }

    @Test fun sendsOnlyTheCourseAreaRoundedAndAtMost100PointsPerRequest() {
        val fake = FakeOpenMeteo()
        val m = OpenMeteo(fake)
        m.weather(LatLng(41.97464123, -71.33021987))
        assertThat(fake.urls.single()).contains("latitude=41.97&longitude=-71.33&")
        val heights = m.elevations((0 until 250).map { LatLng(42.0 + it * 1e-4, -71.0) })
        assertThat(heights).hasSize(250)
        assertThat(fake.elevationRequests).isEqualTo(3)
    }

    @Test fun heightsAreFetchedOnceAndKeptInAFile() = runBlocking {
        val fake = FakeOpenMeteo(height = { (it.lat - 42.0) * 10_000 })
        val repo = ConditionsRepository(tmp.root, OpenMeteo(fake))
        val grid = repo.elevation(7, area)!!
        assertThat(grid.rows * grid.cols).isEqualTo(20 * 15)
        assertThat(grid.at(LatLng(42.01, -70.99))!!).isWithin(0.1).of(100.0) // points are sent to 5 decimals
        assertThat(repo.elevation(7, area)).isSameInstanceAs(grid)
        assertThat(fake.elevationRequests).isEqualTo(3)

        // A new app start reads the file; no network.
        val offline = FakeOpenMeteo(failing = true)
        val again = ConditionsRepository(tmp.root, OpenMeteo(offline)).elevation(7, area)!!
        assertThat(again.heights).isEqualTo(grid.heights)
        assertThat(offline.urls).isEmpty()

        // A larger course area is fetched anew; deleting the course removes the file.
        val bigger = Bounds(41.99, -71.0, 42.015, -70.985)
        assertThat(repo.elevation(7, bigger)!!.bounds).isEqualTo(bigger)
        repo.delete(7)
        assertThat(tmp.root.listFiles()!!.toList()).isEmpty()
    }

    @Test fun failuresGiveNothingAndAreTriedAgainLater() = runBlocking {
        val fake = FakeOpenMeteo(failing = true)
        val repo = ConditionsRepository(tmp.root, OpenMeteo(fake))
        assertThat(repo.elevation(1, area)).isNull()
        assertThat(repo.weather(area.center)).isNull()
        fake.failing = false
        assertThat(repo.elevation(1, area)).isNotNull()
        assertThat(repo.weather(area.center)).isNotNull()
    }

    @Test fun weatherIsKeptForFifteenMinutesNearby() = runBlocking {
        var now = 0L
        val fake = FakeOpenMeteo()
        val repo = ConditionsRepository(tmp.root, OpenMeteo(fake), now = { now })
        repo.weather(LatLng(42.0, -71.0))
        now += 10 * 60_000
        repo.weather(LatLng(42.001, -71.001))
        assertThat(fake.weatherRequests).isEqualTo(1)
        repo.weather(LatLng(42.5, -71.0)) // another course
        assertThat(fake.weatherRequests).isEqualTo(2)
        now += 16 * 60_000
        repo.weather(LatLng(42.5, -71.0))
        assertThat(fake.weatherRequests).isEqualTo(3)
    }
}
