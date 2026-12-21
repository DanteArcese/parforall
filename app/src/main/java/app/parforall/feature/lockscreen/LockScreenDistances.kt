package app.parforall.feature.lockscreen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Asked once per app start, so saying no isn't met with the same question on every round. */
@Volatile private var askedForNotifications = false

/**
 * Starts the lock-screen distances for [roundId] while [on]; the service stops itself when the
 * round ends. Asks for permission to show notifications (Android 13+) the first time.
 */
@Composable
fun LockScreenDistances(roundId: Long, on: Boolean) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(roundId, on) {
        if (!on) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedForNotifications &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askedForNotifications = true
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        DistanceService.start(context, roundId)
    }
}
