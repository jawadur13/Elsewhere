package com.elsewhere.app.update

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.FileProvider
import com.elsewhere.app.core.isNewer
import com.elsewhere.app.core.versionFromReleaseUrl
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val version: String) : UpdateState
    data class Downloading(val version: String, val percent: Int) : UpdateState
    data class Ready(val version: String, val file: File) : UpdateState
    data class Failed(val version: String) : UpdateState
}

/**
 * Finds new versions on GitHub and downloads them. Android installs them, after asking the user, and
 * only if they're signed with the same key as this app.
 */
object Updater {
    private const val RELEASES = "https://github.com/jawadur13/Elsewhere/releases"
    private const val CHECK_EVERY = 12 * 60 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = mutableState.asStateFlow()
    @Volatile private var checkedAt: Long? = null

    /** Stays silent if there's no internet, and tries again the next time the app is opened. */
    fun check(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (state.value != UpdateState.None || checkedAt?.let { now - it < CHECK_EVERY } == true) return
        checkedAt = now
        val app = context.applicationContext
        scope.launch {
            try {
                val version = latestVersion(app)
                if (version == null || !isNewer(version, app.version)) {
                    app.updates.deleteRecursively()
                    return@launch
                }
                val file = app.apk(version)
                mutableState.value = if (app.canInstall(file)) UpdateState.Ready(version, file) else UpdateState.Available(version)
            } catch (e: Exception) {
                if (e !is IOException && e !is SecurityException) throw e
                checkedAt = null
            }
        }
    }

    fun download(context: Context) {
        val version = when (val now = state.value) {
            is UpdateState.Available -> now.version
            is UpdateState.Failed -> now.version
            else -> return
        }
        mutableState.value = UpdateState.Downloading(version, 0)
        val app = context.applicationContext
        scope.launch {
            mutableState.value = try {
                val file = fetch(app, version) { mutableState.value = UpdateState.Downloading(version, it) }
                if (app.canInstall(file)) UpdateState.Ready(version, file) else UpdateState.Failed(version)
            } catch (e: Exception) {
                if (e !is IOException && e !is SecurityException) throw e
                UpdateState.Failed(version)
            }
        }
    }

    /** Hides the update until the app is started again or the next check is due. */
    fun later() {
        mutableState.value = UpdateState.None
    }

    /** Opens Android's own install screen. */
    fun install(context: Context) {
        val ready = state.value as? UpdateState.Ready ?: return
        if (!ready.file.exists()) { // Android may clear the cache at any time.
            mutableState.value = UpdateState.Available(ready.version)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", ready.file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    private fun latestVersion(app: Context): String? {
        val connection = open(app, "$RELEASES/latest")
        connection.instanceFollowRedirects = false
        connection.requestMethod = "HEAD"
        try {
            if (connection.responseCode !in 300..399) throw IOException("HTTP ${connection.responseCode}")
            return versionFromReleaseUrl(connection.getHeaderField("Location"))
        } finally {
            connection.disconnect()
        }
    }

    private fun fetch(app: Context, version: String, onPercent: (Int) -> Unit): File {
        app.updates.deleteRecursively()
        app.updates.mkdirs()
        val part = File(app.updates, "download.part")
        val connection = open(app, "$RELEASES/download/v$version/Elsewhere.apk")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val size = connection.contentLengthLong
            var done = 0L
            var shown = 0
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        done += count
                        val percent = if (size > 0) (done * 100 / size).toInt() else 0
                        if (percent != shown) onPercent(percent)
                        shown = percent
                    }
                }
            }
            if (size > 0 && done != size) throw IOException("Got $done of $size bytes")
        } finally {
            connection.disconnect()
        }
        val file = app.apk(version)
        if (!part.renameTo(file)) throw IOException("Couldn't keep the download")
        return file
    }

    private fun open(app: Context, url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "Elsewhere/${app.version}") // The default one names the phone model.
    }

    private val Context.updates get() = File(cacheDir, "updates")
    private fun Context.apk(version: String) = File(updates, "Elsewhere-$version.apk")
    private val Context.version get() = packageManager.getPackageInfo(packageName, 0).versionName ?: "0"

    /** A complete copy of this app with a higher version than the one installed. */
    private fun Context.canInstall(file: File): Boolean {
        val found = packageManager.getPackageArchiveInfo(file.path, 0) ?: return false
        return found.packageName == packageName &&
            found.longVersionCode > packageManager.getPackageInfo(packageName, 0).longVersionCode
    }
}
