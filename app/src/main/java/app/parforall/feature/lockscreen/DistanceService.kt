package app.parforall.feature.lockscreen

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.parforall.MainActivity
import app.parforall.ParForAllApp
import app.parforall.R
import app.parforall.data.db.RoundStatus
import app.parforall.data.location.Fix
import app.parforall.data.settings.DistanceUnit
import app.parforall.domain.geo.Rangefinder
import app.parforall.domain.imagery.PhotoArea
import app.parforall.domain.playslike.ElevationGrid
import app.parforall.domain.playslike.Weather
import app.parforall.feature.playslike.PlaysLikeConditions
import app.parforall.feature.round.CourseGeo
import app.parforall.feature.round.holeNumbers
import app.parforall.feature.round.par
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/**
 * Keeps the front/center/back distances of the round's current hole in an ongoing
 * notification, so they show on the lock screen. Runs while a round is open and stops itself
 * when the round is finished or discarded, from its Stop button, or after [MAX_HOURS].
 * The position stays on the phone.
 */
class DistanceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching: Job? = null
    private var roundId: Long = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val c = (application as ParForAllApp).container
        when (intent?.action) {
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_PREV, ACTION_NEXT -> {
                val step = if (intent.action == ACTION_NEXT) 1 else -1
                scope.launch {
                    val d = c.rounds.details(roundId) ?: return@launch
                    val holes = d.round.holeNumbers
                    holes.getOrNull(holes.indexOf(d.round.currentHole) + step)?.let { c.rounds.setCurrentHole(roundId, it) }
                }
                return START_NOT_STICKY
            }
        }
        val id = intent?.getLongExtra(EXTRA_ROUND, -1L) ?: -1L
        if (id < 0) {
            stopEverything()
            return START_NOT_STICKY
        }
        ensureChannel(this)
        startInForeground(build(LockScreenText("Round in progress", "Waiting for GPS…")))
        if (id != roundId || watching == null) {
            roundId = id
            watching?.cancel()
            watching = scope.launch { watch(id) }
            scope.launch {
                delay(MAX_HOURS * 3_600_000L)
                stopEverything()
            }
        }
        return START_NOT_STICKY
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun watch(id: Long) {
        val c = (application as ParForAllApp).container
        val round = c.rounds.observeDetails(id)
        val geo = round.map { it?.round?.courseId }.distinctUntilChanged().flatMapLatest { courseId ->
            if (courseId == null) flowOf(null to null)
            else combine(c.courses.observeDetails(courseId), c.courses.observeFeatures(courseId)) { d, f ->
                courseId to d?.let { CourseGeo(it.holes.associateBy { h -> h.number }, f) }
            }
        }
        var conditions: PlaysLikeConditions? = null
        var lastText: LockScreenText? = null
        combine(round, geo, c.location.updates().map<Fix, Fix?> { it }.onStart { emit(null) }, c.settings.settings) { d, (courseId, g), fix, s ->
            if (d == null || d.round.status != RoundStatus.IN_PROGRESS || !s.lockScreenDistances) {
                stopEverything()
                return@combine null
            }
            val hole = d.round.currentHole
            val green = g?.greenCenter(hole)
            if (s.playsLike && courseId != null && g != null && conditions == null) {
                conditions = PlaysLikeConditions(null, null)
                loadConditions(courseId, g) { conditions = it }
            }
            val distances = if (fix != null && green != null) Rangefinder.green(fix.position, green, g.greenOutline(hole)) else null
            val plays = if (fix != null && green != null && s.playsLike) conditions?.distance(fix.position, green) else null
            LockScreenTexts.of(
                hole, d.round.par(hole), distances, plays, s.units == DistanceUnit.YARDS,
                waiting = if (green == null && fix != null) "No green position for this hole yet" else null,
            )
        }.collect { text ->
            if (text != null && text != lastText) {
                lastText = text
                ContextCompat.getSystemService(this, NotificationManager::class.java)?.notify(NOTIFICATION_ID, build(text))
            }
        }
    }

    private fun loadConditions(courseId: Long, g: CourseGeo, done: (PlaysLikeConditions) -> Unit) {
        val c = (application as ParForAllApp).container
        val points = g.features.flatMap { it.points } + g.holes.values.flatMap { listOfNotNull(it.tee, it.greenCenter) }
        val area = PhotoArea.forCourse(points, null) ?: return
        scope.launch {
            var grid: ElevationGrid? = c.conditions.elevation(courseId, area)
            while (true) {
                val weather: Weather? = c.conditions.weather(area.center)
                if (grid == null) grid = c.conditions.elevation(courseId, area)
                done(PlaysLikeConditions(grid, weather))
                delay(15 * 60_000L)
            }
        }
    }

    private fun build(t: LockScreenText) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_flag)
        .setContentTitle(t.title)
        .setContentText(t.text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(t.text))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setShowWhen(false)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(activityIntent())
        .addAction(0, "◀ Hole", action(ACTION_PREV, 1))
        .addAction(0, "Hole ▶", action(ACTION_NEXT, 2))
        .addAction(0, "Stop", action(ACTION_STOP, 3))
        .build()

    private fun activityIntent() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(name: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, DistanceService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun startInForeground(n: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type)
        } catch (e: RuntimeException) {
            // Not allowed right now (no location permission, or started from the background).
            stopSelf()
        }
    }

    private fun stopEverything() {
        watching?.cancel()
        watching = null
        roundId = -1
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "round_distances"
        const val NOTIFICATION_ID = 58
        const val EXTRA_ROUND = "round"
        const val ACTION_STOP = "app.parforall.distances.STOP"
        const val ACTION_PREV = "app.parforall.distances.PREV"
        const val ACTION_NEXT = "app.parforall.distances.NEXT"
        const val MAX_HOURS = 8

        fun start(context: Context, roundId: Long) {
            val i = Intent(context, DistanceService::class.java).putExtra(EXTRA_ROUND, roundId)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }

        fun stop(context: Context) {
            runCatching { context.startService(Intent(context, DistanceService::class.java).setAction(ACTION_STOP)) }
        }

        fun ensureChannel(context: Context) {
            val m = ContextCompat.getSystemService(context, NotificationManager::class.java) ?: return
            if (m.getNotificationChannel(CHANNEL) != null) return
            // Default importance so it shows on the lock screen; no sound or vibration.
            m.createNotificationChannel(
                NotificationChannel(CHANNEL, "Distances during a round", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Front, center and back of the green on the lock screen while you play"
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                },
            )
        }
    }
}
