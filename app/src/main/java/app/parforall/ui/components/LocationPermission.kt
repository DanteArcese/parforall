package app.parforall.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import app.parforall.ui.LocalAppContainer

/**
 * Returns a function that runs [onGranted] once location permission is available, asking
 * for it first if needed. [onDenied] runs if the golfer says no.
 */
@Composable
fun rememberLocationRequest(onGranted: () -> Unit, onDenied: () -> Unit = {}): () -> Unit {
    val location = LocalAppContainer.current.location
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) onGranted() else onDenied()
    }
    return {
        if (location.hasPermission()) onGranted()
        else launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
}
