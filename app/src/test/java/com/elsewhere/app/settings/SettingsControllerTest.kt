package com.elsewhere.app.settings

import com.elsewhere.app.settings.ManagedSetting.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsControllerTest {
    private class FakeBackend(var value: Boolean?, var writable: Boolean = true) : SettingBackend {
        override fun read() = value
        override fun write(enabled: Boolean): Boolean {
            if (writable) value = enabled
            return writable
        }
    }

    private class FakeStore : SnapshotStore {
        var values: Map<ManagedSetting, Boolean> = emptyMap()
        override fun load() = values
        override fun save(values: Map<ManagedSetting, Boolean>) { this.values = values }
    }

    private val store = FakeStore()

    @Test fun disablesThenRestoresOriginalValues() {
        val wifi = FakeBackend(true)
        val bluetooth = FakeBackend(false)
        val controller = SettingsController(mapOf(WIFI_SCANNING to wifi, BLUETOOTH_SCANNING to bluetooth), store)

        assertTrue(controller.disableAll().isEmpty())
        assertEquals(false, wifi.value)
        assertTrue(controller.restoreAll().isEmpty())

        assertEquals(true, wifi.value)
        assertEquals(false, bluetooth.value)
        assertTrue(store.values.isEmpty())
    }

    @Test fun secondStartKeepsTheFirstSnapshot() {
        val wifi = FakeBackend(true)
        val controller = SettingsController(mapOf(WIFI_SCANNING to wifi), store)
        controller.disableAll()
        controller.disableAll()
        controller.restoreAll()
        assertEquals(true, wifi.value)
    }

    @Test fun savesBeforeWriting() {
        val backend = object : SettingBackend {
            override fun read() = true
            override fun write(enabled: Boolean): Boolean {
                assertEquals(mapOf(WIFI_SCANNING to true), store.values)
                return true
            }
        }
        SettingsController(mapOf(WIFI_SCANNING to backend), store).disableAll()
    }

    @Test fun failedRestoreKeepsSnapshotForRetry() {
        val wifi = FakeBackend(true)
        val controller = SettingsController(mapOf(WIFI_SCANNING to wifi), store)
        controller.disableAll()
        wifi.writable = false
        assertEquals(setOf(WIFI_SCANNING), controller.restoreAll())
        wifi.writable = true
        assertTrue(controller.restoreAll().isEmpty())
        assertEquals(true, wifi.value)
    }

    @Test fun reportsUnreadableAndUnwritableSettings() {
        val controller = SettingsController(
            mapOf(WIFI_SCANNING to FakeBackend(true, writable = false), LOCATION_ACCURACY to FakeBackend(null)),
            store,
        )
        assertEquals(setOf(WIFI_SCANNING, LOCATION_ACCURACY), controller.disableAll())
    }
}
