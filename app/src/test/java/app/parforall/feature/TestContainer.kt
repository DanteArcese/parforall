package app.parforall.feature

import androidx.test.core.app.ApplicationProvider
import app.parforall.AppContainer
import app.parforall.data.inMemoryDb
import kotlinx.coroutines.runBlocking

/** A container with an empty in-memory database and default settings. */
fun testContainer(
    photoHttp: app.parforall.data.imagery.PhotoHttp = app.parforall.data.imagery.PhotoHttp { throw java.io.IOException("No network in tests") },
    conditionsHttp: app.parforall.data.conditions.JsonHttp = app.parforall.data.conditions.JsonHttp { throw java.io.IOException("No network in tests") },
): AppContainer = inMemoryDb().let { db ->
    AppContainer(ApplicationProvider.getApplicationContext(), databaseFactory = { db }, photoHttp = photoHttp, conditionsHttp = conditionsHttp)
        .also { runBlocking { it.settings.clear() } }
}
