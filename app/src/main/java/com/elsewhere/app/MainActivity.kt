package com.elsewhere.app

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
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
import com.elsewhere.app.core.Route
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.SetupStatus
import com.elsewhere.app.core.SetupStep
import com.elsewhere.app.core.visiting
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
    private val places by lazy { SavedPlacesStore(this) }
    private var saved by mutableStateOf(emptyList<SavedPlace>())
    private var recent by mutableStateOf(emptyList<SavedPlace>())
    private var setup by mutableStateOf(SetupStatus())
    private var setupOpen by mutableStateOf(false)
    private var installWhenReady = false
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
        setup = readSetup()
        // After two refusals Android stops asking, and only the app's settings can change it.
        val refused = answers.filterValues { !it }.keys - Manifest.permission.ACCESS_COARSE_LOCATION
        if (refused.any { !shouldShowRequestPermissionRationale(it) }) openAppSettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        if (!MockService.state.value.running) recoverFromCrash()
        saved = places.load()
        recent = places.loadRecent()
        setup = readSetup()
        setupOpen = savedInstanceState?.getBoolean("setupOpen") ?: !setup.ready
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
                setup = setup.takeIf { setupOpen },
                onSetupStep = ::doStep,
                onSetupOpen = { setupOpen = it },
                saved = saved,
                onSavedChange = { saved = it; places.save(it) },
                recent = recent,
                onRecentChange = { recent = it; places.saveRecent(it) },
                locate = ::locate,
                onStart = ::start,
                onPause = { MockService.pauseOrResume(this) },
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
        setup = readSetup() // The user may have just changed something in Settings.
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("setupOpen", setupOpen)
    }

    /** Installing closes the app, so it's only offered while the fake location is off. */
    private fun installUpdate() {
        installWhenReady = false
        Updater.install(this)
    }

    /** Opens the setup guide instead if the phone isn't ready. */
    private fun start(place: SavedPlace, route: Route?, stableMode: Boolean, stopAfterMinutes: Int): Boolean {
        setup = readSetup()
        if (!setup.ready) {
            setupOpen = true
            return false
        }
        if (route == null) {
            recent = recent.visiting(place.point, place.name)
            places.saveRecent(recent)
        }
        MockService.start(this, place.point, route, stableMode, stopAfterMinutes)
        return true
    }

    private suspend fun locate(): Located {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            askForLocation()
            return Located.Problem.NO_PERMISSION
        }
        return findRealLocation(this)
    }

    private fun readSetup(): SetupStatus {
        val appOps = getSystemService(AppOpsManager::class.java)
        fun has(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        return SetupStatus(
            location = has(Manifest.permission.ACCESS_FINE_LOCATION),
            developerOptions = Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1,
            mockApp = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, Process.myUid(), packageName) ==
                AppOpsManager.MODE_ALLOWED,
            notifications = getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
            battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
            stableMode = has(Manifest.permission.WRITE_SECURE_SETTINGS),
        )
    }

    private fun doStep(step: SetupStep) = when (step) {
        SetupStep.LOCATION -> askForLocation()
        SetupStep.DEVELOPER_OPTIONS -> startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
        SetupStep.MOCK_APP -> startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        SetupStep.NOTIFICATIONS ->
            if (Build.VERSION.SDK_INT >= 33) permissions.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) else openAppSettings()
        SetupStep.BATTERY -> openAppSettings()
        SetupStep.STABLE_MODE -> startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jawadur13/Elsewhere#extra-stable-mode-optional")),
        )
    }

    private fun askForLocation() = permissions.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
    )

    private fun openAppSettings() =
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

    private fun notice(session: SessionState): Notice? = when {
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
}
