package com.elsewhere.app.settings

enum class ManagedSetting { WIFI_SCANNING, BLUETOOTH_SCANNING, LOCATION_ACCURACY }

interface SettingBackend {
    /** The value in effect, or null if it can't be read. */
    fun read(): Boolean?
    /** Returns true only when the new value is confirmed. */
    fun write(enabled: Boolean): Boolean
}

interface SnapshotStore {
    fun load(): Map<ManagedSetting, Boolean>
    /** Must be on disk before this returns. */
    fun save(values: Map<ManagedSetting, Boolean>)
}

class SettingsController(
    private val backends: Map<ManagedSetting, SettingBackend>,
    private val store: SnapshotStore,
) {
    /** Turns every setting off. Returns the ones the user must handle manually. */
    fun disableAll(): Set<ManagedSetting> {
        val current = backends.mapValues { it.value.read() }
        val readable = current.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
        // Values from an unfinished earlier session win: they are the real originals.
        store.save(readable + store.load())
        return backends.filter { (key, backend) ->
            when (current[key]) {
                null -> true
                false -> false
                true -> !backend.write(false)
            }
        }.keys
    }

    /** Restores saved values. Failed ones stay saved for a later retry and are returned. */
    fun restoreAll(): Set<ManagedSetting> {
        val remaining = store.load().filter { (key, original) ->
            val backend = backends[key]
            backend == null || (backend.read() != original && !backend.write(original))
        }
        store.save(remaining)
        return remaining.keys
    }
}
