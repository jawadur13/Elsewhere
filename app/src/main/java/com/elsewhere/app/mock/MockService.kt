package com.elsewhere.app.mock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.elsewhere.app.MainActivity
import com.elsewhere.app.R
import com.elsewhere.app.core.Fix
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.Route
import com.elsewhere.app.core.RouteRun
import com.elsewhere.app.core.durationText
import com.elsewhere.app.core.leadFor
import com.elsewhere.app.core.titleOf
import com.elsewhere.app.places.SavedPlacesStore
import com.elsewhere.app.settings.ManagedSetting
import com.elsewhere.app.settings.createSettingsController
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How far along a route the phone is. Distances are in metres. */
data class RouteState(
    val kmh: Double, val done: Double, val total: Double, val repeat: Boolean, val paused: Boolean, val arrived: Boolean,
)

data class SessionState(
    val running: Boolean = false,
    val point: GeoPoint? = null,
    /** SystemClock.elapsedRealtime() when the session began. */
    val startedAt: Long = 0,
    /** When the session ends by itself, on the same clock. */
    val stopAt: Long? = null,
    val route: RouteState? = null,
    val stableMode: Boolean = false,
    val failedSources: Set<String> = emptySet(),
    val needsManual: Set<ManagedSetting> = emptySet(),
    val notRestored: Set<ManagedSetting> = emptySet(),
    val error: String? = null,
)

class MockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engine by lazy { MockEngine(this) }
    private val settings by lazy { createSettingsController(this) }
    private var session: Job? = null
    private var stopping = false
    @Volatile private var point = GeoPoint(0.0, 0.0)
    @Volatile private var journey: RouteRun? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val points = intent.getDoubleArrayExtra("lats")!!.zip(intent.getDoubleArrayExtra("lons")!!, ::GeoPoint)
                point = points.first()
                journey = if (points.size < 2) null else RouteRun(
                    Route(points, intent.getDoubleExtra("kmh", 5.0), intent.getBooleanExtra("repeat", false)),
                    movingSince = SystemClock.elapsedRealtime(),
                )
                ServiceCompat.startForeground(
                    this, 1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
                val stableMode = intent.getBooleanExtra("stable", false)
                val stopAfter = intent.getIntExtra("stopAfter", 0)
                if (session == null) session = scope.launch { run(stableMode, stopAfter) }
            }
            ACTION_PAUSE -> if (session == null) stopSelf() else {
                val now = SystemClock.elapsedRealtime()
                journey = journey?.run { if (movingSince == null) resume(now) else pause(now) }
                refreshNotification()
            }
            ACTION_STOP -> endSession()
        }
        return START_NOT_STICKY
    }

    private suspend fun run(stableMode: Boolean, stopAfterMinutes: Int) {
        val wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "elsewhere:session")
        val startedAt = SystemClock.elapsedRealtime()
        val stopAt = if (stopAfterMinutes > 0) startedAt + stopAfterMinutes * 60_000L else null
        var timeIsUp = false
        var error: String? = null
        try {
            wakeLock.acquire()
            mutableState.value = SessionState(true, point, startedAt, stopAt, stableMode = stableMode)
            val manual = if (stableMode) settings.disableAll() else emptySet()
            engine.start()
            while (scope.isActive) {
                val now = SystemClock.elapsedRealtime()
                if (stopAt != null && now >= stopAt) {
                    timeIsUp = true
                    break
                }
                val trip = journey
                val fix = trip?.fix(now) ?: Fix(point)
                engine.publish(fix)
                if (engine.allFailed) {
                    error = "Android wouldn’t let Elsewhere change your location. ${engine.errors.values.first()}"
                    break
                }
                val route = trip?.stateAt(now)
                val justArrived = route?.arrived == true && mutableState.value.route?.arrived == false
                mutableState.value =
                    SessionState(true, fix.point, startedAt, stopAt, route, stableMode, engine.errors.keys, manual)
                if (justArrived) refreshNotification()
                delay(1_000)
            }
        } catch (e: IllegalStateException) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = e.message
        } finally {
            withContext(NonCancellable) {
                engine.stop()
                val notRestored = runCatching { settings.restoreAll() }.getOrElse {
                    error = "Check your Wi-Fi and Bluetooth scanning. They may not be how you left them. ${it.message}"
                    emptySet()
                }
                if (wakeLock.isHeld) wakeLock.release()
                mutableState.value = SessionState(notRestored = notRestored, error = error)
                if (timeIsUp) tellTimeIsUp(stopAfterMinutes)
            }
            if (scope.isActive) ContextCompat.getMainExecutor(this).execute { stopSelf() }
        }
    }

    private fun RouteRun.stateAt(now: Long): RouteState {
        val travelled = travelled(now)
        return RouteState(
            route.kmh, route.progressAt(travelled), route.meters, route.repeat, movingSince == null, route.hasArrived(travelled),
        )
    }

    private fun endSession() {
        if (stopping) return
        stopping = true
        scope.launch {
            session?.cancelAndJoin()
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel() // The session's finally block still cleans up.
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("session", "Fake location on", NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, MockService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val trip = journey
        val arrived = trip != null && trip.route.hasArrived(trip.travelled(SystemClock.elapsedRealtime()))
        val title = when {
            trip == null -> SavedPlacesStore(this).run { load() + loadRecent() }
                .run { "${leadFor(point)} ${titleOf(point).replace("\n", ", ")}" }
            arrived -> "You’ve arrived"
            trip.movingSince == null -> "Taking a break"
            else -> "On the move at ${trip.route.kmh.roundToInt()} km/h"
        }
        val builder = NotificationCompat.Builder(this, "session")
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(getColor(R.color.evening))
            .setContentTitle(title)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Stop", stop)
        if (trip != null && !arrived) {
            val pause = PendingIntent.getService(
                this, 2, Intent(this, MockService::class.java).setAction(ACTION_PAUSE), PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, if (trip.movingSince == null) "Keep going" else "Pause", pause)
        }
        return builder.build()
    }

    private fun refreshNotification() = getSystemService(NotificationManager::class.java).notify(1, notification())

    private fun tellTimeIsUp(minutes: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("finished", "Timer finished", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            2,
            NotificationCompat.Builder(this, "finished")
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(getColor(R.color.evening))
                .setContentTitle("You’re back to your real location")
                .setContentText("Elsewhere stopped after ${durationText(minutes * 60_000L)}, like you asked.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        private const val ACTION_START = "com.elsewhere.app.START"
        private const val ACTION_STOP = "com.elsewhere.app.STOP"
        private const val ACTION_PAUSE = "com.elsewhere.app.PAUSE"
        private val mutableState = MutableStateFlow(SessionState())
        val state: StateFlow<SessionState> = mutableState.asStateFlow()

        /** Starts a session, or moves the one that's running. The last two only count for a new session. */
        fun start(context: Context, point: GeoPoint, route: Route?, stableMode: Boolean, stopAfterMinutes: Int) {
            val points = route?.points ?: listOf(point)
            val intent = Intent(context, MockService::class.java).setAction(ACTION_START)
                .putExtra("lats", points.map { it.latitude }.toDoubleArray())
                .putExtra("lons", points.map { it.longitude }.toDoubleArray())
                .putExtra("kmh", route?.kmh ?: 0.0)
                .putExtra("repeat", route?.repeat ?: false)
                .putExtra("stable", stableMode)
                .putExtra("stopAfter", stopAfterMinutes)
            ContextCompat.startForegroundService(context, intent)
        }

        /** Pauses a route, or carries on with a paused one. */
        fun pauseOrResume(context: Context) {
            context.startService(Intent(context, MockService::class.java).setAction(ACTION_PAUSE))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MockService::class.java).setAction(ACTION_STOP))
        }
    }
}
