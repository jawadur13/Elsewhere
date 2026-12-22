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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.elsewhere.app.core.GeoPoint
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

data class SessionState(val running: Boolean = false, val message: String = "Stopped")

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
                ServiceCompat.startForeground(
                    this, 1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
                point = GeoPoint(intent.getDoubleExtra("lat", 0.0), intent.getDoubleExtra("lon", 0.0))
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
        var result = "Stopped"
        try {
            wakeLock.acquire()
            mutableState.value = SessionState(true, "Starting")
            val manual = if (stableMode) settings.disableAll() else emptySet()
            engine.start()
            while (scope.isActive) {
                engine.publish(point)
                if (engine.allFailed) {
                    result = "Could not start: ${engine.errors}"
                    break
                }
                mutableState.value = SessionState(
                    true,
                    "Running at ${point.latitude}, ${point.longitude}\n" +
                        "Failed sources: ${engine.errors}\nSwitch off manually: $manual",
                )
                delay(1_000)
            }
        } catch (e: IllegalStateException) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            result = "Error: ${e.message}"
        } finally {
            withContext(NonCancellable) {
                engine.stop()
                val pending = runCatching { settings.restoreAll().toString() }.getOrElse { "error: ${it.message}" }
                if (wakeLock.isHeld) wakeLock.release()
                mutableState.value = SessionState(false, "$result\nNot restored: $pending")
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
            NotificationChannel("session", "Active location", NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, MockService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, "session")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Elsewhere is active")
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
