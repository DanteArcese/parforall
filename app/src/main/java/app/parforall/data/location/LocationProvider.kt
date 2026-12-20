package app.parforall.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import app.parforall.domain.geo.LatLng
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

/** A GPS fix. Accuracy is the 68% radius in meters. */
data class Fix(val position: LatLng, val accuracyMeters: Float?, val timeMillis: Long)

/** Device location from the platform LocationManager (no Google Play services). */
class LocationProvider(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isEnabled(): Boolean = manager?.let {
        it.isProviderEnabled(LocationManager.GPS_PROVIDER) || it.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    } ?: false

    /**
     * Live fixes while collected. GPS is turned off as soon as collection stops.
     * [minDistanceMeters] lets the system skip updates while you stand still.
     */
    @SuppressLint("MissingPermission")
    fun updates(intervalMillis: Long = 2_000, minDistanceMeters: Float = 1f): Flow<Fix> = callbackFlow {
        val m = manager
        if (m == null || !hasPermission()) {
            close()
            return@callbackFlow
        }
        val listener = LocationListener { trySend(it.toFix()) }
        lastKnown()?.let { trySend(it) }
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { m.isProviderEnabled(it) }.getOrDefault(false) }
            .forEach { m.requestLocationUpdates(it, intervalMillis, minDistanceMeters, listener, Looper.getMainLooper()) }
        awaitClose { m.removeUpdates(listener) }
    }

    /** A recent position: the last known fix if fresh, else the first live one (up to 20 s). */
    suspend fun current(maxAgeMillis: Long = 60_000): Fix? {
        lastKnown()?.takeIf { System.currentTimeMillis() - it.timeMillis < maxAgeMillis }?.let { return it }
        return withTimeoutOrNull(20_000) { updates().firstOrNull() } ?: lastKnown()
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Fix? {
        val m = manager ?: return null
        if (!hasPermission()) return null
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { m.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.toFix()
    }

    private fun Location.toFix() = Fix(LatLng(latitude, longitude), if (hasAccuracy()) accuracy else null, time)
}
