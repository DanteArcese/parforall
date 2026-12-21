package app.parforall.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.parforall.domain.geo.RingMode
import app.parforall.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class DistanceUnit { YARDS, METERS }

/** Background of the hole map. Null in settings means: pick for the course (satellite in the US). */
enum class MapLayer { COURSE, STREET, SATELLITE }

/** Look of the drawn map. Automatic follows the app's theme. */
enum class DrawnStyle { AUTO, YARDAGE_BOOK, BOLD_FLAT, NIGHT, SUNLIGHT }

data class UserSettings(
    val units: DistanceUnit = DistanceUnit.YARDS,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckMillis: Long = 0L,
    val keepScreenOn: Boolean = true,
    val autoAdvanceHoles: Boolean = false,
    val onboardingDone: Boolean = false,
    val highContrast: Boolean = false,
    val mapLayer: MapLayer? = null,
    val ringMode: RingMode = RingMode.DISTANCES,
    val drawnStyle: DrawnStyle = DrawnStyle.AUTO,
    val playsLike: Boolean = true,
    val lockScreenDistances: Boolean = true,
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
        val highContrast = booleanPreferencesKey("high_contrast")
        val mapLayer = stringPreferencesKey("map_layer")
        val ringMode = stringPreferencesKey("ring_mode")
        val drawnStyle = stringPreferencesKey("drawn_style")
        val playsLike = booleanPreferencesKey("plays_like")
        val lockScreen = booleanPreferencesKey("lock_screen_distances")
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
            highContrast = p[Keys.highContrast] ?: d.highContrast,
            mapLayer = p[Keys.mapLayer]?.let { runCatching { MapLayer.valueOf(it) }.getOrNull() },
            ringMode = p[Keys.ringMode]?.let { runCatching { RingMode.valueOf(it) }.getOrNull() } ?: d.ringMode,
            drawnStyle = p[Keys.drawnStyle]?.let { runCatching { DrawnStyle.valueOf(it) }.getOrNull() } ?: d.drawnStyle,
            playsLike = p[Keys.playsLike] ?: d.playsLike,
            lockScreenDistances = p[Keys.lockScreen] ?: d.lockScreenDistances,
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
    suspend fun setHighContrast(value: Boolean) = context.dataStore.edit { it[Keys.highContrast] = value }
    suspend fun setMapLayer(value: MapLayer) = context.dataStore.edit { it[Keys.mapLayer] = value.name }
    suspend fun setLockScreenDistances(value: Boolean) = context.dataStore.edit { it[Keys.lockScreen] = value }
    suspend fun setPlaysLike(value: Boolean) = context.dataStore.edit { it[Keys.playsLike] = value }
    suspend fun setRingMode(value: RingMode) = context.dataStore.edit { it[Keys.ringMode] = value.name }

    /** Picking a drawn style also switches the map to the drawn layer. */
    suspend fun setDrawnStyle(value: DrawnStyle) = context.dataStore.edit {
        it[Keys.drawnStyle] = value.name
        it[Keys.mapLayer] = MapLayer.COURSE.name
    }

    /** Back to defaults (used by tests; the settings file is shared per process). */
    suspend fun clear() = context.dataStore.edit { it.clear() }
}
