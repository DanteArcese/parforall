package app.parforall.data.imagery

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import java.io.File

/** What's saved for a course. */
data class SavedPhotos(val sourceId: String, val savedAt: Long, val bytes: Long, val file: File)

/**
 * Saved course photos, one MBTiles file per course in the app's private storage (never in
 * cloud backups: see data_extraction_rules.xml). osmdroid reads the files directly.
 */
class PhotoStore(private val dir: File) {
    fun file(courseId: Long) = File(dir, "course-$courseId.mbtiles")
    private fun partial(courseId: Long) = File(dir, "course-$courseId.mbtiles.part")

    fun saved(courseId: Long): SavedPhotos? {
        val f = file(courseId).takeIf { it.isFile } ?: return null
        return runCatching {
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val meta = db.rawQuery("SELECT name, value FROM metadata", null).use { c ->
                    buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
                }
                SavedPhotos(meta["source"] ?: "", meta["saved_at"]?.toLongOrNull() ?: 0, f.length(), f)
            }
        }.getOrNull()
    }

    fun delete(courseId: Long) {
        file(courseId).delete()
        partial(courseId).delete()
    }

    /** Writes into a partial file; [Writer.finish] puts it in place, so a half download is never used. */
    fun writer(courseId: Long, sourceId: String, credit: String, minZoom: Int, maxZoom: Int): Writer {
        dir.mkdirs()
        val part = partial(courseId).also { it.delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(part, null)
        db.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
        db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
        db.execSQL("CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)")
        mapOf(
            "name" to "course-$courseId", "format" to "jpg", "type" to "baselayer",
            "minzoom" to "$minZoom", "maxzoom" to "$maxZoom", "attribution" to credit,
            "source" to sourceId, "saved_at" to "${System.currentTimeMillis()}",
        ).forEach { (k, v) -> db.insert("metadata", null, ContentValues().apply { put("name", k); put("value", v) }) }
        return Writer(db, part, file(courseId))
    }

    class Writer internal constructor(private val db: SQLiteDatabase, private val part: File, private val target: File) {
        /** Stores a tile; [y] is XYZ numbering (top = 0), flipped to MBTiles rows. */
        @Synchronized fun put(z: Int, x: Int, y: Int, jpeg: ByteArray) {
            db.insertWithOnConflict("tiles", null, ContentValues().apply {
                put("zoom_level", z); put("tile_column", x); put("tile_row", (1 shl z) - 1 - y); put("tile_data", jpeg)
            }, SQLiteDatabase.CONFLICT_REPLACE)
        }

        @Synchronized fun get(z: Int, x: Int, y: Int): ByteArray? =
            db.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
                arrayOf("$z", "$x", "${(1 shl z) - 1 - y}"),
            ).use { c -> if (c.moveToFirst()) c.getBlob(0) else null }

        @Synchronized fun count(): Int = db.rawQuery("SELECT COUNT(*) FROM tiles", null).use { c -> c.moveToFirst(); c.getInt(0) }

        fun finish() {
            db.close()
            target.delete()
            if (!part.renameTo(target)) throw java.io.IOException("Couldn't save the photos")
        }

        fun abandon() {
            db.close()
            part.delete()
        }
    }
}
