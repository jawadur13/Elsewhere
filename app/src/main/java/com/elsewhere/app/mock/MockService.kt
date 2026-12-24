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
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.leadFor
import com.elsewhere.app.core.titleOf
import com.elsewhere.app.places.SavedPlacesStore
import com.elsewhere.app.settings.ManagedSetting
import com.elsewhere.app.settings.createSettingsController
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

data class SessionState(
    val running: Boolean = false,
    val point: GeoPoint? = null,
    /** SystemClock.elapsedRealtime() when the session began. */
    val startedAt: Long = 0,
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

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                point = GeoPoint(intent.getDoubleExtra("lat", 0.0), intent.getDoubleExtra("lon", 0.0))
                ServiceCompat.startForeground(
                    this, 1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
                val stableMode = intent.getBooleanExtra("stable", false)
                if (session == null) session = scope.launch { run(stableMode) }
            }
            ACTION_STOP -> endSession()
        }
        return START_NOT_STICKY
    }

    private suspend fun run(stableMode: Boolean) {
        val wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "elsewhere:session")
        val startedAt = SystemClock.elapsedRealtime()
        var error: String? = null
        try {
            wakeLock.acquire()
            mutableState.value = SessionState(true, point, startedAt, stableMode)
            val manual = if (stableMode) settings.disableAll() else emptySet()
            engine.start()
            while (scope.isActive) {
                engine.publish(point)
                if (engine.allFailed) {
                    error = "Android wouldn’t let Elsewhere change your location. ${engine.errors.values.first()}"
                    break
                }
                mutableState.value = SessionState(true, point, startedAt, stableMode, engine.errors.keys, manual)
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
            }
            if (scope.isActive) ContextCompat.getMainExecutor(this).execute { stopSelf() }
        }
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
        return NotificationCompat.Builder(this, "session")
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(getColor(R.color.evening))
            .setContentTitle(SavedPlacesStore(this).load().run { "${leadFor(point)} ${titleOf(point).replace("\n", ", ")}" })
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(0, "Stop", stop)
            .build()
    }

    companion object {
        private const val ACTION_START = "com.elsewhere.app.START"
        private const val ACTION_STOP = "com.elsewhere.app.STOP"
        private val mutableState = MutableStateFlow(SessionState())
        val state: StateFlow<SessionState> = mutableState.asStateFlow()

        fun start(context: Context, point: GeoPoint, stableMode: Boolean) {
            val intent = Intent(context, MockService::class.java).setAction(ACTION_START)
                .putExtra("lat", point.latitude)
                .putExtra("lon", point.longitude)
                .putExtra("stable", stableMode)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MockService::class.java).setAction(ACTION_STOP))
        }
    }
}
