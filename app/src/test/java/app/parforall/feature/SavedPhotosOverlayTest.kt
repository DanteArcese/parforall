package app.parforall.feature

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.imagery.PhotoStore
import app.parforall.domain.imagery.TileMath
import app.parforall.feature.map.MapSetup
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SavedPhotosOverlayTest {
    private class CountingMap(context: android.content.Context) : MapView(context) {
        var redraws = 0
        override fun invalidate() {
            redraws++
            super.invalidate()
        }
    }

    /** Saved tiles are read in the background; the map must redraw when they arrive (#60). */
    @Test fun mapRedrawsWhenSavedPhotosFinishLoading() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val at = GeoPoint(41.94, -71.37)
        val z = 18
        val x = TileMath.tileX(at.longitude, z)
        val y = TileMath.tileY(at.latitude, z)
        val store = PhotoStore(File(context.filesDir, "overlay-test"))
        val jpeg = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
            .let { b -> ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray() }
        store.writer(1, "us-usgs", "test", z, z).apply { put(z, x, y, jpeg); finish() }

        val map = CountingMap(context)
        map.setUseDataConnection(false)
        map.measure(512, 512)
        map.layout(0, 0, 512, 512)
        map.controller.setZoom(z.toDouble() + 0.5)
        map.controller.setCenter(at)
        val overlay = MapSetup.savedPhotosOverlay(map, store.saved(1)!!.file)
        val canvas = Canvas(Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888))
        overlay.draw(canvas, map.projection) // asks for the tile; nothing read yet
        ShadowLooper.idleMainLooper()
        val before = map.redraws

        val deadline = System.currentTimeMillis() + 5_000
        while (map.redraws == before && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            ShadowLooper.idleMainLooper()
        }
        assertThat(map.redraws).isGreaterThan(before)
        overlay.onDetach(map)
        store.delete(1)
    }
}
