package app.parforall.feature.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.createBitmap
import app.parforall.domain.geo.LatLng
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Text drawn on the map at [at], one line per entry, always upright. */
data class MapLabel(
    val at: LatLng,
    val lines: List<String>,
    val kind: Kind = Kind.INFO,
    /** 0 = the label starts at [at], 0.5 = centered on it, 1 = it ends there. */
    val anchorX: Float = 0.5f,
) {
    enum class Kind { INFO, HAZARD, RING }
}

internal fun labelMarker(map: MapView, label: MapLabel): Marker = Marker(map).apply {
    position = GeoPoint(label.at.lat, label.at.lon)
    setAnchor(label.anchorX, Marker.ANCHOR_CENTER)
    icon = BitmapDrawable(map.context.resources, labelBitmap(label, map.context.resources.displayMetrics.density))
    infoWindow = null
    setOnMarkerClickListener { _, _ -> false }
}

private fun labelBitmap(label: MapLabel, density: Float): Bitmap {
    val textSize = (if (label.kind == MapLabel.Kind.RING) 11f else 12f) * density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        this.textSize = textSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pad = 4 * density
    val lineHeight = paint.fontMetrics.let { it.descent - it.ascent }
    val width = (label.lines.maxOf { paint.measureText(it) } + 2 * pad).toInt().coerceAtLeast(1)
    val height = (lineHeight * label.lines.size + 2 * pad).toInt().coerceAtLeast(1)
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = when (label.kind) {
            MapLabel.Kind.HAZARD -> android.graphics.Color.argb(200, 40, 40, 40)
            MapLabel.Kind.RING -> android.graphics.Color.argb(150, 0, 0, 0)
            MapLabel.Kind.INFO -> android.graphics.Color.argb(210, 0, 60, 20)
        }
    }
    canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 4 * density, 4 * density, bg)
    label.lines.forEachIndexed { i, line ->
        canvas.drawText(line, pad, pad - paint.fontMetrics.ascent + i * lineHeight, paint)
    }
    return bitmap
}
