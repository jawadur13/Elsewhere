# Elsewhere Build Plan: Milestone 1 and Roadmap

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an installable test app that sets a fixed fake location on the target phone, and find out which of the 3 phone settings can be switched automatically.

**Architecture:** A foreground service owns each session. It calls a mock engine, which publishes to every location source, and a settings controller, which saves, changes, and restores phone settings. The Milestone 1 screen is a plain test screen that Milestone 2 replaces; everything below the UI is kept.

**Tech Stack:** Kotlin 2.0.21, Android Gradle Plugin 8.7.3, Gradle 8.9, JDK 17, Jetpack Compose (BOM 2024.12.01), play-services-location 21.3.0, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-22-mock-location-app-design.md`

## Global Constraints

- App name `Elsewhere`; package `com.elsewhere.app`.
- Target device: Redmi Note 11 Pro+ 5G, Android 13 (API 33), HyperOS 1.0.9.0.TKCINXM. Minimum SDK 31.
- No mock-detection bypass, VPN or IP features, analytics, accounts, or ads.
- No Android Studio and no emulator. Test on the real phone over USB.
- SDK, JDK, and Gradle cache go in `D:\Android`, because the Windows user folder contains spaces.
- The PC has 16 GB RAM with little free. Keep the Gradle heap at 2 GB and 2 workers.
- Original setting values are saved before any change and deleted only after a confirmed restore.
- All project paths below are relative to the project root, so renaming the root folder is safe. The new name should not contain spaces.
- Commands are PowerShell. Dot-source `tools/env.ps1` in every new shell first.

## Why only Milestone 1 has code-level steps

The spec makes Milestone 1 a gate: its findings decide the settings backends and whether Extra stable mode is needed. Write a separate detailed plan for each later milestone when the previous one passes. The roadmap at the end fixes their scope.

## File Structure

| File | Responsibility |
|---|---|
| `tools/env.ps1` | Sets tool paths for the current shell |
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts` | Build configuration |
| `app/src/main/AndroidManifest.xml` | Permissions, activity, service |
| `app/src/main/java/com/elsewhere/app/core/GeoPoint.kt` | Coordinate type and parsing |
| `app/src/main/java/com/elsewhere/app/settings/SettingsController.kt` | Save, disable, and restore logic |
| `app/src/main/java/com/elsewhere/app/settings/AndroidSettings.kt` | Android implementations of the settings interfaces |
| `app/src/main/java/com/elsewhere/app/mock/MockEngine.kt` | Publishes mock locations |
| `app/src/main/java/com/elsewhere/app/mock/MockService.kt` | Session lifecycle and update loop |
| `app/src/main/java/com/elsewhere/app/MainActivity.kt` | Temporary test screen |
| `docs/findings/milestone-1.md` | Device test results |

---

### Task 1: Toolchain and a buildable empty app

**Files:**
- Create: `tools/env.ps1`, `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/elsewhere/app/MainActivity.kt`

**Interfaces:**
- Produces: `./gradlew.bat :app:assembleDebug` creating `app/build/outputs/apk/debug/app-debug.apk`

- [ ] **Step 1: Download the tools (about 500 MB before dependencies)**

Tell the user before starting: this downloads files and uses 4–6 GB on `D:` in total.

```powershell
$ProgressPreference = 'SilentlyContinue'
New-Item -ItemType Directory -Force D:\Android\dl, D:\Android\sdk\cmdline-tools | Out-Null
Invoke-WebRequest 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile D:\Android\dl\jdk.zip
Invoke-WebRequest 'https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip' -OutFile D:\Android\dl\cmdline.zip
Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile D:\Android\dl\gradle.zip
Expand-Archive D:\Android\dl\jdk.zip D:\Android\dl\jdk
Move-Item (Get-ChildItem D:\Android\dl\jdk -Directory | Select-Object -First 1).FullName D:\Android\jdk17
Expand-Archive D:\Android\dl\cmdline.zip D:\Android\dl\cmdline
Move-Item D:\Android\dl\cmdline\cmdline-tools D:\Android\sdk\cmdline-tools\latest
Expand-Archive D:\Android\dl\gradle.zip D:\Android\dl\gradle
```

If a URL no longer works, get the current one from the vendor's official download page.

- [ ] **Step 2: Create `tools/env.ps1`**

