package com.elsewhere.app

import android.Manifest
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.mock.MockEngine
import com.elsewhere.app.mock.MockService
import com.elsewhere.app.mock.SessionState
import com.elsewhere.app.places.Located
import com.elsewhere.app.places.SavedPlacesStore
import com.elsewhere.app.places.findRealLocation
import com.elsewhere.app.settings.ManagedSetting
import com.elsewhere.app.settings.createSettingsController
import com.elsewhere.app.ui.HomeScreen
import com.elsewhere.app.ui.Notice
import com.elsewhere.app.update.UpdateState
import com.elsewhere.app.update.Updater

class MainActivity : ComponentActivity() {
    private enum class Block { NO_LOCATION, NOT_MOCK_APP }

    private var saved by mutableStateOf(emptyList<SavedPlace>())
    private var block by mutableStateOf<Block?>(null)
    private var installWhenReady = false
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (block != null) block = findBlock()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        if (!MockService.state.value.running) recoverFromCrash()
        requestPermissions()
        val store = SavedPlacesStore(this)
        saved = store.load()
        setContent {
            val session by MockService.state.collectAsState()
            val update by Updater.state.collectAsState()
            LaunchedEffect(update) {
                if (installWhenReady && update is UpdateState.Ready && !session.running) installUpdate()
            }
            HomeScreen(
                session = session,
                notice = notice(session),
                update = update,
                onUpdate = { installWhenReady = true; Updater.download(this) },
                onInstallUpdate = ::installUpdate,
                onUpdateLater = Updater::later,
                saved = saved,
                onSavedChange = { saved = it; store.save(it) },
                locate = ::locate,
                onStart = ::start,
                onStop = { MockService.stop(this) },
                onOpenLocationSettings = ::openLocationSettings,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        Updater.check(this)
    }

    override fun onResume() {
        super.onResume()
        if (block != null) block = findBlock() // The user may have just fixed it in Settings.
    }

    /** Installing closes the app, so it's only offered while the fake location is off. */
    private fun installUpdate() {
        installWhenReady = false
        Updater.install(this)
    }

    private fun start(point: GeoPoint, stableMode: Boolean) {
        block = findBlock()
        when (block) {
            Block.NO_LOCATION -> requestPermissions()
            Block.NOT_MOCK_APP -> Unit
            null -> MockService.start(this, point, stableMode)
        }
    }

    private suspend fun locate(): Located {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions()
            return Located.Problem.NO_PERMISSION
        }
        return findRealLocation(this)
    }

    private fun findBlock(): Block? {
        val appOps = getSystemService(AppOpsManager::class.java)
        return when {
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ->
                Block.NO_LOCATION
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), packageName) !=
                AppOpsManager.MODE_ALLOWED -> Block.NOT_MOCK_APP
            else -> null
        }
    }

    private fun notice(session: SessionState): Notice? = when {
        block == Block.NO_LOCATION -> Notice(
            "Elsewhere needs your location permission", "Open the app’s settings, tap Permissions, then Location, and turn on precise location.",
            "Open app settings",
        ) { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
        block == Block.NOT_MOCK_APP -> Notice(
            "One thing to set up first",
            "In Developer options, tap “Select mock location app” and pick Elsewhere.",
            "Open Developer options",
        ) { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
        session.notRestored.isNotEmpty() -> Notice(
            "Some settings didn’t go back",
            "Have a look at these in Location settings: ${session.notRestored.joinToString { it.label }}.",
            "Open Location settings", ::openLocationSettings,
        )
        session.error != null -> Notice(
            "Your fake location stopped", session.error, "Open Location settings", ::openLocationSettings,
        )
        else -> null
    }

    private val ManagedSetting.label
        get() = when (this) {
            ManagedSetting.WIFI_SCANNING -> "Wi-Fi scanning"
            ManagedSetting.BLUETOOTH_SCANNING -> "Bluetooth scanning"
            ManagedSetting.LOCATION_ACCURACY -> "Google Location Accuracy"
        }

    private fun openLocationSettings() = startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

    private fun recoverFromCrash() {
        MockEngine(this).stop()
        Thread { runCatching { createSettingsController(this).restoreAll() } }.start()
    }

    private fun requestPermissions() = permissions.launch(
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
        ),
    )
}
