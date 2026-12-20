package app.parforall.data.db

import androidx.room.TypeConverter
import app.parforall.domain.geo.LatLng
import java.util.Locale

/** Compact text encodings for small lists stored in single columns. */
class Converters {
    @TypeConverter
    fun pointsToText(points: List<LatLng>): String =
        points.joinToString(";") { String.format(Locale.US, "%.7f,%.7f", it.lat, it.lon) }

    @TypeConverter
    fun textToPoints(text: String): List<LatLng> =
        if (text.isBlank()) emptyList() else text.split(';').mapNotNull { pair ->
            val parts = pair.split(',')
            val lat = parts.getOrNull(0)?.toDoubleOrNull()
            val lon = parts.getOrNull(1)?.toDoubleOrNull()
            if (lat != null && lon != null) LatLng(lat, lon) else null
        }

    @TypeConverter
    fun intsToText(values: List<Int>): String = values.joinToString(",")

    @TypeConverter
    fun textToInts(text: String): List<Int> =
        if (text.isBlank()) emptyList() else text.split(',').map { it.trim().toIntOrNull() ?: 0 }
}
