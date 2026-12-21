package app.parforall.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Builds each old database version from its exported schema in app/schemas, migrates it, and
 * opens it with Room, which checks the result matches the current schema exactly.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun createVersion(name: String, version: Int, fill: (SupportSQLiteDatabase) -> Unit) {
        val schema = Json.parseToJsonElement(File("schemas/${ParForAllDatabase::class.java.name}/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        assertThat(schema.getValue("version").jsonPrimitive.int).isEqualTo(version)
        context.deleteDatabase(name)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    schema.getValue("entities").jsonArray.forEach { e ->
                        val o = e.jsonObject
                        val table = o.getValue("tableName").jsonPrimitive.content
                        db.execSQL(o.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                        o["indices"]?.jsonArray?.forEach { i ->
                            db.execSQL(i.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                        }
                    }
                    schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        FrameworkSQLiteOpenHelperFactory().create(config).let { h -> fill(h.writableDatabase); h.close() }
    }

    private fun open(name: String) = Room.databaseBuilder(context, ParForAllDatabase::class.java, name)
        .addMigrations(*ParForAllDatabase.MIGRATIONS).allowMainThreadQueries().build()

    @Test fun version1ShapesBecomeDownloadedShapes() {
        val name = "migration-1.db"
        createVersion(name, 1) { db ->
            db.execSQL("INSERT INTO courses (id, name, location, holeCount, source, createdAt, updatedAt) VALUES (1, 'Old Links', '', 9, 'OSM', 0, 0)")
            db.execSQL("INSERT INTO course_features (id, courseId, holeNumber, type, name, points, closed) VALUES (5, 1, 1, 'GREEN', '', '1.0,2.0;1.1,2.0;1.1,2.1', 1)")
        }
        val room = open(name)
        val f = runBlocking { room.courses().features(1) }.single()
        assertThat(f.type).isEqualTo(FeatureType.GREEN)
        assertThat(f.points).hasSize(3)
        assertThat(f.edited).isFalse()
        assertThat(room.openHelper.readableDatabase.version).isEqualTo(3)
        room.close()
    }

    @Test fun version2GainsEmptyPracticeTablesAndKeepsRounds() {
        val name = "migration-2.db"
        createVersion(name, 2) { db ->
            db.execSQL("INSERT INTO courses (id, name, location, holeCount, source, createdAt, updatedAt) VALUES (1, 'Old Links', '', 9, 'OSM', 0, 0)")
            db.execSQL("INSERT INTO course_features (id, courseId, holeNumber, type, name, points, closed, edited) VALUES (5, 1, 1, 'BUNKER', '', '1.0,2.0;1.1,2.0;1.1,2.1', 1, 1)")
        }
        val room = open(name)
        assertThat(runBlocking { room.courses().features(1) }.single().edited).isTrue()
        val practice = room.practice()
        val id = runBlocking { practice.insertSession(PracticeSessionEntity(startedAt = 100)) }
        runBlocking {
            practice.insertSet(PracticeSetEntity(sessionId = id, drillId = "short-putts", name = "Short putts", area = app.parforall.domain.practice.PracticeArea.PUTTING, distanceMeters = 0.91, attempts = 10, successes = 8))
        }
        assertThat(runBlocking { practice.allSessions() }.single().successes).isEqualTo(8)
        runBlocking { practice.deleteSession(id) }
        assertThat(runBlocking { practice.allSessions() }).isEmpty()
        assertThat(room.openHelper.readableDatabase.query("SELECT COUNT(*) FROM practice_sets").use { it.moveToFirst(); it.getInt(0) }).isEqualTo(0)
        room.close()
    }
}
