package app.parforall.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.imagery.PhotoDownloader
import app.parforall.data.imagery.PhotoJob
import app.parforall.data.imagery.SavedPhotos
import app.parforall.domain.geo.LatLng
import app.parforall.domain.imagery.Bounds
import app.parforall.domain.imagery.ImagerySource
import app.parforall.domain.imagery.ImagerySources
import app.parforall.domain.imagery.OfflinePhotos
import app.parforall.domain.imagery.PhotoArea
import app.parforall.ui.LocalAppContainer
import java.text.DateFormat
import java.util.Date

/** Where a course is and what photo source and area apply to it. */
data class CoursePhotoTarget(val courseId: Long, val source: ImagerySource, val area: Bounds) {
    val estimateBytes: Long get() = PhotoArea.estimateBytes(PhotoArea.plan(area, source))

    companion object {
        fun of(courseId: Long, center: LatLng?, points: List<LatLng>): CoursePhotoTarget? {
            val where = center ?: points.firstOrNull() ?: return null
            val source = ImagerySources.forLocation(where) ?: return null
            val area = PhotoArea.forCourse(points, center) ?: return null
            return CoursePhotoTarget(courseId, source, area)
        }

        fun of(d: CourseDetails, features: List<CourseFeatureEntity>): CoursePhotoTarget? {
            val center = d.course.latitude?.let { lat -> d.course.longitude?.let { LatLng(lat, it) } }
            val points = features.flatMap { it.points } + d.holes.flatMap { listOfNotNull(it.tee, it.greenCenter) }
            return of(d.course.id, center, points)
        }
    }
}

/** Saved photos for [courseId], refreshed when downloads finish or are deleted. */
@Composable
fun rememberSavedPhotos(courseId: Long?): SavedPhotos? {
    val photos = LocalAppContainer.current.photos
    val changes by photos.changes.collectAsStateWithLifecycle()
    return remember(courseId, changes) { courseId?.let { photos.saved(it) } }
}

fun megabytes(bytes: Long): String = if (bytes < 1_000_000) "under 1 MB" else "${(bytes + 500_000) / 1_000_000} MB"

/** Satellite photos for a course: save them for sharp, offline maps, or see progress. */
@Composable
fun CoursePhotosCard(d: CourseDetails) {
    val container = LocalAppContainer.current
    val features by remember(d.course.id) { container.courses.observeFeatures(d.course.id) }.collectAsStateWithLifecycle(emptyList())
    val target = CoursePhotoTarget.of(d, features) ?: return
    val photos = container.photos
    val job = photos.jobs.collectAsStateWithLifecycle().value[d.course.id]
    val saved = rememberSavedPhotos(d.course.id)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Satellite photos", style = MaterialTheme.typography.titleMedium)
            PhotoStatus(target, job, saved, photos)
            Text(target.source.credit, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PhotoStatus(target: CoursePhotoTarget, job: PhotoJob?, saved: SavedPhotos?, photos: PhotoDownloader) {
    val id = target.courseId
    when {
        target.source.offline == OfflinePhotos.NONE ->
            Text("Photos from ${target.source.name} show on the map while you have signal. They can't be saved on the phone.")
        job is PhotoJob.Running -> {
            Text("Saving photos… ${job.done} of ${job.total}")
            LinearProgressIndicator(progress = { if (job.total == 0) 0f else job.done.toFloat() / job.total }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { photos.cancel(id) }) { Text("Stop") }
        }
        job is PhotoJob.Failed -> {
            Text(job.message, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = { photos.start(id, target.source, target.area) }) { Text("Try again") }
        }
        saved != null -> {
            val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(saved.savedAt))
            Text("Saved on this phone (${megabytes(saved.bytes)}, $date). The map uses them even without signal.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { photos.start(id, target.source, target.area) }) { Text("Update photos") }
                TextButton(onClick = { photos.delete(id) }) { Text("Delete photos") }
            }
        }
        else -> {
            Text(
                "Save sharp aerial photos from ${target.source.name} for this course. The satellite map gets much clearer " +
                    "and works without signal. About ${megabytes(target.estimateBytes)}; best on Wi-Fi.",
            )
            OutlinedButton(onClick = { photos.start(id, target.source, target.area) }) { Text("Save photos") }
        }
    }
}

