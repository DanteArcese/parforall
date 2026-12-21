package app.parforall.feature.map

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
import app.parforall.domain.imagery.ImagerySource
import java.io.File
import kotlin.math.ln
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline

private fun LatLng.geo() = GeoPoint(lat, lon)
private fun GeoPoint.latLng() = LatLng(latitude, longitude)

/**
 * An osmdroid map of one hole, rotated so the green is at the top. Draws the course in
 * [palette] over the [layer]'s tiles (or none), with you, an optional draggable target, the
 * lines between them, distance rings and labels. With [focus] the map closes in on those
 * points (the green); without it, it frames the whole hole. [greenMarks] are the front and back
 * of the green. [holePath] is this hole's centerline: the map frames this hole only, though
 * the whole course is drawn. [trace] is a shape being traced, drawn as an outline with its points.
 * On the satellite layer, [satellite] supplies live photos and [savedPhotos] (a course's photos
 * saved on the phone) are drawn over them.
 */
@Composable
fun HoleMapView(
    features: List<CourseFeatureEntity>,
    tee: LatLng?,
    green: LatLng?,
    me: LatLng?,
    target: LatLng?,
    layer: MapLayer,
    palette: MapPalette,
    onTap: (LatLng) -> Unit,
    onLongPress: ((LatLng) -> Unit)?,
    modifier: Modifier = Modifier,
    rings: List<Ring> = emptyList(),
    labels: List<MapLabel> = emptyList(),
    onTargetMoved: ((LatLng) -> Unit)? = null,
    focus: List<LatLng>? = null,
    greenMarks: List<LatLng> = emptyList(),
    holePath: List<LatLng> = emptyList(),
    trace: List<LatLng> = emptyList(),
    satellite: ImagerySource? = null,
    savedPhotos: File? = null,
) {
    val context = LocalContext.current
    val tap = rememberUpdatedState(onTap)
    val longPress = rememberUpdatedState(onLongPress)
    val moved = rememberUpdatedState(onTargetMoved)
    val map = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            setUseDataConnection(MapSetup.downloadTiles)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 12.0
            maxZoomLevel = 22.5
        }
    }
    val dynamic = remember { mutableListOf<Overlay>() }
    val art = remember { arrayOfNulls<CourseArt>(1) }
    val drawn = remember { arrayOfNulls<Any>(3) } // layer, palette and features drawn
    val targetMarker = remember { arrayOfNulls<Marker>(1) }
    val dragging = remember { booleanArrayOf(false) }
    val framed = remember { arrayOfNulls<Any>(1) } // the focus last framed, or HOLE
    val tiles = remember { arrayOfNulls<Any>(2) } // layer and photo source shown
    val photos = remember { arrayOfNulls<TilesOverlay>(1) }
    val photosKey = remember { arrayOfNulls<Any>(1) }

    DisposableEffect(map) {
        map.onResume()
        onDispose { photos[0]?.onDetach(map); map.onPause(); map.onDetach() }
    }

    AndroidView(factory = { map }, modifier = modifier, update = { m ->
        val density = m.context.resources.displayMetrics.density
        if (m.overlays.none { it is MapEventsOverlay }) {
            m.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { tap.value(p.latLng()); return true }
                override fun longPressHelper(p: GeoPoint): Boolean = longPress.value?.let { it(p.latLng()); true } ?: false
            }))
        }
        if (tiles[0] != layer || tiles[1] != satellite?.id) {
            tiles[0] = layer
            tiles[1] = satellite?.id
            applyLayer(m, layer, satellite)
        }
        val photoFile = savedPhotos?.takeIf { layer == MapLayer.SATELLITE }
        val key = photoFile?.let { it.path to it.lastModified() }
        if (photosKey[0] != key) {
            photosKey[0] = key
            photos[0]?.let { m.overlays.remove(it); it.onDetach(m) }
            photos[0] = photoFile?.let { MapSetup.savedPhotosOverlay(m.context, it) }
        }
        if (drawn[0] != layer || drawn[1] != palette || drawn[2] !== features) {
            drawn[0] = layer
            drawn[1] = palette
            drawn[2] = features
            art[0]?.let { m.overlays.remove(it) }
            val along = if (tee != null && green != null) tee to green else null
            art[0] = CourseArt(features, palette, density, along).also { m.overlays.add(0, it) }
            targetMarker[0]?.let { m.overlays.remove(it) }
            targetMarker[0] = null // restyled below
        }

        m.overlays.removeAll(dynamic)
        dynamic.clear()
        val from = me ?: tee
        rings.forEach { r -> dynamic += line(r.arc, palette.ring, density) }
        if (from != null && target != null) dynamic += line(listOf(from, target), palette.toTarget, density)
        if (target != null && green != null) dynamic += line(listOf(target, green), palette.targetToGreen, density)
        if (from != null && target == null && green != null) dynamic += line(listOf(from, green), palette.toGreen, density)
        rings.forEach { r -> dynamic += labelMarker(m, MapLabel(r.labelAt, listOf(r.label), MapLabel.Kind.RING, anchorX = 0f), palette) }
        labels.forEach { l -> dynamic += labelMarker(m, l, palette) }
        if (trace.isNotEmpty()) {
            val outline = if (trace.size >= 3) trace + trace.first() else trace
            dynamic += line(outline, LineStyle(palette.target.fill, 3f), density)
            trace.forEach { dynamic += dot(m, it, palette.target.copy(size = palette.target.size / 2)) }
        }
        greenMarks.forEach { dynamic += dot(m, it, palette.pin.copy(size = palette.pin.size * 2 / 3)) }
        green?.let { dynamic += dot(m, it, palette.pin) }
        me?.let { dynamic += dot(m, it, palette.me) }
        m.overlays.addAll(dynamic)

        photos[0]?.let { m.overlays.remove(it); m.overlays.add(0, it) } // under the course drawing

        if (target == null) {
            targetMarker[0]?.let { m.overlays.remove(it) }
        } else {
            val mk = targetMarker[0] ?: dot(m, target, palette.target).apply {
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

        val frameKey: Any = focus ?: HOLE
        if (framed[0] != frameKey && (tee != null || green != null || holePath.isNotEmpty() || me != null)) {
            framed[0] = frameKey
            val pts = focus ?: (listOfNotNull(tee, green) + holePath).ifEmpty { listOfNotNull(me) }
            val start = tee ?: holePath.firstOrNull()
            val end = green ?: holePath.lastOrNull()
            val bearing = if (start != null && end != null && start != end) Geo.bearing(start, end) else 0.0
            m.mapOrientation = (-bearing).toFloat()
            val frame = {
                val scale = m.tilesScaleFactor * if (m.isTilesScaledToDpi) density else 1f
                MapFraming.fit(
                    pts, bearing, m.width, m.height, scale.toDouble(),
                    // Room for hazard labels at the edges; closer in for the green.
                    paddingPx = (52 * density).toInt(),
                    maxZoom = (if (focus != null) 20.5 else 19.0) + zoomBoost(m),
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

private object HOLE

/** Tiles for the street map and satellite; none for the drawn map, which paints its own ground. */
/**
 * How much deeper the zoom goes when tiles aren't enlarged for the screen's density, for the
 * same view: log2(density), about 1.6 on a typical phone.
 */
private fun zoomBoost(m: MapView): Double =
    if (m.isTilesScaledToDpi) 0.0 else ln(m.context.resources.displayMetrics.density.toDouble().coerceAtLeast(1.0)) / ln(2.0)

/**
 * Photos are drawn at the screen's full resolution, so the map uses the sharpest saved tiles;
 * the street map stays enlarged so its labels are readable. The view is kept when this changes.
 */
private fun setPhotoResolution(m: MapView, layer: MapLayer) {
    val full = layer == MapLayer.SATELLITE
    if (m.isTilesScaledToDpi != full) return
    val before = zoomBoost(m)
    m.isTilesScaledToDpi = !full
    if (m.isLayoutOccurred) m.controller.setZoom(m.zoomLevelDouble + zoomBoost(m) - before)
}

private fun applyLayer(m: MapView, layer: MapLayer, satellite: ImagerySource?) {
    setPhotoResolution(m, layer)
    val source = when (layer) {
        MapLayer.COURSE -> null
        MapLayer.STREET -> MapSetup.osmTiles
        MapLayer.SATELLITE -> satellite?.let(MapSetup::satelliteTiles)
    }
    if (source != null) m.setTileSource(source)
    m.overlayManager.tilesOverlay.isEnabled = source != null
    m.overlayManager.tilesOverlay.loadingBackgroundColor = MapStyle.LOADING
    m.overlayManager.tilesOverlay.loadingLineColor = MapStyle.LOADING
}

private fun line(points: List<LatLng>, style: LineStyle, density: Float) = Polyline().apply {
    setPoints(points.map { it.geo() })
    outlinePaint.color = style.color
    outlinePaint.strokeWidth = style.width * density
    outlinePaint.strokeCap = Paint.Cap.ROUND
    if (style.dashed) outlinePaint.pathEffect = DashPathEffect(floatArrayOf(6 * density, 4 * density), 0f)
    setOnClickListener { _, _, _ -> false }
}

private fun dot(map: MapView, at: LatLng, style: DotStyle) = Marker(map).apply {
    position = at.geo()
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    val px = (style.size * map.context.resources.displayMetrics.density).toInt()
    icon = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(style.fill)
        setStroke((px / 6).coerceAtLeast(2), style.stroke)
        setSize(px, px)
    }
    infoWindow = null
    setOnMarkerClickListener { _, _ -> false }
}
