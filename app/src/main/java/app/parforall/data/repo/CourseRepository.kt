package app.parforall.data.repo

import androidx.room.withTransaction
import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseSource
import app.parforall.data.db.FeatureType
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.db.TeeSetEntity
import app.parforall.domain.course.TeeColors
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.osm.ImportMerge
import app.parforall.domain.osm.ImportedCourse
import app.parforall.domain.osm.OsmFeatureKind
import app.parforall.domain.osm.SavedHole
import kotlinx.coroutines.flow.Flow

class CourseRepository(private val db: ParForAllDatabase) {
    private val dao = db.courses()

    fun observeCourses(): Flow<List<CourseEntity>> = dao.observeCourses()
    fun observeDetails(id: Long): Flow<CourseDetails?> = dao.observeDetails(id)
    suspend fun details(id: Long): CourseDetails? = dao.details(id)
    fun observeFeatures(courseId: Long): Flow<List<CourseFeatureEntity>> = dao.observeFeatures(courseId)
    suspend fun features(courseId: Long): List<CourseFeatureEntity> = dao.features(courseId)
    suspend fun findByOsm(type: String, id: Long): CourseEntity? = dao.findByOsm(type, id)

    /**
     * Inserts or updates a course with its holes and tee sets in one transaction. Holes past
     * the course's hole count and tee sets not in [tees] are removed. Returns the course id.
     */
    suspend fun save(course: CourseEntity, holes: List<HoleEntity>, tees: List<TeeSetEntity>): Long =
        db.withTransaction {
            val now = System.currentTimeMillis()
            val id = if (course.id == 0L) {
                dao.insertCourse(course.copy(createdAt = now, updatedAt = now))
            } else {
                dao.updateCourse(course.copy(updatedAt = now))
                course.id
            }
            dao.upsertHoles(holes.filter { it.number <= course.holeCount }.map { it.copy(courseId = id) })
            dao.deleteHolesAfter(id, course.holeCount)
            val keep = tees.mapIndexed { i, tee ->
                val saved = tee.copy(courseId = id, sortOrder = i)
                val newId = dao.upsertTee(saved)
                if (saved.id != 0L) saved.id else newId
            }
            dao.deleteTeesExcept(id, keep)
            id
        }

    suspend fun replaceFeatures(courseId: Long, features: List<CourseFeatureEntity>) = db.withTransaction {
        dao.deleteFeatures(courseId)
        dao.insertFeatures(features.map { it.copy(id = 0, courseId = courseId) })
    }

    suspend fun updateHole(hole: HoleEntity) = dao.upsertHole(hole)

    /** Saves a shape you traced on the hole map, marked as yours so re-downloads keep it. */
    suspend fun addTracedFeature(courseId: Long, hole: Int, type: FeatureType, points: List<LatLng>): Long =
        dao.insertFeatures(listOf(CourseFeatureEntity(courseId = courseId, holeNumber = hole, type = type, points = points, closed = true, edited = true))).first()

    /** Deletes a shape you traced. Downloaded shapes aren't deleted here. */
    suspend fun deleteTracedFeature(feature: CourseFeatureEntity) {
        if (feature.edited) dao.deleteFeature(feature.id)
    }

    fun observeAllHoles(): Flow<List<HoleEntity>> = dao.observeAllHoles()

    /**
     * Saves a green center or tee position you placed yourself. It is marked as yours, so
     * re-downloading the course keeps it. The course gets a location if it had none.
     */
    suspend fun setHolePosition(courseId: Long, number: Int, green: LatLng? = null, tee: LatLng? = null) = db.withTransaction {
        val d = dao.details(courseId) ?: return@withTransaction
        val hole = d.holes.firstOrNull { it.number == number } ?: HoleEntity(courseId = courseId, number = number)
        dao.upsertHole(
            hole.copy(
                greenLat = green?.lat ?: hole.greenLat, greenLon = green?.lon ?: hole.greenLon,
                greenEdited = hole.greenEdited || green != null,
                teeLat = tee?.lat ?: hole.teeLat, teeLon = tee?.lon ?: hole.teeLon,
                teeEdited = hole.teeEdited || tee != null,
            ),
        )
        val where = green ?: tee
        if (d.course.latitude == null && where != null) {
            dao.updateCourse(d.course.copy(latitude = where.lat, longitude = where.lon, updatedAt = System.currentTimeMillis()))
        }
    }

