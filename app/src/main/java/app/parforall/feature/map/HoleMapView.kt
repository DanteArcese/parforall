package app.parforall.feature.map

import android.graphics.Canvas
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
import app.parforall.data.settings.MapLayer
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.MapFraming
import app.parforall.domain.geo.Ring
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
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
    layer: MapLayer,
    onTap: (LatLng) -> Unit,
    onLongPress: ((LatLng) -> Unit)?,
    modifier: Modifier = Modifier,
    rings: List<Ring> = emptyList(),
    labels: List<MapLabel> = emptyList(),
    onTargetMoved: ((LatLng) -> Unit)? = null,
) {
    val context = LocalContext.current
    val tap = rememberUpdatedState(onTap)
    val moved = rememberUpdatedState(onTargetMoved)
    val targetMarker = remember { arrayOfNulls<Marker>(1) }
    val dragging = remember { booleanArrayOf(false) }
    val longPress = rememberUpdatedState(onLongPress)
    val map = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            setUseDataConnection(MapSetup.downloadTiles)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 12.0
            maxZoomLevel = 20.5
        }
    }
    val dynamic = remember { mutableListOf<Overlay>() }
    val shapes = remember { mutableListOf<Overlay>() }
    val drawn = remember { arrayOfNulls<Any>(2) } // layer and features the shapes were drawn for
    val framed = remember { booleanArrayOf(false) }

    DisposableEffect(map) {
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }

    AndroidView(factory = { map }, modifier = modifier, update = { m ->
        if (m.overlays.none { it is MapEventsOverlay }) {
            m.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { tap.value(p.latLng()); return true }
                override fun longPressHelper(p: GeoPoint): Boolean = longPress.value?.let { it(p.latLng()); true } ?: false
            }))
        }
        if (drawn[0] != layer || drawn[1] !== features) {
            if (drawn[0] != layer) applyLayer(m, layer)
            drawn[0] = layer
            drawn[1] = features
            m.overlays.removeAll(shapes)
            shapes.clear()
            features.sortedBy { it.type.drawOrder() }.forEach { f -> shape(f, layer)?.let { shapes += it } }
            m.overlays.addAll(m.overlays.indexOfFirst { it is MapEventsOverlay } + 1, shapes)
        }
        m.overlays.removeAll(dynamic)
        dynamic.clear()
        val from = me ?: tee
        rings.forEach { r -> dynamic += line(r.arc, Color.argb(200, 255, 255, 255), 2.5f, dashed = false) }
        if (from != null && target != null) dynamic += line(listOf(from, target), Color.WHITE, 6f, dashed = false)
        if (target != null && green != null) dynamic += line(listOf(target, green), Color.YELLOW, 5f, dashed = true)
        if (from != null && target == null && green != null) dynamic += line(listOf(from, green), Color.WHITE, 4f, dashed = true)
        rings.forEach { r -> dynamic += labelMarker(m, MapLabel(r.labelAt, listOf(r.label), MapLabel.Kind.RING, anchorX = 0f)) }
        labels.forEach { l -> dynamic += labelMarker(m, l) }
        green?.let { dynamic += dot(m, it, Color.WHITE, Color.BLACK, 14) }
        me?.let { dynamic += dot(m, it, Color.rgb(33, 150, 243), Color.WHITE, 18) }
        m.overlays.addAll(dynamic)
        val existing = targetMarker[0]
        if (target == null) {
            existing?.let { m.overlays.remove(it) }
        } else {
            val mk = existing ?: dot(m, target, Color.YELLOW, Color.BLACK, 22).apply {
                isDraggable = true
                setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                    override fun onMarkerDragStart(marker: Marker) { dragging[0] = true }
                    override fun onMarkerDrag(marker: Marker) { moved.value?.invoke(marker.position.latLng()) }
                    override fun onMarkerDragEnd(marker: Marker) {
                        dragging[0] = false
                        moved.value?.invoke(marker.position.latLng())
                    }
                })
            }.also { targetMarker[0] = it }
            if (!dragging[0]) mk.position = target.geo()
            m.overlays.remove(mk)
            m.overlays.add(mk)
        }

        if (!framed[0] && (tee != null || green != null || me != null)) {
            framed[0] = true
            val pts = listOfNotNull(tee, green).ifEmpty { listOfNotNull(me) } +
                features.filter { it.type == FeatureType.HOLE_PATH }.flatMap { it.points }
            val bearing = if (tee != null && green != null) Geo.bearing(tee, green) else 0.0
            m.mapOrientation = (-bearing).toFloat()
            val frame = {
                val scale = m.tilesScaleFactor * if (m.isTilesScaledToDpi) m.context.resources.displayMetrics.density else 1f
                MapFraming.fit(
                    pts, bearing, m.width, m.height, scale.toDouble(),
                    paddingPx = (32 * m.context.resources.displayMetrics.density).toInt(), maxZoom = 19.0,
                )?.let { f ->
                    m.controller.setZoom(if (pts.size >= 2) f.zoom else 17.5)
                    m.controller.setCenter(f.center.geo())
                }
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

/** Switches the background: painted rough for the course view, else the layer's tiles. */
private fun applyLayer(m: MapView, layer: MapLayer) {
    when (layer) {
        MapLayer.COURSE -> m.overlayManager.tilesOverlay.isEnabled = false
        MapLayer.STREET, MapLayer.SATELLITE -> {
            m.setTileSource(if (layer == MapLayer.STREET) MapSetup.osmTiles else MapSetup.usgsImagery)
            m.overlayManager.tilesOverlay.isEnabled = true
        }
    }
    m.overlayManager.tilesOverlay.loadingBackgroundColor = MapStyle.LOADING
    m.overlayManager.tilesOverlay.loadingLineColor = MapStyle.LOADING
    m.overlays.removeAll { it is Background }
    if (layer == MapLayer.COURSE) m.overlays.add(0, Background(MapStyle.ROUGH))
}

/** Fills the map with one color: the rough in the course view. */
private class Background(private val color: Int) : Overlay() {
    override fun draw(c: Canvas, projection: Projection) {
        c.drawColor(color)
    }
}

private fun shape(f: CourseFeatureEntity, layer: MapLayer): Overlay? {
    if (f.type == FeatureType.HOLE_PATH || !f.closed) {
        return line(f.points, Color.argb(160, 255, 255, 255), 3f, dashed = true)
    }
    val style = MapStyle.shape(f.type, layer) ?: return null
    return Polygon().apply {
        points = f.points.map { it.geo() }
        fillPaint.color = style.fill
        outlinePaint.color = style.stroke
        outlinePaint.strokeWidth = style.strokeWidth
        if (style.strokeWidth == 0f) outlinePaint.color = Color.TRANSPARENT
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
