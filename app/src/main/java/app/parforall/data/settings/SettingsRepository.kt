package app.parforall.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.parforall.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class DistanceUnit { YARDS, METERS }

data class UserSettings(
    val units: DistanceUnit = DistanceUnit.YARDS,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMillis: Long = 0L,
    val keepScreenOn: Boolean = true,
    val autoAdvanceHoles: Boolean = false,
    val onboardingDone: Boolean = false,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val units = stringPreferencesKey("units")
        val theme = stringPreferencesKey("theme")
        val autoCheckUpdates = booleanPreferencesKey("auto_check_updates")
        val lastUpdateCheck = longPreferencesKey("last_update_check")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val autoAdvance = booleanPreferencesKey("auto_advance")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { p ->
        val d = UserSettings()
        UserSettings(
            units = p[Keys.units]?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() } ?: d.units,
            theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            autoCheckUpdates = p[Keys.autoCheckUpdates] ?: d.autoCheckUpdates,
            lastUpdateCheckMillis = p[Keys.lastUpdateCheck] ?: d.lastUpdateCheckMillis,
            keepScreenOn = p[Keys.keepScreenOn] ?: d.keepScreenOn,
            autoAdvanceHoles = p[Keys.autoAdvance] ?: d.autoAdvanceHoles,
            onboardingDone = p[Keys.onboardingDone] ?: d.onboardingDone,
        )
    }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setUnits(value: DistanceUnit) = context.dataStore.edit { it[Keys.units] = value.name }
    suspend fun setTheme(value: ThemeMode) = context.dataStore.edit { it[Keys.theme] = value.name }
    suspend fun setAutoCheckUpdates(value: Boolean) = context.dataStore.edit { it[Keys.autoCheckUpdates] = value }
    suspend fun setLastUpdateCheck(millis: Long) = context.dataStore.edit { it[Keys.lastUpdateCheck] = millis }
    suspend fun setKeepScreenOn(value: Boolean) = context.dataStore.edit { it[Keys.keepScreenOn] = value }
    suspend fun setAutoAdvance(value: Boolean) = context.dataStore.edit { it[Keys.autoAdvance] = value }
    suspend fun setOnboardingDone(value: Boolean) = context.dataStore.edit { it[Keys.onboardingDone] = value }
}
