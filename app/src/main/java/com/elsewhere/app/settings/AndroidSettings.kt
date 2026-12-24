package com.elsewhere.app.settings

import android.content.ContentResolver
import android.content.Context
import android.net.wifi.WifiManager
import android.provider.Settings

/** Writes a global setting. Needs WRITE_SECURE_SETTINGS, granted once by ADB. */
class GlobalSettingBackend(
    private val resolver: ContentResolver,
    private val key: String,
    private val effective: () -> Boolean?,
) : SettingBackend {
    override fun read(): Boolean? = runCatching(effective).getOrNull()

    override fun write(enabled: Boolean): Boolean {
        val written = runCatching { Settings.Global.putInt(resolver, key, if (enabled) 1 else 0) }.getOrDefault(false)
        if (!written) return false
        repeat(10) {
            if (read() == enabled) return true
            Thread.sleep(100)
        }
        return false
    }
}

/** Google offers no API for this setting, so the user is asked to handle it. */
object ManualBackend : SettingBackend {
    override fun read(): Boolean? = null
    override fun write(enabled: Boolean) = false
}

class PreferencesSnapshotStore(context: Context) : SnapshotStore {
    private val prefs = context.getSharedPreferences("settings_snapshot", Context.MODE_PRIVATE)

    override fun load() = ManagedSetting.entries
        .filter { prefs.contains(it.name) }
        .associateWith { prefs.getBoolean(it.name, false) }

    override fun save(values: Map<ManagedSetting, Boolean>) {
        val editor = prefs.edit().clear()
        values.forEach { (key, value) -> editor.putBoolean(key.name, value) }
        check(editor.commit()) { "Elsewhere couldn’t note down your scanning settings, so it didn’t start." }
    }
}

@Suppress("DEPRECATION")
fun createSettingsController(context: Context): SettingsController {
    val app = context.applicationContext
    val resolver = app.contentResolver
    val wifi = app.getSystemService(WifiManager::class.java)
    return SettingsController(
        mapOf(
            // Asks the Wi-Fi service itself: the stored value alone may not be in effect on Android 13.
            ManagedSetting.WIFI_SCANNING to
                GlobalSettingBackend(resolver, "wifi_scan_always_enabled") { wifi.isScanAlwaysAvailable },
            ManagedSetting.BLUETOOTH_SCANNING to
                GlobalSettingBackend(resolver, "ble_scan_always_enabled") {
                    Settings.Global.getInt(resolver, "ble_scan_always_enabled") == 1
                },
            ManagedSetting.LOCATION_ACCURACY to ManualBackend,
        ),
        PreferencesSnapshotStore(app),
    )
}
