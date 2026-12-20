package app.parforall.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CourseEntity::class, HoleEntity::class, CourseFeatureEntity::class, TeeSetEntity::class,
        PlayerEntity::class, RoundEntity::class, RoundPlayerEntity::class, HoleScoreEntity::class,
        ClubEntity::class, ShotEntity::class,
    ],
    version = 2,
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

        /** 1 → 2: course_features.edited marks shapes the golfer traced. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE course_features ADD COLUMN edited INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2)

        fun create(context: Context): ParForAllDatabase =
            Room.databaseBuilder(context, ParForAllDatabase::class.java, NAME).addMigrations(*MIGRATIONS).build()
    }
}