    /** Corrects green centers that an earlier version took from a mapped flag. */
    suspend fun recenterGreens(): Int = db.withTransaction { dao.recenterGreens() }

    suspend fun delete(id: Long) = dao.deleteCourse(id)

    /** Saves a downloaded course, or updates the existing copy keeping your edits and tees. */
    suspend fun saveImported(imported: ImportedCourse): Long = db.withTransaction {
        val existing = dao.findByOsm(imported.osmType, imported.osmId)?.let { dao.details(it.id) }
        val merged = ImportMerge.merge(existing?.holes?.map { it.toSaved() }.orEmpty(), imported)
        val course = (existing?.course ?: CourseEntity(
            name = imported.name, location = imported.location, source = CourseSource.OSM,
            osmType = imported.osmType, osmId = imported.osmId,
        )).copy(
            holeCount = imported.holeCount,
            latitude = imported.center?.lat ?: existing?.course?.latitude,
            longitude = imported.center?.lon ?: existing?.course?.longitude,
        )
        val oldHoles = existing?.holes?.associateBy { it.number }.orEmpty()
        val holes = merged.map { m ->
            (oldHoles[m.number] ?: HoleEntity(courseId = course.id, number = m.number)).copy(
                par = m.par, strokeIndex = m.strokeIndex,
                greenLat = m.green?.lat, greenLon = m.green?.lon, greenEdited = m.greenEdited,
                teeLat = m.tee?.lat, teeLon = m.tee?.lon, teeEdited = m.teeEdited,
            )
        }
        val tees = existing?.sortedTees ?: listOf(
            TeeSetEntity(
                courseId = 0, name = "Map", color = TeeColors.WHITE,
                yardages = imported.holes.map { h -> h.lengthMeters?.let { Math.round(it * Geo.YARDS_PER_METER).toInt() } ?: 0 },
            ),
        )
        val id = save(course, holes, tees)
        dao.deleteImportedFeatures(id) // shapes you traced stay
        dao.insertFeatures(imported.features.map { f ->
            CourseFeatureEntity(courseId = id, holeNumber = f.holeNumber, type = f.kind.toType(), points = f.points, closed = f.closed)
        })
        id
    }

    /** What re-downloading [imported] would change, for the preview. Empty list for new courses. */
    suspend fun importChanges(imported: ImportedCourse, yards: Boolean): List<String>? {
        val existing = dao.findByOsm(imported.osmType, imported.osmId)?.let { dao.details(it.id) } ?: return null
        val saved = existing.holes.map { it.toSaved() }
        return ImportMerge.changes(saved, ImportMerge.merge(saved, imported), yards)
    }

    private fun HoleEntity.toSaved() = SavedHole(number, par, strokeIndex, greenCenter, greenEdited, tee, teeEdited)

    private fun OsmFeatureKind.toType(): FeatureType = when (this) {
        OsmFeatureKind.HOLE_PATH -> FeatureType.HOLE_PATH
        OsmFeatureKind.GREEN -> FeatureType.GREEN
        OsmFeatureKind.TEE -> FeatureType.TEE
        OsmFeatureKind.FAIRWAY -> FeatureType.FAIRWAY
        OsmFeatureKind.BUNKER -> FeatureType.BUNKER
        OsmFeatureKind.WATER -> FeatureType.WATER
        OsmFeatureKind.LATERAL_WATER -> FeatureType.LATERAL_WATER
        OsmFeatureKind.ROUGH -> FeatureType.ROUGH
    }
}
