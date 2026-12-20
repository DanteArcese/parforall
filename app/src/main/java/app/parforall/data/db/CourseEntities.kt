package app.parforall.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import kotlinx.serialization.Serializable
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.parforall.domain.geo.LatLng

enum class CourseSource { MANUAL, OSM }

@Serializable
@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val location: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val holeCount: Int = 18,
    val source: CourseSource = CourseSource.MANUAL,
    /** OpenStreetMap element type ("way" or "relation") and id, for courses downloaded from OSM. */
    val osmType: String? = null,
    val osmId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "holes",
    primaryKeys = ["courseId", "number"],
    foreignKeys = [ForeignKey(CourseEntity::class, ["id"], ["courseId"], onDelete = ForeignKey.CASCADE)],
)
data class HoleEntity(
    val courseId: Long,
    val number: Int,
    val par: Int = 4,
    val strokeIndex: Int = number,
    val greenLat: Double? = null,
    val greenLon: Double? = null,
    /** True when the golfer placed the green center themselves; re-downloads keep it. */
    val greenEdited: Boolean = false,
    val teeLat: Double? = null,
    val teeLon: Double? = null,
    val teeEdited: Boolean = false,
    val notes: String = "",
) {
    val greenCenter: LatLng? get() = if (greenLat != null && greenLon != null) LatLng(greenLat, greenLon) else null
    val tee: LatLng? get() = if (teeLat != null && teeLon != null) LatLng(teeLat, teeLon) else null
}

enum class FeatureType { HOLE_PATH, GREEN, TEE, FAIRWAY, BUNKER, WATER, LATERAL_WATER, ROUGH, OTHER }

@Serializable
@Entity(
    tableName = "course_features",
    foreignKeys = [ForeignKey(CourseEntity::class, ["id"], ["courseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("courseId")],
)
data class CourseFeatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    /** Hole the feature belongs to, or null when it isn't tied to one hole. */
    val holeNumber: Int? = null,
    val type: FeatureType = FeatureType.OTHER,
    val name: String = "",
    val points: List<LatLng>,
    val closed: Boolean,
    /** True for shapes the golfer traced themselves; re-downloading the course keeps them. */
    @ColumnInfo(defaultValue = "0") val edited: Boolean = false,
)

@Serializable
@Entity(
    tableName = "tee_sets",
    foreignKeys = [ForeignKey(CourseEntity::class, ["id"], ["courseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("courseId")],
)
data class TeeSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val name: String,
    /** ARGB color for the tee marker chip. */
    val color: Long = 0xFFFFFFFF,
    val courseRating: Double? = null,
    val slope: Int? = null,
    val frontRating: Double? = null,
    val frontSlope: Int? = null,
    val backRating: Double? = null,
    val backSlope: Int? = null,
    /** Hole lengths in yards, index 0 = hole 1; 0 = unknown. */
    val yardages: List<Int> = emptyList(),
    val sortOrder: Int = 0,
)
