package app.parforall.feature

import androidx.test.core.app.ApplicationProvider
import app.parforall.AppContainer
import app.parforall.data.inMemoryDb
import kotlinx.coroutines.runBlocking

/** A container with an empty in-memory database and default settings. */
fun testContainer(): AppContainer = inMemoryDb().let { db ->
    AppContainer(ApplicationProvider.getApplicationContext()) { db }.also { runBlocking { it.settings.clear() } }
}
