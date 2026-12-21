package app.parforall.feature

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import app.parforall.feature.map.CoursePhotoTarget
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZzCourseProbe {
    @Test fun probe() = runBlocking {
        if (System.getenv("PROBE") == null) return@runBlocking
        val c = testContainer()
        for (q in listOf("Chemawa North Attleboro", "Stone E Lea Attleboro")) {
            val hits = c.osm.searchByName(q)
            println("PROBE search '$q': ${hits.map { "${it.osmType}/${it.osmId} ${it.name} @${it.position}" }}")
            val hit = hits.firstOrNull() ?: continue
            val id = c.courses.saveImported(c.osm.download(hit.osmType, hit.osmId))
            val d = c.courses.details(id)!!
            val f = c.courses.features(id)
            val t = CoursePhotoTarget.of(d, f)!!
            val pts = f.flatMap { it.points } + d.holes.flatMap { listOfNotNull(it.tee, it.greenCenter) }
            val all = Bounds.around(pts, 0.0)!!
            fun inside(p: LatLng, b: Bounds) = p.lat in b.south..b.north && p.lon in b.west..b.east
            println("PROBE ${d.course.name} center=${d.course.latitude},${d.course.longitude} holes=${d.holes.size} features=${f.size}")
            println("PROBE   all points box ${"%.0f".format(all.widthMeters)} x ${"%.0f".format(all.heightMeters)} m; photo area ${"%.0f".format(t.area.widthMeters)} x ${"%.0f".format(t.area.heightMeters)} m est ${t.estimateBytes}")
            d.sortedHoles.forEach { h ->
                val g = h.greenCenter; val tee = h.tee
                println("PROBE   hole ${h.number}: tee in=${tee?.let { inside(it, t.area) }} green in=${g?.let { inside(it, t.area) }}")
            }
            val far = f.filter { ft -> ft.points.any { !inside(it, Bounds.around(d.holes.flatMap { h -> listOfNotNull(h.tee, h.greenCenter) }, 500.0)!!) } }
            far.take(5).forEach { println("PROBE   far feature ${it.type} hole=${it.holeNumber} n=${it.points.size} first=${it.points.first()}") }
        }
    }
}
