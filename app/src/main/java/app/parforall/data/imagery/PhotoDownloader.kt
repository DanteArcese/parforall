package app.parforall.data.imagery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import app.parforall.domain.imagery.Bounds
import app.parforall.domain.imagery.ImagerySource
import app.parforall.domain.imagery.OfflinePhotos
import app.parforall.domain.imagery.PhotoArea
import app.parforall.domain.imagery.TileMath
import app.parforall.domain.imagery.TileRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** State of saving one course's photos. */
sealed interface PhotoJob {
    data class Running(val done: Int, val total: Int) : PhotoJob
    data class Failed(val message: String) : PhotoJob
}

/**
 * Saves a course's aerial photos on the phone so the map is sharp and works without signal.
 * Tile services are copied tile by tile; USGS NAIP is exported in 1024-pixel pieces (the
 * service is slow) and cut into tiles, and its lower zooms are made by shrinking those.
 */
class PhotoDownloader(
    val store: PhotoStore,
    private val http: PhotoHttp,
    private val scope: CoroutineScope,
    private val retryDelaysMs: List<Long> = listOf(2_000, 5_000, 10_000),
) {
    private val _jobs = MutableStateFlow<Map<Long, PhotoJob>>(emptyMap())
    /** Downloads in progress or failed, by course id. */
    val jobs: StateFlow<Map<Long, PhotoJob>> = _jobs.asStateFlow()

    private val _changes = MutableStateFlow(0)
    /** Bumps whenever saved photos appear or are deleted. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private val running = ConcurrentHashMap<Long, Job>()

    fun saved(courseId: Long) = store.saved(courseId)

    fun start(courseId: Long, source: ImagerySource, area: Bounds) {
        if (source.offline == OfflinePhotos.NONE || running.containsKey(courseId)) return
        val plan = PhotoArea.plan(area, source)
        running[courseId] = scope.launch(Dispatchers.IO) {
            val w = store.writer(courseId, source.id, source.credit, plan.first().z, plan.last().z)
            try {
                when (source.offline) {
                    OfflinePhotos.TILES -> copyTiles(courseId, source, plan, w)
                    OfflinePhotos.NAIP_EXPORT -> exportNaip(courseId, plan, w)
                    OfflinePhotos.NONE -> Unit
                }
                if (w.count() == 0) throw IOException("No photos here")
                w.finish()
                _jobs.update { it - courseId }
                _changes.update { it + 1 }
            } catch (e: CancellationException) {
                w.abandon()
                _jobs.update { it - courseId }
                throw e
            } catch (e: Exception) {
                w.abandon()
                _jobs.update { it + (courseId to PhotoJob.Failed(FAILED)) }
            } finally {
                running.remove(courseId)
            }
        }
    }

    fun cancel(courseId: Long) {
        running.remove(courseId)?.cancel()
        _jobs.update { it - courseId }
    }

    fun delete(courseId: Long) {
        cancel(courseId)
        store.delete(courseId)
        _changes.update { it + 1 }
    }

    private fun progress(courseId: Long, done: Int, total: Int) =
        _jobs.update { it + (courseId to PhotoJob.Running(done, total)) }

    private suspend fun fetch(url: String): ByteArray? {
        for (wait in retryDelaysMs + -1L) {
            try {
                return http.get(url)
            } catch (e: IOException) {
                if (wait < 0) throw e
                delay(wait)
            }
        }
        return null
    }

    private suspend fun copyTiles(courseId: Long, source: ImagerySource, plan: List<TileRange>, w: PhotoStore.Writer) = coroutineScope {
        val tiles = plan.flatMap { it.tiles() }
        val done = AtomicInteger()
        val gate = Semaphore(4)
        progress(courseId, 0, tiles.size)
        tiles.map { (z, x, y) ->
            async {
                gate.withPermit {
                    fetch(source.tile(z, x, y))?.let { w.put(z, x, y, it) }
                    progress(courseId, done.incrementAndGet(), tiles.size)
                }
            }
        }.awaitAll()
    }

    private suspend fun exportNaip(courseId: Long, plan: List<TileRange>, w: PhotoStore.Writer) = coroutineScope {
        val top = plan.last()
        val blocks = TileMath.blocks(top, BLOCK)
        val lower = plan.dropLast(1).reversed() // 18, 17, … made from the zoom above
        val total = blocks.size + lower.sumOf { it.count }
        val done = AtomicInteger()
        val gate = Semaphore(2)
        progress(courseId, 0, total)
        blocks.map { block ->
            async {
                gate.withPermit {
                    fetch(TileMath.naipExportUrl(block))?.let { cut(block, it, w) }
                    progress(courseId, done.incrementAndGet(), total)
                }
            }
        }.awaitAll()
        for (range in lower) {
            for ((z, x, y) in range.tiles()) {
                shrink(z, x, y, w)?.let { w.put(z, x, y, it) }
                progress(courseId, done.incrementAndGet(), total)
            }
        }
    }

    private fun cut(block: TileRange, image: ByteArray, w: PhotoStore.Writer) {
        val big = BitmapFactory.decodeByteArray(image, 0, image.size) ?: throw IOException("Unreadable photo")
        try {
            for ((z, x, y) in block.tiles()) {
                val px = (x - block.xs.first) * 256
                val py = (y - block.ys.first) * 256
                if (px + 256 > big.width || py + 256 > big.height) continue
                val tile = Bitmap.createBitmap(big, px, py, 256, 256)
                w.put(z, x, y, encode(tile, Bitmap.CompressFormat.JPEG))
                tile.recycle()
            }
        } finally {
            big.recycle()
        }
    }

    /** A tile made from its four children; see-through where a child is missing. */
    private fun shrink(z: Int, x: Int, y: Int, w: PhotoStore.Writer): ByteArray? {
        val children = listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)
            .map { (dx, dy) -> Triple(dx, dy, w.get(z + 1, 2 * x + dx, 2 * y + dy)) }
        if (children.all { it.third == null }) return null
        val out = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        children.forEach { (dx, dy, bytes) ->
            val b = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } ?: return@forEach
            canvas.drawBitmap(b, null, android.graphics.Rect(dx * 128, dy * 128, dx * 128 + 128, dy * 128 + 128), paint)
            b.recycle()
        }
        val whole = children.all { it.third != null }
        return encode(out, if (whole) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG).also { out.recycle() }
    }

    private fun encode(b: Bitmap, format: Bitmap.CompressFormat): ByteArray =
        ByteArrayOutputStream().also { b.compress(format, 85, it) }.toByteArray()

    companion object {
        /** NAIP export piece: 4 × 4 tiles, 1024 pixels; bigger pieces time out more often. */
        const val BLOCK = 4
        const val FAILED = "The photo service isn't answering right now. Try again later."
    }
}
