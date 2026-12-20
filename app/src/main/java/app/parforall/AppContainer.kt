package app.parforall

import android.content.Context
import app.parforall.data.settings.SettingsRepository
import app.parforall.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

/** Manual dependency container: one instance per process, created by [ParForAllApp]. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(appContext)
    val updates = UpdateManager(appContext, settings, appScope)
}
