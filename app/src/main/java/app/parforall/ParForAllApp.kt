package app.parforall

import android.app.Application
import app.parforall.feature.map.MapSetup

class ParForAllApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MapSetup.init(this)
    }
}
