package app.parforall.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.backup.BackupRepository
import app.parforall.data.db.CourseSource
import app.parforall.data.db.FeatureType
import app.parforall.data.db.HoleEntity
import app.parforall.data.osm.OsmClient
import app.parforall.data.osm.OsmNetworkException
import app.parforall.data.repo.CourseRepository
import app.parforall.domain.geo.LatLng
import com.google.common.truth.Truth.assertThat
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetSocketAddress
import java.net.URLDecoder

@RunWith(AndroidJUnit4::class)
class OsmImportTest {
    private lateinit var server: HttpServer
    private var status = 200
    /** Statuses to answer with first, before [status]. */
    private val queued = ArrayDeque<Int>()
    private val requests = mutableListOf<String>()
    private lateinit var client: OsmClient

    private fun fixture(name: String) = javaClass.classLoader!!.getResource("osm/$name")!!.readText()

    @Before fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            val body = URLDecoder.decode(ex.requestBody.readBytes().decodeToString(), "UTF-8")
            requests += ex.requestURI.toString() + " " + body
            val text = when {
                ex.requestURI.path.startsWith("/search") -> fixture("nominatim.json")
                body.contains("around:") -> fixture("nearby.json")
                else -> fixture("maple_hollow.json")
            }.toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            val status = queued.removeFirstOrNull() ?: status
            ex.sendResponseHeaders(status, if (status == 200) text.size.toLong() else -1)
            if (status == 200) ex.responseBody.use { it.write(text) } else ex.close()
        }
        server.start()
        val base = "http://127.0.0.1:${server.address.port}"
        client = OsmClient(overpassUrl = "$base/api/interpreter", nominatimUrl = "$base/search", retryDelaysMs = listOf(1, 1))
    }

    @After fun tearDown() = server.stop(0)

    @Test fun searchesAndDownloads() = runTest {
        assertThat(client.searchByName("maple hollow").map { it.osmId }).containsExactly(100L, 8L).inOrder()
        assertThat(requests.last()).contains("q=maple+hollow")
        assertThat(client.nearby(LatLng(45.0, -93.0)).map { it.name }).contains("Riverbend Links")
        assertThat(requests.last()).contains("around:25000,45.0,-93.0")
        val course = client.download("way", 100)
        assertThat(course.holeCount).isEqualTo(9)
        assertThat(requests.last()).contains("way(100)")
    }

    @Test fun busyServerIsExplainedAfterRetries() {
        listOf(429, 502, 503, 504).forEach { code ->
            status = code
            requests.clear()
            val e = assertThrows(OsmNetworkException::class.java) { kotlinx.coroutines.runBlocking { client.nearby(LatLng(0.0, 0.0)) } }
            assertThat(e.message).isEqualTo(OsmClient.BUSY)
            assertThat(requests).hasSize(3) // first try + 2 retries
        }
    }

    @Test fun briefOutageIsRetried() = runTest {
        queued.addAll(listOf(502, 504))
        assertThat(client.nearby(LatLng(45.0, -93.0)).map { it.name }).contains("Riverbend Links")
        assertThat(requests).hasSize(3)
    }

    @Test fun otherErrorsAreNotRetried() {
        status = 400
        val e = assertThrows(OsmNetworkException::class.java) { kotlinx.coroutines.runBlocking { client.nearby(LatLng(0.0, 0.0)) } }
        assertThat(e.message).contains("(400)")
        assertThat(requests).hasSize(1)
    }

    @Test fun saveThenUpdateKeepsEditsAndTees() = runTest {
        val db = inMemoryDb()
        val repo = CourseRepository(db)
        val imported = client.download("way", 100)
        assertThat(repo.importChanges(imported, yards = true)).isNull()
        val id = repo.saveImported(imported)

        val d = repo.details(id)!!
        assertThat(d.course.source).isEqualTo(CourseSource.OSM)
        assertThat(d.course.osmId).isEqualTo(100L)
        assertThat(d.sortedTees.single().name).isEqualTo("Map")
        assertThat(d.sortedTees.single().yardages[2]).isEqualTo(525) // 480 m line
        assertThat(repo.features(id).count { it.type == FeatureType.GREEN }).isEqualTo(8)

        // The golfer moves hole 1's green, renames the tees, then updates from the map.
        val mine = LatLng(45.0031, -93.0)
        repo.updateHole(d.sortedHoles[0].copy(greenLat = mine.lat, greenLon = mine.lon, greenEdited = true))
        repo.save(d.course.copy(name = "Maple Hollow GC"), repo.details(id)!!.sortedHoles, listOf(d.sortedTees[0].copy(name = "Blue")))

        val changes = repo.importChanges(imported, yards = true)!!
        assertThat(changes).contains("Hole 1: your green position is kept")
        val again = repo.saveImported(imported)
        assertThat(again).isEqualTo(id)
        val after = repo.details(id)!!
        assertThat(after.course.name).isEqualTo("Maple Hollow GC")
        assertThat(after.sortedHoles[0].greenCenter).isEqualTo(mine)
        assertThat(after.sortedTees.single().name).isEqualTo("Blue")
        assertThat(repo.features(id).count { it.type == FeatureType.GREEN }).isEqualTo(8) // replaced, not doubled
        db.close()
    }

    @Test fun savedFlagPositionsAreCorrectedButYourGreensStay() = runTest {
        val db = inMemoryDb()
        val repo = CourseRepository(db)
        val id = repo.saveImported(client.download("way", 100))
        val right = repo.details(id)!!.sortedHoles
        assertThat(repo.recenterGreens()).isEqualTo(0) // fresh downloads are already right

        fun HoleEntity.off() = copy(greenLat = greenLat!! + 0.00005)
        repo.updateHole(right[0].off()) // an old flag position
        repo.updateHole(right[1].off().copy(greenEdited = true)) // placed by the golfer
        repo.updateHole(right[3].off()) // no green outline mapped
        val backup = BackupRepository(db).export("test")

        assertThat(repo.recenterGreens()).isEqualTo(1)
        val after = repo.details(id)!!.sortedHoles
        assertThat(after[0]).isEqualTo(right[0])
        assertThat(after[1].greenCenter).isEqualTo(right[1].off().greenCenter)
        assertThat(after[3].greenCenter).isEqualTo(right[3].off().greenCenter)
        assertThat(repo.recenterGreens()).isEqualTo(0)

        // Restoring a backup made before the fix corrects it too.
        BackupRepository(db).apply(backup)
        val restored = repo.details(id)!!.sortedHoles
        assertThat(restored[0].greenCenter).isEqualTo(right[0].greenCenter)
        assertThat(restored[1].greenCenter).isEqualTo(right[1].off().greenCenter)
        db.close()
    }
}
