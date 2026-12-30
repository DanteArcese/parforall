package app.parforall.data.repo

import app.parforall.data.db.CourseDao
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.Geo

/**
 * Early versions saved a mapped flag's position as the green center, but flags move. This puts
 * the center of downloaded greens back in the middle of their outline. Greens you placed or
 * traced yourself, and greens without a downloaded outline, are left alone. Safe to run again:
 * it only writes holes that are off. Returns how many it corrected.
 */
internal suspend fun CourseDao.recenterGreens(): Int = allCourses().sumOf { course ->
    val outlines = features(course.id)
        .filter { it.type == FeatureType.GREEN && !it.edited && it.points.size >= 3 }
        .associateBy { it.holeNumber }
    val corrected = details(course.id)?.holes.orEmpty().mapNotNull { hole ->
        val saved = hole.greenCenter ?: return@mapNotNull null
        val middle = outlines[hole.number]?.let { Geo.centroid(it.points) } ?: return@mapNotNull null
        if (hole.greenEdited || Geo.distance(saved, middle) < SAME_SPOT_M) null
        else hole.copy(greenLat = middle.lat, greenLon = middle.lon)
    }
    if (corrected.isNotEmpty()) upsertHoles(corrected)
    corrected.size
}

private const val SAME_SPOT_M = 0.1
