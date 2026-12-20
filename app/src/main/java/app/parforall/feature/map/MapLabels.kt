package app.parforall.feature.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.util.TypedValue
import androidx.core.graphics.createBitmap
import app.parforall.domain.geo.LatLng
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Text drawn on the map at [at], one line per entry, always upright. */
data class MapLabel(
    val at: LatLng,
    val lines: List<String>,
    val kind: Kind = Kind.HAZARD,
    /** 0 = the label starts at [at], 0.5 = centered on it, 1 = it ends there. */
    val anchorX: Float = 0.5f,
) {
    enum class Kind { HAZARD, RING, DISTANCE, GREEN_DISTANCE }
}

internal fun labelMarker(map: MapView, label: MapLabel, palette: MapPalette): Marker = Marker(map).apply {
    position = GeoPoint(label.at.lat, label.at.lon)
    setAnchor(label.anchorX, Marker.ANCHOR_CENTER)
    icon = BitmapDrawable(map.context.resources, labelBitmap(label, styleFor(label.kind, palette), TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, map.context.resources.displayMetrics)))
    infoWindow = null
    setOnMarkerClickListener { _, _ -> false }
}

private fun styleFor(kind: MapLabel.Kind, p: MapPalette) = when (kind) {
    MapLabel.Kind.HAZARD -> p.hazardLabel
    MapLabel.Kind.RING -> p.ringLabel
    MapLabel.Kind.DISTANCE -> p.distanceLabel
    MapLabel.Kind.GREEN_DISTANCE -> p.greenDistanceLabel
}

private fun labelBitmap(label: MapLabel, style: LabelStyle, scale: Float): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.text
        textSize = style.sizeSp * scale
        typeface = Typeface.create(if (style.mono) Typeface.MONOSPACE else Typeface.DEFAULT, Typeface.BOLD)
    }
    val pad = 4 * scale
    val lineHeight = paint.fontMetrics.let { it.descent - it.ascent }
    val width = (label.lines.maxOf { paint.measureText(it) } + 2 * pad).toInt().coerceAtLeast(1)
    val height = (lineHeight * label.lines.size + 2 * pad).toInt().coerceAtLeast(1)
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val box = RectF(0.5f, 0.5f, width - 0.5f, height - 0.5f)
    val radius = minOf(height / 2f, 8 * scale)
    canvas.drawRoundRect(box, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.background })
    if (style.border ushr 24 != 0) {
        canvas.drawRoundRect(box, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.border; this.style = Paint.Style.STROKE; strokeWidth = 1 * scale
        })
    }
    label.lines.forEachIndexed { i, line ->
        canvas.drawText(line, pad, pad - paint.fontMetrics.ascent + i * lineHeight, paint)
    }
    return bitmap
}