```powershell
$env:JAVA_HOME = 'D:\Android\jdk17'
$env:ANDROID_HOME = 'D:\Android\sdk'
$env:ANDROID_USER_HOME = 'D:\Android\user-home'
$env:GRADLE_USER_HOME = 'D:\Android\gradle-home'
New-Item -ItemType Directory -Force $env:ANDROID_USER_HOME, $env:GRADLE_USER_HOME | Out-Null
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\cmdline-tools\latest\bin;$env:Path"
```

If scripts are blocked, run `Set-ExecutionPolicy -Scope Process Bypass` in that shell.

- [ ] **Step 3: Install SDK packages**

The user must accept Google's SDK licences. Ask them first, then run:

```powershell
. .\tools\env.ps1
java -version
(1..20 | ForEach-Object { 'y' }) | sdkmanager.bat --licenses
sdkmanager.bat 'platform-tools' 'platforms;android-35' 'build-tools;34.0.0'
adb version
```

Expected: Java reports version 17 and adb prints its version.

- [ ] **Step 4: Create the build files**

`.gitignore`:
```gitignore
.gradle/
build/
local.properties
*.jks
*.keystore
keystore.properties
.kotlin/
```

`settings.gradle.kts`:
```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Elsewhere"
include(":app")
```

`build.gradle.kts`:
```kotlin
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
```

`gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
org.gradle.workers.max=2
org.gradle.caching=true
kotlin.compiler.execution.strategy=in-process
android.useAndroidX=true
android.nonTransitiveRClass=true
```

`app/build.gradle.kts`:
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.elsewhere.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.elsewhere.app"
        minSdk = 31
        targetSdk = 34
        versionCode = 1
        versionName = "0.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    testImplementation("junit:junit:4.13.2")
}
```

- [ ] **Step 5: Create the manifest and a minimal activity**

`app/src/main/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:label="Elsewhere"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`app/src/main/java/com/elsewhere/app/MainActivity.kt`:
```kotlin
package com.elsewhere.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Text("Elsewhere") }
    }
}
```

- [ ] **Step 6: Generate the wrapper and build**

```powershell
. .\tools\env.ps1
D:\Android\dl\gradle\gradle-8.9\bin\gradle.bat wrapper --gradle-version 8.9
.\gradlew.bat :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`, and `app/build/outputs/apk/debug/app-debug.apk` exists.

- [ ] **Step 7: Commit**

```powershell
git init
git add .
git commit -m "chore: set up Elsewhere Android project"
```

---

### Task 2: Coordinate parsing

**Files:**
- Create: `app/src/main/java/com/elsewhere/app/core/GeoPoint.kt`
- Test: `app/src/test/java/com/elsewhere/app/core/GeoPointTest.kt`

**Interfaces:**
- Produces: `data class GeoPoint(val latitude: Double, val longitude: Double)` and `fun parseCoordinates(text: String): GeoPoint?`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.elsewhere.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeoPointTest {
    @Test fun parsesCommaSeparated() =
        assertEquals(GeoPoint(35.6762, 139.6503), parseCoordinates(" 35.6762, 139.6503 "))

    @Test fun parsesSpaceSeparatedNegatives() =
        assertEquals(GeoPoint(-33.86, -151.2), parseCoordinates("-33.86 -151.2"))

    @Test fun acceptsLimits() =
        assertEquals(GeoPoint(-90.0, 180.0), parseCoordinates("-90,180"))

    @Test fun rejectsOutOfRange() {
        assertNull(parseCoordinates("90.1, 0"))
        assertNull(parseCoordinates("0, 180.1"))
    }

    @Test fun rejectsMalformedText() {
        listOf("", "35.6", "abc, 12", "1,2,3", "NaN, 0").forEach { assertNull(it, parseCoordinates(it)) }
    }
}
```

- [ ] **Step 2: Run it and confirm it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*GeoPointTest"`
Expected: compilation FAILS with unresolved reference `GeoPoint`.

- [ ] **Step 3: Implement**

```kotlin
package com.elsewhere.app.core

data class GeoPoint(val latitude: Double, val longitude: Double)

private val COORDINATES = Regex("""\s*(-?\d+(?:\.\d+)?)(?:\s*,\s*|\s+)(-?\d+(?:\.\d+)?)\s*""")

/** Parses "latitude, longitude" in decimal degrees. Returns null if it is malformed or out of range. */
fun parseCoordinates(text: String): GeoPoint? {
    val (lat, lon) = COORDINATES.matchEntire(text)?.destructured ?: return null
    val point = GeoPoint(lat.toDouble(), lon.toDouble())
    return point.takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
}
```

