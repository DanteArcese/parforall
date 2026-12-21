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
        ClubEntity::class, ShotEntity::class, PracticeSessionEntity::class, PracticeSetEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ParForAllDatabase : RoomDatabase() {
    abstract fun courses(): CourseDao
    abstract fun rounds(): RoundDao
    abstract fun players(): PlayerDao
    abstract fun clubs(): ClubDao
    abstract fun practice(): PracticeDao

    companion object {
        const val NAME = "parforall.db"

        /** 1 → 2: course_features.edited marks shapes the golfer traced. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE course_features ADD COLUMN edited INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 2 → 3: practice sessions and their drill sets. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `practice_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`startedAt` INTEGER NOT NULL, `finishedAt` INTEGER, `note` TEXT NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `practice_sets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sessionId` INTEGER NOT NULL, `drillId` TEXT NOT NULL, `name` TEXT NOT NULL, `area` TEXT NOT NULL, " +
                        "`distanceMeters` REAL, `clubName` TEXT NOT NULL, `attempts` INTEGER NOT NULL, `successes` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, FOREIGN KEY(`sessionId`) REFERENCES `practice_sessions`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_practice_sets_sessionId` ON `practice_sets` (`sessionId`)")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        fun create(context: Context): ParForAllDatabase =
            Room.databaseBuilder(context, ParForAllDatabase::class.java, NAME).addMigrations(*MIGRATIONS).build()
    }
}
