package app.parforall.feature.map

import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline

private fun LatLng.geo() = GeoPoint(lat, lon)
private fun GeoPoint.latLng() = LatLng(latitude, longitude)

/**
 * An osmdroid map of one hole, rotated so the green is at the top. Draws the course's
 * shapes, you, an optional target and the lines between them.
 */
@Composable
fun HoleMapView(
    features: List<CourseFeatureEntity>,
    tee: LatLng?,
    green: LatLng?,
    me: LatLng?,
    target: LatLng?,
    tiles: Boolean,
    onTap: (LatLng) -> Unit,
    onLongPress: ((LatLng) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tap = rememberUpdatedState(onTap)
    val longPress = rememberUpdatedState(onLongPress)
    val map = remember {
        MapView(context).apply {
            setTileSource(MapSetup.osmTiles)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 12.0
            maxZoomLevel = 20.5
        }
    }
    val dynamic = remember { mutableListOf<Overlay>() }
    val framed = remember { booleanArrayOf(false) }

    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }

    AndroidView(factory = { map }, modifier = modifier, update = { m ->
        m.setUseDataConnection(tiles)
        if (m.overlays.none { it is MapEventsOverlay }) {
            m.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { tap.value(p.latLng()); return true }
                override fun longPressHelper(p: GeoPoint): Boolean = longPress.value?.let { it(p.latLng()); true } ?: false
            }))
            features.sortedBy { it.type.drawOrder() }.forEach { f -> m.overlays.add(shape(f)) }
        }
        m.overlays.removeAll(dynamic)
        dynamic.clear()
        val from = me ?: tee
        if (from != null && target != null) dynamic += line(listOf(from, target), Color.WHITE, 6f, dashed = false)
        if (target != null && green != null) dynamic += line(listOf(target, green), Color.YELLOW, 5f, dashed = true)
        if (from != null && target == null && green != null) dynamic += line(listOf(from, green), Color.WHITE, 4f, dashed = true)
        green?.let { dynamic += dot(m, it, Color.WHITE, Color.BLACK, 14) }
        target?.let { dynamic += dot(m, it, Color.YELLOW, Color.BLACK, 16) }
        me?.let { dynamic += dot(m, it, Color.rgb(33, 150, 243), Color.WHITE, 18) }
        m.overlays.addAll(dynamic)

        if (!framed[0] && (tee != null || green != null || me != null)) {
            framed[0] = true
            val pts = listOfNotNull(tee, green).ifEmpty { listOfNotNull(me) } +
                features.filter { it.type == FeatureType.HOLE_PATH }.flatMap { it.points }
            if (tee != null && green != null) m.mapOrientation = (-Geo.bearing(tee, green)).toFloat()
            val frame = {
                if (pts.size >= 2) m.zoomToBoundingBox(BoundingBox.fromGeoPoints(pts.map { it.geo() }).increaseByScale(1.3f), false, 48)
                else pts.firstOrNull()?.let { m.controller.setZoom(17.5); m.controller.setCenter(it.geo()) }
            }
            if (m.isLayoutOccurred) frame() else m.addOnFirstLayoutListener { _, _, _, _, _ -> frame() }
        }
        m.invalidate()
    })
}

private fun FeatureType.drawOrder() = when (this) {
    FeatureType.ROUGH -> 0
    FeatureType.FAIRWAY -> 1
    FeatureType.WATER, FeatureType.LATERAL_WATER -> 2
    FeatureType.TEE -> 3
    FeatureType.GREEN -> 4
    FeatureType.BUNKER -> 5
    FeatureType.HOLE_PATH -> 6
    FeatureType.OTHER -> 7
}

private fun shape(f: CourseFeatureEntity): Overlay {
    val pts = f.points.map { it.geo() }
    if (f.type == FeatureType.HOLE_PATH || !f.closed) {
        return line(f.points, Color.argb(140, 255, 255, 255), 3f, dashed = true)
    }
    val fill = when (f.type) {
        FeatureType.GREEN -> Color.rgb(102, 187, 106)
        FeatureType.FAIRWAY -> Color.argb(170, 129, 199, 132)
        FeatureType.TEE -> Color.rgb(67, 160, 71)
        FeatureType.BUNKER -> Color.rgb(232, 217, 168)
        FeatureType.WATER, FeatureType.LATERAL_WATER -> Color.rgb(100, 181, 246)
        FeatureType.ROUGH -> Color.argb(90, 56, 142, 60)
        else -> Color.argb(80, 200, 200, 200)
    }
    return Polygon().apply {
        points = pts
        fillPaint.color = fill
        outlinePaint.color = if (f.type == FeatureType.LATERAL_WATER) Color.RED else Color.argb(160, 0, 0, 0)
        outlinePaint.strokeWidth = 2f
        setOnClickListener { _, _, _ -> false }
    }
}

private fun line(points: List<LatLng>, color: Int, width: Float, dashed: Boolean) = Polyline().apply {
    setPoints(points.map { it.geo() })
    outlinePaint.color = color
    outlinePaint.strokeWidth = width
    outlinePaint.strokeCap = Paint.Cap.ROUND
    if (dashed) outlinePaint.pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
    setOnClickListener { _, _, _ -> false }
}

private fun dot(map: MapView, at: LatLng, fill: Int, stroke: Int, sizeDp: Int) = Marker(map).apply {
    position = at.geo()
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    val px = (sizeDp * map.context.resources.displayMetrics.density).toInt()
    icon = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        setStroke(px / 6, stroke)
        setSize(px, px)
    }
    infoWindow = null
    setOnMarkerClickListener { _, _ -> false }
}
