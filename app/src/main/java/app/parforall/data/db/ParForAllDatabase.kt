package app.parforall.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        CourseEntity::class, HoleEntity::class, CourseFeatureEntity::class, TeeSetEntity::class,
        PlayerEntity::class, RoundEntity::class, RoundPlayerEntity::class, HoleScoreEntity::class,
        ClubEntity::class, ShotEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ParForAllDatabase : RoomDatabase() {
    abstract fun courses(): CourseDao
    abstract fun rounds(): RoundDao
    abstract fun players(): PlayerDao
    abstract fun clubs(): ClubDao

    companion object {
        const val NAME = "parforall.db"

        fun create(context: Context): ParForAllDatabase =
            Room.databaseBuilder(context, ParForAllDatabase::class.java, NAME).build()
    }
}
