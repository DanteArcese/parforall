package app.parforall.feature

import androidx.test.core.app.ApplicationProvider
import app.parforall.AppContainer
import app.parforall.data.inMemoryDb

fun testContainer(): AppContainer = inMemoryDb().let { db ->
    AppContainer(ApplicationProvider.getApplicationContext()) { db }
}
