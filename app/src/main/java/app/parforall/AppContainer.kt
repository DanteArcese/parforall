package app.parforall

import android.content.Context
import app.parforall.data.conditions.ConditionsRepository
import app.parforall.data.conditions.JsonHttp
import app.parforall.data.conditions.OpenMeteo
import app.parforall.data.conditions.UrlJsonHttp
import app.parforall.data.db.ParForAllDatabase
import app.parforall.data.imagery.PhotoDownloader
import app.parforall.data.imagery.PhotoHttp
import app.parforall.data.imagery.PhotoStore
import app.parforall.data.imagery.UrlPhotoHttp
import app.parforall.data.location.LocationProvider
import app.parforall.data.osm.OsmClient
import app.parforall.data.repo.ClubRepository
import app.parforall.data.repo.CourseRepository
import app.parforall.data.repo.PlayerRepository
import app.parforall.data.repo.PracticeRepository
import app.parforall.data.repo.RoundRepository
import app.parforall.feature.handicap.HandicapTracker
import app.parforall.feature.shots.ShotTracker
import app.parforall.data.settings.SettingsRepository
import app.parforall.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import java.io.File

/** Manual dependency container: one instance per process, created by [ParForAllApp]. */
class AppContainer(
    context: Context,
    databaseFactory: (Context) -> ParForAllDatabase = ParForAllDatabase::create,
    photoHttp: PhotoHttp = UrlPhotoHttp(),
    conditionsHttp: JsonHttp = UrlJsonHttp(),
) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(appContext)
    val database: ParForAllDatabase by lazy { databaseFactory(appContext) }
    val courses by lazy { CourseRepository(database) }
    val rounds by lazy { RoundRepository(database) }
    val players by lazy { PlayerRepository(database) }
    val clubs by lazy { ClubRepository(database) }
    val practice by lazy { PracticeRepository(database) }
    val handicap by lazy { HandicapTracker(rounds, players) }
    val shots by lazy { ShotTracker(rounds, courses, clubs) }
    val updates = UpdateManager(appContext, settings, appScope)
    val osm = OsmClient()
    val location = LocationProvider(appContext)
    val photos by lazy { PhotoDownloader(PhotoStore(File(appContext.filesDir, "course-photos")), photoHttp, appScope) }
    val conditions by lazy { ConditionsRepository(File(appContext.filesDir, "course-elevation"), OpenMeteo(conditionsHttp)) }
}