- [ ] **Step 4: Run the test again**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*GeoPointTest"`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```powershell
git add app/src
git commit -m "feat: parse coordinates"
```

---

### Task 3: Safe settings save and restore

**Files:**
- Create: `app/src/main/java/com/elsewhere/app/settings/SettingsController.kt`
- Test: `app/src/test/java/com/elsewhere/app/settings/SettingsControllerTest.kt`

**Interfaces:**
- Produces:
  - `enum class ManagedSetting { WIFI_SCANNING, BLUETOOTH_SCANNING, LOCATION_ACCURACY }`
  - `interface SettingBackend { fun read(): Boolean?; fun write(enabled: Boolean): Boolean }`
  - `interface SnapshotStore { fun load(): Map<ManagedSetting, Boolean>; fun save(values: Map<ManagedSetting, Boolean>) }`
  - `class SettingsController(backends: Map<ManagedSetting, SettingBackend>, store: SnapshotStore)` with `fun disableAll(): Set<ManagedSetting>` and `fun restoreAll(): Set<ManagedSetting>`; both return the settings that need manual attention

- [ ] **Step 1: Write the failing tests**

```kotlin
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
```

- [ ] **Step 2: Run them and confirm they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*SettingsControllerTest"`
Expected: compilation FAILS with unresolved reference `SettingBackend`.

- [ ] **Step 3: Implement**

```kotlin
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
```

- [ ] **Step 4: Run the tests again**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*SettingsControllerTest"`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```powershell
git add app/src
git commit -m "feat: save and restore phone settings safely"
```

---

### Task 4: Mock engine, service, and test screen

**Files:**
- Create: `app/src/main/java/com/elsewhere/app/settings/AndroidSettings.kt`, `app/src/main/java/com/elsewhere/app/mock/MockEngine.kt`, `app/src/main/java/com/elsewhere/app/mock/MockService.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/elsewhere/app/MainActivity.kt`

**Interfaces:**
- Consumes: `GeoPoint`, `parseCoordinates`, and everything Task 3 produces
- Produces:
  - `fun createSettingsController(context: Context): SettingsController`
  - `class MockEngine(context: Context)` with `fun start()`, `fun publish(point: GeoPoint)`, `fun stop()`, `val errors: Map<String, String>`, `val allFailed: Boolean`
  - `data class SessionState(val running: Boolean, val message: String)`
  - `MockService.state: StateFlow<SessionState>`, `MockService.start(context, point, stableMode)`, `MockService.stop(context)`

These classes are thin wrappers around Android APIs, so they are verified on the phone in Task 5.

- [ ] **Step 1: Create `AndroidSettings.kt`**

```kotlin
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
        check(editor.commit()) { "Could not save original settings" }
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
```

- [ ] **Step 2: Create `MockEngine.kt`**

```kotlin
package com.elsewhere.app.mock

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.SystemClock
import com.elsewhere.app.core.GeoPoint
import com.google.android.gms.location.LocationServices
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission") // The UI checks permission before starting the service.
class MockEngine(context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val google = LocationServices.getFusedLocationProviderClient(context)
    private val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.FUSED_PROVIDER,
    )
    private val failures = ConcurrentHashMap<String, String>()

    val errors: Map<String, String> get() = failures.toMap()
    val allFailed: Boolean get() = failures.size == providers.size + 1

    fun start() {
        failures.clear()
        val properties = ProviderProperties.Builder()
            .setHasAltitudeSupport(true)
            .setHasSpeedSupport(true)
            .setHasBearingSupport(true)
            .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
            .setAccuracy(ProviderProperties.ACCURACY_FINE)
            .build()
        providers.forEach { name ->
            attempt(name) {
                manager.addTestProvider(name, properties)
                manager.setTestProviderEnabled(name, true)
            }
        }
        attempt(GOOGLE) { google.setMockMode(true).addOnFailureListener { fail(GOOGLE, it) } }
    }

    fun publish(point: GeoPoint) {
        providers.filterNot(failures::containsKey).forEach { name ->
            attempt(name) { manager.setTestProviderLocation(name, location(name, point)) }
        }
        if (!failures.containsKey(GOOGLE)) attempt(GOOGLE) {
            google.setMockLocation(location(LocationManager.GPS_PROVIDER, point))
                .addOnFailureListener { fail(GOOGLE, it) }
        }
    }

    /** Safe to call when nothing is active, including after a crash. */
    fun stop() {
        runCatching { google.setMockMode(false) }
        providers.forEach { name -> runCatching { manager.removeTestProvider(name) } }
    }

    private fun location(provider: String, point: GeoPoint) = Location(provider).apply {
        latitude = point.latitude
        longitude = point.longitude
        accuracy = 5f
        altitude = 10.0
        speed = 0f
        bearing = 0f
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private inline fun attempt(name: String, action: () -> Unit) {
        try { action() } catch (e: Exception) { fail(name, e) }
    }

    private fun fail(name: String, e: Exception) {
        failures[name] = e.message ?: e.javaClass.simpleName
    }

    private companion object { const val GOOGLE = "google" }
}
```

- [ ] **Step 3: Create `MockService.kt`**

```kotlin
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
```

- [ ] **Step 4: Replace the manifest**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_MOCK_LOCATION"
        tools:ignore="MockLocation,ProtectedPermissions" />
    <uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_LOCATION" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.WRITE_SECURE_SETTINGS"
        tools:ignore="ProtectedPermissions" />

    <application
        android:label="Elsewhere"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <service
            android:name=".mock.MockService"
            android:exported="false"
            android:foregroundServiceType="location" />
    </application>
</manifest>
```

