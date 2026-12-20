package app.parforall.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY name COLLATE NOCASE")
    fun observeCourses(): Flow<List<CourseEntity>>

    @Transaction
    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeDetails(id: Long): Flow<CourseDetails?>

    @Transaction
    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun details(id: Long): CourseDetails?

    @Query("SELECT * FROM courses ORDER BY id")
    suspend fun allCourses(): List<CourseEntity>

    @Query("SELECT * FROM holes")
    fun observeAllHoles(): Flow<List<HoleEntity>>

    @Query("SELECT * FROM courses WHERE osmType = :type AND osmId = :osmId LIMIT 1")
    suspend fun findByOsm(type: String, osmId: Long): CourseEntity?

    @Insert
    suspend fun insertCourse(course: CourseEntity): Long

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun deleteCourse(id: Long)

    @Upsert
    suspend fun upsertHoles(holes: List<HoleEntity>)

    @Upsert
    suspend fun upsertHole(hole: HoleEntity)

    @Query("DELETE FROM holes WHERE courseId = :courseId AND number > :maxNumber")
    suspend fun deleteHolesAfter(courseId: Long, maxNumber: Int)

    @Query("SELECT * FROM tee_sets WHERE courseId = :courseId ORDER BY sortOrder, id")
    suspend fun tees(courseId: Long): List<TeeSetEntity>

    @Upsert
    suspend fun upsertTee(tee: TeeSetEntity): Long

    @Query("DELETE FROM tee_sets WHERE courseId = :courseId AND id NOT IN (:keepIds)")
    suspend fun deleteTeesExcept(courseId: Long, keepIds: List<Long>)

    @Query("SELECT * FROM course_features WHERE courseId = :courseId")
    suspend fun features(courseId: Long): List<CourseFeatureEntity>

    @Query("SELECT * FROM course_features WHERE courseId = :courseId")
    fun observeFeatures(courseId: Long): Flow<List<CourseFeatureEntity>>

    @Query("DELETE FROM course_features WHERE courseId = :courseId")
    suspend fun deleteFeatures(courseId: Long)

    /** Removes downloaded shapes, keeping the ones the golfer traced. */
    @Query("DELETE FROM course_features WHERE courseId = :courseId AND edited = 0")
    suspend fun deleteImportedFeatures(courseId: Long)

    @Query("DELETE FROM course_features WHERE id = :id")
    suspend fun deleteFeature(id: Long)

    @Insert
    suspend fun insertFeatures(features: List<CourseFeatureEntity>): List<Long>
}
