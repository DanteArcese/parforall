package app.parforall.data.imagery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import app.parforall.domain.imagery.ImagerySources
import app.parforall.domain.imagery.PhotoArea
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoDownloaderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dir = File(context.filesDir, "photos-test").also { it.deleteRecursively() }
    private val course = Bounds.centeredOn(LatLng(52.372, 4.556), 150.0) // a small patch in the Netherlands

    private fun jpeg(w: Int, h: Int, color: Int = Color.GREEN): ByteArray {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }

    private fun downloader(http: PhotoHttp) =
        PhotoDownloader(PhotoStore(dir), http, CoroutineScope(SupervisorJob() + Dispatchers.IO), retryDelaysMs = listOf(0, 0))

    private fun PhotoDownloader.awaitIdle(courseId: Long) = runBlocking {
        withTimeout(60_000) { while (jobs.value[courseId] is PhotoJob.Running || (jobs.value[courseId] == null && saved(courseId) == null && !failed(courseId))) delay(20) }
    }
    private fun PhotoDownloader.failed(courseId: Long) = jobs.value[courseId] is PhotoJob.Failed

    private fun tiles(file: File): List<Triple<Int, Int, Int>> =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT zoom_level, tile_column, tile_row FROM tiles", null).use { c ->
                buildList { while (c.moveToNext()) add(Triple(c.getInt(0), c.getInt(1), c.getInt(2))) }
            }
        }

    private fun tile(file: File, z: Int, x: Int, y: Int): Bitmap? =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=?", arrayOf("$z", "$x", "${(1 shl z) - 1 - y}"))
                .use { c -> if (c.moveToFirst()) c.getBlob(0).let { BitmapFactory.decodeByteArray(it, 0, it.size) } else null }
        }

    @Test fun copiesEveryTileOfATileServiceAndSkipsGaps() {
        val asked = mutableListOf<String>()
        val d = downloader { url -> synchronized(asked) { asked += url }; if (url.contains("/19/")) null else jpeg(256, 256) }
        d.start(1, ImagerySources.NETHERLANDS, course)
        d.awaitIdle(1)
        val saved = d.saved(1)!!
        assertThat(saved.sourceId).isEqualTo("nl-pdok")
        val plan = PhotoArea.plan(course, ImagerySources.NETHERLANDS)
        assertThat(asked).hasSize(plan.sumOf { it.count })
        assertThat(asked.all { it.startsWith("https://service.pdok.nl/") }).isTrue()
        // Zoom 19 had no photos (404): those are skipped, the rest are saved.
        assertThat(tiles(saved.file).map { it.first }.toSet()).containsExactlyElementsIn((15..18).toList())
        assertThat(d.changes.value).isEqualTo(1)
    }

    @Test fun naipIsExportedInPiecesCutIntoTilesAndShrunkForLowerZooms() {
        val exports = AtomicInteger()
        val d = downloader { url ->
            assertThat(url).startsWith(ImagerySources.NAIP_EXPORT_URL)
            exports.incrementAndGet()
            val (w, h) = Regex("size=(\\d+),(\\d+)").find(url)!!.destructured
            jpeg(w.toInt(), h.toInt(), Color.rgb(40, 160, 60))
        }
        val us = Bounds.centeredOn(LatLng(33.503, -82.0225), 150.0)
        d.start(2, ImagerySources.US, us)
        d.awaitIdle(2)
        val f = d.saved(2)!!.file
        val plan = PhotoArea.plan(us, ImagerySources.US)
        val saved = tiles(f)
        assertThat(saved.count { it.first == 19 }).isEqualTo(plan.last().count)
        assertThat(exports.get()).isEqualTo(app.parforall.domain.imagery.TileMath.blocks(plan.last(), PhotoDownloader.BLOCK).size)
        (15..18).forEach { z -> assertThat(saved.count { it.first == z }).isEqualTo(plan.first { it.z == z }.count) }

        // A zoom-15 tile is mostly outside the course: the photo sits in part of it, the rest is see-through.
        val r15 = plan.first()
        val t = tile(f, 15, r15.xs.first, r15.ys.first)!!
        val pixels = IntArray(256 * 256).also { t.getPixels(it, 0, 256, 0, 0, 256, 256) }
        assertThat(pixels.any { Color.alpha(it) == 0 }).isTrue()
        assertThat(pixels.any { Color.alpha(it) == 255 && Color.green(it) > 120 }).isTrue()
        // A full zoom-19 tile is the photo itself.
        val r19 = plan.last()
        assertThat(Color.green(tile(f, 19, r19.xs.first, r19.ys.first)!!.getPixel(128, 128))).isGreaterThan(120)
    }

    @Test fun retriesABusyServiceThenSucceeds() {
        val tries = java.util.concurrent.ConcurrentHashMap<String, AtomicInteger>()
        // Every tile fails twice (busy server), then arrives.
        val d = downloader { url -> if (tries.getOrPut(url) { AtomicInteger() }.incrementAndGet() < 3) throw IOException("HTTP 504") else jpeg(256, 256) }
        d.start(3, ImagerySources.FRANCE, Bounds.centeredOn(LatLng(48.754, 2.075), 60.0))
        d.awaitIdle(3)
        assertThat(d.saved(3)).isNotNull()
    }

    @Test fun aDeadServiceFailsWithoutLeavingHalfAFile() {
        val d = downloader { throw IOException("HTTP 504") }
        d.start(4, ImagerySources.SPAIN, Bounds.centeredOn(LatLng(36.295, -5.342), 60.0))
        d.awaitIdle(4)
        assertThat(d.jobs.value[4]).isEqualTo(PhotoJob.Failed(PhotoDownloader.FAILED))
        assertThat(d.saved(4)).isNull()
        assertThat(dir.listFiles().orEmpty().map { it.name }.filter { it.startsWith("course-4") }).isEmpty()
    }

    @Test fun japanIsLiveOnlyAndDeletingRemovesTheFile() {
        val d = downloader { jpeg(256, 256) }
        d.start(5, ImagerySources.JAPAN, Bounds.centeredOn(LatLng(35.695, 139.45), 60.0))
        assertThat(d.jobs.value).isEmpty()
        d.start(6, ImagerySources.AUSTRIA, Bounds.centeredOn(LatLng(47.412, 13.22), 60.0))
        d.awaitIdle(6)
        assertThat(d.saved(6)).isNotNull()
        d.delete(6)
        assertThat(d.saved(6)).isNull()
    }
}
