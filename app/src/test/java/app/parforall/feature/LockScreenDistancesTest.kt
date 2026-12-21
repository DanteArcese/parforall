package app.parforall.feature

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.ParForAllApp
import app.parforall.domain.geo.GreenDistances
import app.parforall.domain.playslike.PlaysLikeDistance
import app.parforall.feature.lockscreen.DistanceService
import app.parforall.feature.lockscreen.LockScreenTexts
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
class LockScreenDistancesTest {
    @Test fun notificationText() {
        val t = LockScreenTexts.of(5, 4, GreenDistances(123.4, 137.2, 150.9), null, yards = true, waiting = null)
        assertThat(t.title).isEqualTo("Hole 5 · Par 4 · 150 yds")
        assertThat(t.text).isEqualTo("Front 135 · Center 150 · Back 165")
        val plays = PlaysLikeDistance(137.2, elevation = 8.0, wind = null, temperature = null)
        assertThat(LockScreenTexts.of(5, 4, GreenDistances(null, 137.2, null), plays, yards = false, waiting = null).text)
            .isEqualTo("Front – · Center 137 · Back – · plays 145")
        assertThat(LockScreenTexts.of(2, 3, null, null, yards = true, waiting = null).text).isEqualTo("Waiting for GPS…")
    }

    private val app get() = ApplicationProvider.getApplicationContext<ParForAllApp>()

    private fun until(what: String, check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!check()) {
            check(System.currentTimeMillis() < deadline) { "Timed out waiting for $what" }
            Thread.sleep(25)
            ShadowLooper.idleMainLooper()
        }
    }

    private fun shown(): Pair<String, String>? = shadowOf(app.getSystemService(NotificationManager::class.java))
        .getNotification(DistanceService.NOTIFICATION_ID)?.let {
            it.extras.getCharSequence(NotificationCompat.EXTRA_TITLE).toString() to it.extras.getCharSequence(NotificationCompat.EXTRA_TEXT).toString()
        }

    @Test fun showsTheCurrentHoleFollowsHoleButtonsAndStopsWithTheRound() {
        val c = app.container
        runBlocking { c.settings.clear(); c.settings.setPlaysLike(false) } // no weather requests in tests
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
        val lm = app.getSystemService(LocationManager::class.java)
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val round = c.mapTestRound(UK_TEE) // green 350 m north of the tee, outline 30 m across

        val service = Robolectric.buildService(DistanceService::class.java, Intent().putExtra(DistanceService.EXTRA_ROUND, round))
            .create().startCommand(0, 1)
        until("the notification") { shown() != null }
        assertThat(shadowOf(service.get()).lastForegroundNotificationId).isEqualTo(DistanceService.NOTIFICATION_ID)

        shadowOf(lm).simulateLocation(Location(LocationManager.GPS_PROVIDER).apply {
            latitude = UK_TEE.lat; longitude = UK_TEE.lon; accuracy = 4f; time = System.currentTimeMillis()
        })
        until("distances") { shown()?.second?.startsWith("Front") == true }
        assertThat(shown()).isEqualTo("Hole 1 · Par 4 · 383 yds" to "Front 366 · Center 383 · Back 399")

        service.withIntent(Intent().setAction(DistanceService.ACTION_NEXT)).startCommand(0, 2)
        until("hole 2") { shown()?.first?.startsWith("Hole 2") == true }
        assertThat(shown()!!.second).isEqualTo("No green position for this hole yet")
        assertThat(runBlocking { c.rounds.details(round)!!.round.currentHole }).isEqualTo(2)

        runBlocking { c.rounds.finish(round) }
        until("the service to stop") { shadowOf(service.get()).isStoppedBySelf }
        service.destroy()
    }

    @Test fun stopButtonStopsIt() {
        val c = app.container
        runBlocking { c.settings.clear(); c.settings.setPlaysLike(false) }
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val round = c.mapTestRound(UK_TEE)
        val service = Robolectric.buildService(DistanceService::class.java, Intent().putExtra(DistanceService.EXTRA_ROUND, round))
            .create().startCommand(0, 1)
        until("the notification") { shown() != null }
        service.withIntent(Intent().setAction(DistanceService.ACTION_STOP)).startCommand(0, 2)
        assertThat(shadowOf(service.get()).isStoppedBySelf).isTrue()
        assertThat(shadowOf(service.get()).isForegroundStopped).isTrue()
        service.destroy()
    }
}