- [ ] **Step 5: Replace `MainActivity.kt`**

```kotlin
package com.elsewhere.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.elsewhere.app.core.parseCoordinates
import com.elsewhere.app.mock.MockEngine
import com.elsewhere.app.mock.MockService
import com.elsewhere.app.settings.createSettingsController

class MainActivity : ComponentActivity() {
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!MockService.state.value.running) recoverFromCrash()
        requestPermissions()
        setContent { MaterialTheme { Surface { TestScreen() } } }
    }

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

    private fun hasPreciseLocation() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Composable
    private fun TestScreen() {
        val state by MockService.state.collectAsState()
        var text by remember { mutableStateOf("35.6762, 139.6503") }
        var stable by remember { mutableStateOf(false) }
        val point = parseCoordinates(text)
        Column(Modifier.safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Text("Elsewhere: test build")
            OutlinedTextField(text, { text = it }, label = { Text("Latitude, longitude") }, isError = point == null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(stable, { stable = it }, enabled = !state.running)
                Text("Extra stable mode")
            }
            Button(
                enabled = point != null,
                onClick = {
                    if (hasPreciseLocation()) MockService.start(this@MainActivity, point!!, stable)
                    else requestPermissions()
                },
            ) { Text(if (state.running) "Move here" else "Start") }
            Button(enabled = state.running, onClick = { MockService.stop(this@MainActivity) }) { Text("Stop") }
            Button(onClick = { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }) {
                Text("Developer options")
            }
            Button(onClick = { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                Text("Location settings")
            }
            Text(state.message)
        }
    }
}
```

- [ ] **Step 6: Build and run all unit tests**

Run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```powershell
git add app/src
git commit -m "feat: add mock location service and test screen"
```

---

### Task 5: Phone tests and findings

**Files:**
- Create: `docs/findings/milestone-1.md`
- Modify: `docs/superpowers/specs/2026-12-22-mock-location-app-design.md` (sections 2.5 and 3.4), `CLAUDE.md` (status)

**Interfaces:**
- Consumes: the debug APK from Task 4
- Produces: a decision for each setting (direct, Shizuku, or manual), and whether Extra stable mode is needed

The user must be present with the phone. Before starting, ask them to pause Google Maps Timeline and location sharing, and to stop Fake Traveler.

- [ ] **Step 1: Prepare the phone (user)**

1. Settings → About phone → tap **OS version** 7 times.
2. Developer options → turn on **USB debugging**, **Install via USB**, and **USB debugging (Security settings)**. Xiaomi may ask for a Mi account and SIM.
3. Connect by USB and accept the prompt on the phone.

Run: `adb devices`
Expected: one entry with the state `device`.

- [ ] **Step 2: Install and grant access**

```powershell
. .\tools\env.ps1
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell appops set com.elsewhere.app android:mock_location allow
adb shell pm grant com.elsewhere.app android.permission.WRITE_SECURE_SETTINGS
adb shell dumpsys package com.elsewhere.app | Select-String WRITE_SECURE_SETTINGS
```

