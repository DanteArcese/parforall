package app.parforall.data.repo

import androidx.room.withTransaction
import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.db.TeeSetEntity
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

    suspend fun delete(id: Long) = dao.deleteCourse(id)
}
