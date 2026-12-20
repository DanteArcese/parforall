package app.parforall.feature.map

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.Rings
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Paints the course in one [MapPalette]: background, shapes with their textures, green contours
 * and the hole's center line. Textures are anchored to a point on the ground and turned across
 * the hole, so they stay put while the map pans and mowing stripes run across the fairway.
 */
class CourseArt(
    private val features: List<CourseFeatureEntity>,
    private val palette: MapPalette,
    private val density: Float,
    /** Two points along the hole (tee, green); textures are turned to run across it. */
    private val along: Pair<LatLng, LatLng>?,
) : Overlay() {
    private val anchor: GeoPoint? = (along?.first ?: features.firstOrNull()?.points?.firstOrNull())?.let { GeoPoint(it.lat, it.lon) }
    private val tiles = HashMap<Pair<Texture, Int>, Bitmap>()
    private val pt = Point()
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val texturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val matrix = Matrix()

    override fun draw(c: Canvas, projection: Projection) {
        if (!isEnabled) return
        val anchorPx = anchor?.let { projection.toPixels(it, Point()) } ?: Point(0, 0)
        val angle = along?.let { (a, b) ->
            val pa = projection.toPixels(GeoPoint(a.lat, a.lon), Point())
            val pb = projection.toPixels(GeoPoint(b.lat, b.lon), Point())
            Math.toDegrees(atan2((pb.y - pa.y).toDouble(), (pb.x - pa.x).toDouble())).toFloat() + 90f
        } ?: 0f
        val pxPerMeter = anchor?.let { a ->
            val p0 = projection.toPixels(a, Point())
            val east = Rings.destination(LatLng(a.latitude, a.longitude), 90.0, 100.0)
            val p1 = projection.toPixels(GeoPoint(east.lat, east.lon), Point())
            (hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble()) / 100.0).toFloat()
        } ?: 1f

        palette.background?.let { bg ->
            c.drawColor(bg)
            palette.backgroundTexture?.let { t ->
                shade(texturePaint, t, palette.backgroundTextureColor, anchorPx, angle, pxPerMeter)
                c.drawPaint(texturePaint)
            }
        }
        for (f in features.sortedBy { it.type.drawOrder() }) {
            if (f.points.size < 2) continue
            if (f.type == FeatureType.HOLE_PATH || !f.closed) {
                line(c, projection, f.points, palette.holePath)
                continue
            }
            val s = palette.shapes[f.type] ?: continue
            buildPath(projection, f.points, close = true)
            if (s.glow && s.strokeWidth > 0) {
                stroke.pathEffect = null
                stroke.color = s.stroke
                stroke.alpha = 50
                stroke.strokeWidth = s.strokeWidth * 4 * density
                c.drawPath(path, stroke)
            }
            if (s.fill ushr 24 != 0) {
                fill.color = s.fill
                c.drawPath(path, fill)
            }
            s.texture?.let { t ->
                shade(texturePaint, t, s.textureColor, anchorPx, angle, pxPerMeter)
                c.drawPath(path, texturePaint)
            }
            if (s.contours > 0) contours(c, projection, f.points, s)
            if (s.strokeWidth > 0 && s.stroke ushr 24 != 0) {
                stroke.color = s.stroke
                stroke.strokeWidth = s.strokeWidth * density
                stroke.pathEffect = if (s.dashed) DashPathEffect(floatArrayOf(4 * density, 3 * density), 0f) else null
                buildPath(projection, f.points, close = true)
                c.drawPath(path, stroke)
            }
        }
    }

    private fun buildPath(projection: Projection, points: List<LatLng>, close: Boolean) {
        path.reset()
        points.forEachIndexed { i, p ->
            projection.toPixels(GeoPoint(p.lat, p.lon), pt)
            if (i == 0) path.moveTo(pt.x.toFloat(), pt.y.toFloat()) else path.lineTo(pt.x.toFloat(), pt.y.toFloat())
        }
        if (close) path.close()
    }

    private fun line(c: Canvas, projection: Projection, points: List<LatLng>, style: LineStyle) {
        buildPath(projection, points, close = false)
        stroke.color = style.color
        stroke.strokeWidth = style.width * density
        stroke.pathEffect = if (style.dashed) DashPathEffect(floatArrayOf(6 * density, 5 * density), 0f) else null
        c.drawPath(path, stroke)
    }

    /** Smaller copies of the outline toward its middle, like contour lines on a yardage book green. */
    private fun contours(c: Canvas, projection: Projection, points: List<LatLng>, s: ShapeStyle) {
        val px = points.map { projection.toPixels(GeoPoint(it.lat, it.lon), Point()) }
        val cx = px.map { it.x }.average().toFloat()
        val cy = px.map { it.y }.average().toFloat()
        stroke.pathEffect = null
        stroke.color = s.stroke
        stroke.alpha = 90
        stroke.strokeWidth = 0.7f * density
        for (i in 1..s.contours) {
            val k = 1f - i * 0.8f / (s.contours + 0.5f)
            path.reset()
            px.forEachIndexed { j, p ->
                val x = cx + (p.x - cx) * k
                val y = cy + (p.y - cy) * k
                if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            c.drawPath(path, stroke)
        }
    }

    private fun shade(paint: Paint, t: Texture, color: Int, anchorPx: Point, angle: Float, pxPerMeter: Float) {
        val tile = tiles.getOrPut(t to color) { tileFor(t, color) }
        paint.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also { sh ->
            matrix.reset()
            // Mowing stripes have a size on the ground; the others keep their size on screen.
            val bandMeters = when (t) { Texture.MOW_WIDE -> 9f; Texture.MOW_FINE -> 2.5f; else -> 0f }
            if (bandMeters > 0) {
                val scale = (2 * bandMeters * pxPerMeter / tile.height).coerceIn(0.05f, 20f)
                matrix.postScale(scale, scale)
            }
            matrix.postRotate(angle)
            matrix.postTranslate(anchorPx.x.toFloat(), anchorPx.y.toFloat())
            sh.setLocalMatrix(matrix)
        }
    }

    private fun tileFor(t: Texture, color: Int): Bitmap {
        val d = density
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE }
        return when (t) {
            Texture.HATCH -> {
                val s = (7 * d).toInt().coerceAtLeast(4)
                createBitmap(s, s).also { b ->
                    val c = Canvas(b)
                    p.strokeWidth = 1f * d
                    c.drawLine(0f, s.toFloat(), s.toFloat(), 0f, p)
                    c.drawLine(-s / 2f, s / 2f, s / 2f, -s / 2f, p)
                    c.drawLine(s / 2f, s * 1.5f, s * 1.5f, s / 2f, p)
                }
            }
            Texture.STIPPLE -> {
                val s = (5 * d).toInt().coerceAtLeast(3)
                createBitmap(s, s).also { b ->
                    p.style = Paint.Style.FILL
                    Canvas(b).drawCircle(s * 0.3f, s * 0.3f, 0.8f * d, p)
                }
            }
            Texture.WAVES -> {
                val w = (12 * d).toInt().coerceAtLeast(6)
                val h = (6 * d).toInt().coerceAtLeast(3)
                createBitmap(w, h).also { b ->
                    p.strokeWidth = 0.9f * d
                    val wave = Path().apply {
                        moveTo(0f, h / 2f)
                        quadTo(w / 4f, 0f, w / 2f, h / 2f)
                        quadTo(w * 3 / 4f, h.toFloat(), w.toFloat(), h / 2f)
                    }
                    Canvas(b).drawPath(wave, p)
                }
            }
            Texture.MOW_WIDE, Texture.MOW_FINE -> createBitmap(8, 32).also { b ->
                p.style = Paint.Style.FILL
                Canvas(b).drawRect(0f, 16f, 8f, 32f, p) // every other band in the darker shade
            }
        }
    }
}

internal fun FeatureType.drawOrder() = when (this) {
    FeatureType.ROUGH -> 0
    FeatureType.FAIRWAY -> 1
    FeatureType.WATER, FeatureType.LATERAL_WATER -> 2
    FeatureType.TEE -> 3
    FeatureType.GREEN -> 4
    FeatureType.BUNKER -> 5
    FeatureType.HOLE_PATH -> 6
    FeatureType.OTHER -> 7
}