Expected: the last command includes `granted=true`. If `appops` is refused, select Elsewhere under Developer options → Select mock location app. If `pm grant` is refused, recheck USB debugging (Security settings).

- [ ] **Step 3: Test the location with all 3 settings left on**

With Extra stable mode off, start at `35.6762, 139.6503` and open Google Maps. Watch for 10 minutes, including 5 with the screen off. Record how long the dot took to move, any flicker back, and any failed sources. Press Stop and record how long the real location took to return.

- [ ] **Step 4: Record the current settings, then test the switches in the app**

```powershell
adb shell settings get global wifi_scan_always_enabled
adb shell settings get global ble_scan_always_enabled
```

Make sure both scanning settings are on in Location settings. Start with Extra stable mode on, then check that the phone's own settings screen shows both off. Press Stop and check that both are on again. The app message should list only `LOCATION_ACCURACY` as manual.

- [ ] **Step 5: If Wi-Fi scanning didn't switch, test the shell route**

Shizuku started by ADB has the same access as `adb shell`, so this shows whether Shizuku would work without adding it yet.

```powershell
adb shell cmd wifi help | Select-String scan-always
adb shell cmd wifi set-scan-always-available disabled
adb shell cmd wifi set-scan-always-available enabled
```

Check the settings screen after each command. End with the original value.

- [ ] **Step 6: Investigate Google Location Accuracy**

Find what changes when the user switches it by hand:

```powershell
$out = "$env:TEMP\elsewhere-probe"; New-Item -ItemType Directory -Force $out | Out-Null
function Save-Settings($name) {
    foreach ($ns in 'global','secure','system') { adb shell settings list $ns | Set-Content "$out\$name-$ns.txt" }
    adb shell content query --uri content://com.google.settings/partner | Set-Content "$out\$name-google.txt"
}
Save-Settings before
```

Ask the user to turn Location Accuracy off, then:

```powershell
Save-Settings after
foreach ($ns in 'global','secure','system','google') { Compare-Object (Get-Content "$out\before-$ns.txt") (Get-Content "$out\after-$ns.txt") }
```

If a setting clearly tracks the switch, try writing its original value back once from `adb shell`, and check the settings screen. If access is denied or nothing tracks it, the decision is **manual**. Don't work around the denial. Have the user turn it back on, then delete `$out`, because the dumps contain device details and must not be committed.

- [ ] **Step 7: Test crash recovery**

Start with Extra stable mode on, then run `adb shell am force-stop com.elsewhere.app`. Reopen the app. Both scanning settings should return to on, and Maps should return to the real location.

- [ ] **Step 8: Write the findings and stop for review**

Create `docs/findings/milestone-1.md` with this structure, filled with observed results only:

```markdown
# Milestone 1 Findings

## Google Maps test (all settings on)
Time to move / flicker / screen-off result / time to return after Stop / failed sources

## Setting control
| Setting | Direct | Shell (Shizuku) | Decision |
|---|---|---|---|

## Crash recovery

## Is Extra stable mode needed?
```

Update spec sections 2.5 and 3.4 and the status in `CLAUDE.md` to match.

```powershell
git add docs CLAUDE.md
git commit -m "docs: record milestone 1 findings"
```

Show the user the findings before planning Milestone 2.

---

## Roadmap (one detailed plan each, after the previous milestone passes)

### Milestone 2: Main app
- Scope: MapLibre map with OpenFreeMap tiles and attribution, tap to choose, Nominatim search, coordinate entry, favourites and 20 recents in Room, accuracy/altitude/drift controls, full notification.
- Replaces the test screen; keeps the engine, service, and settings code.
- Passes when: spec acceptance criteria 1, 3, and 4 are met using the real interface.

### Milestone 3: Routes
- Scope: `RoutePlayer` (test first), route editor, saved routes, speed, pause, loop, `GpxParser` (test first), GPX file import, Pause/Resume in the notification.
- Passes when: a 30-minute route plays in Google Maps with the screen off (criterion 2).

### Milestone 4: Finish
- Scope: guided setup screen, HyperOS Autostart and battery steps, Quick Settings tile, Shizuku backend only if Milestone 1 showed it's needed, restore after reboot, app icon, signed and shrunk `arm64-v8a` release APK.
- The debug build must be uninstalled before the release build is installed, because their signatures differ. Repeat the ADB grant afterwards.
- Passes when: all 6 acceptance criteria pass on the release APK.
