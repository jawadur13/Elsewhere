# Elsewhere: Mock Location App Design Spec

- **Date:** 2026-12-22
- **Name:** Elsewhere (package `com.elsewhere.app`)
- **Status:** Approved by the user on 2026-12-22

## 1. Purpose

One Android app that sets a fake device location, plays back routes, and handles the related phone settings itself, so the user doesn't have to change several settings before and after every session.

Intended uses: privacy, testing location-dependent features, QA, and authorised security research.

### Target device

Redmi Note 11 Pro+ 5G, Android 13 (API 33), Xiaomi HyperOS 1.0.9.0.TKCINXM. This is the only device version 1 must support. Minimum SDK is 31.

### Out of scope for version 1

- Hiding the mock flag or bypassing mock-location detection
- Changing the IP address, or any VPN feature
- Floating joystick
- Routes that follow roads
- iOS, Play Store release, accounts, cloud sync, analytics

## 2. Features

### 2.1 Fixed location
- Choose a point by tapping the map, searching for a place, or pasting `latitude, longitude`.
- One Start/Stop button. Changing the point while running moves the mock location.
- Adjustable accuracy, altitude, and optional small GPS drift. Drift is off by default.

### 2.2 Routes
- Create a route by tapping points, or import a GPX file (tracks, routes, or waypoints) through the system file picker.
- Points are joined by straight lines.
- Set speed in km/h; play, pause, resume, stop, and loop.
- While paused, or after a non-looping route ends, the app keeps reporting the current point with zero speed until Stop.
- Changed in 0.6: a repeating route never jumps. It goes round again if it ends within 50 m of its start, and otherwise turns back.

### 2.3 Saved items
- Favourite places, the 20 most recent places, and named routes. Stored only on the phone.

### 2.4 Quick controls
- Ongoing notification showing the current state, with Stop, plus Pause/Resume for routes.
- Quick Settings tile that starts the last used place or stops the current session.

### 2.4b Auto stop timer (added in 0.6 at the user's request)
- Off by default; 15 min to 4 h. When the time is up, the session ends as with Stop and a notification says so.

### 2.5 Extra stable mode
Optional; off by default. On Start it turns off the settings below, and on Stop it restores their previous values:

1. Wi-Fi scanning
2. Bluetooth scanning
3. Google Location Accuracy

### 2.6 Setup screen
Shows a live status for each item, with a button to the closest settings screen:

- Developer options enabled (on this phone: tap **OS version** 7 times)
- This app selected as the mock location app
- Precise location and notification permissions
- Autostart on, and battery saver set to No restrictions. Where Android can't report the state, the user confirms it manually.
- Optional: advanced permission or Shizuku, for Extra stable mode

## 3. Architecture

Native Kotlin, Jetpack Compose, single activity, single Gradle module, separated by package.

| Unit | Responsibility | Depends on |
|---|---|---|
| `MockEngine` | Registers mock providers, publishes a location, and cleans up | Android LocationManager, Play Services fused location |
| `RoutePlayer` | Calculates position, bearing, and speed for a given elapsed time | Pure Kotlin only |
| `GpxParser` | Converts GPX to a list of points | XML parser only |
| `MockService` | Foreground service that owns the session and the one-second update loop | MockEngine, RoutePlayer, SettingsController |
| `SettingsController` | Reads, changes, and restores the 3 settings | A settings backend, SnapshotStore |
| `SnapshotStore` | Saves original setting values before any change | SharedPreferences, written synchronously |
| `PlacesRepository` | Favourites, recents, and routes | Room. In 0.6, saved and recent places are in `SavedPlacesStore` (SharedPreferences), which is enough for this amount of data |
| `PlaceSearch` | Finds places by name | OpenStreetMap Nominatim |
| `SetupChecker` | Reports setup status | Android system APIs |
| UI screens | Map, Saved, Route editor, Setup, Settings | View models only |

The map uses MapLibre with OpenStreetMap-based tiles from OpenFreeMap. No Google Maps key is needed. Required attribution is shown on the map.

### 3.1 Data flow
1. The UI sends a start command (a point or a route) to `MockService`.
2. If Extra stable mode is on, `SettingsController` saves the current values and then changes the settings.
3. `MockEngine` registers its providers.
4. About once a second, the service gets the current position and `MockEngine` publishes it to every source.
5. The service exposes its state, which the UI, notification, and tile all display.
6. On Stop, `MockEngine` removes its providers, then settings are restored.

### 3.2 Mock engine
- Publishes to the GPS, network, and fused providers, and to the Google Play Services fused client in mock mode.
- Every location has a current timestamp, elapsed real time, accuracy, altitude, speed, and bearing.
- If one source fails, the others continue and the UI names the failed source. If all fail, the session stops with an error.

### 3.3 Background operation
- Foreground service of type `location`, with a partial wake lock only while a session is active.
- Route position is calculated from elapsed real time, not by counting updates, so delayed updates don't slow the route.

### 3.4 Changing phone settings
Normal apps can't change these settings. The backends are tried in this order for each setting:

1. **Direct:** `WRITE_SECURE_SETTINGS`, granted once by ADB from the PC.
2. **Shizuku:** runs the equivalent shell command. Usually has to be started again after a reboot.
3. **Manual:** opens the closest settings screen on Start and reminds the user on Stop.

A change counts as successful only after it's read back or its effect is confirmed. Milestone 1 decides which backend each setting uses. Google Location Accuracy has no official control API and may remain manual.

The ADB setup can also select the app as the mock location app. On HyperOS it requires **USB debugging (Security settings)**, which may need a Mi account and SIM.

### 3.5 Restore safety
- Original values are saved before the first change and deleted only after a confirmed restore.
- An existing snapshot is never overwritten by a new session.
- If a snapshot remains after a crash or reboot, the app restores it at boot if HyperOS allows, otherwise at next launch.
- If a restore fails, the snapshot is kept and the app shows which settings need attention.

## 4. Error handling

| Situation | Behaviour |
|---|---|
| Not selected as mock location app | Start is blocked and Setup opens at that item |
| Permission missing or revoked | Session stops cleanly and explains what's needed |
| Shizuku not running | Session starts anyway, using manual fallback |
| No internet | Saved places, coordinates, and routes still work; search and new map tiles don't |
| Invalid coordinates or GPX | Clear message; nothing is saved or started |
| HyperOS kills the service | The next launch cleans up providers and restores settings |

## 5. Privacy

- No accounts, analytics, or ads.
- Network use is limited to map tiles and place search. Those services see the user's IP address and the areas viewed or searched.
- Search runs only on submit, at no more than one request per second, with a generic app identifier and no personal details.

## 6. Testing

- **Unit tests:** RoutePlayer, GpxParser, coordinate parsing, snapshot and restore logic with a fake backend.
- **Device tests:** on the target phone over USB. No emulator is required.

### Acceptance criteria
1. Google Maps shows the chosen fixed location.
2. Google Maps follows a route, and a 30-minute route continues with the screen off.
3. After Stop, Google Maps returns to the real location.
4. After Stop, all settings changed by the app have their original values.
5. After a forced stop during a session, the next launch restores those settings.
6. After initial setup, a normal session needs no visit to phone settings, except for any setting Milestone 1 proves can't be automated.

## 7. Milestones

1. **Feasibility build:** fixed location, plus tests of all 3 settings with each backend. Also tests whether Extra stable mode is needed at all. Findings are added to this spec before continuing.
2. **Main app:** map, search, saved places, foreground service, notification.
3. **Routes:** editor, playback, GPX import.
4. **Finish:** setup guide, Quick Settings tile, crash and reboot recovery, signed release APK.

## 8. Build environment

- Command-line build: JDK 17, Android SDK command-line tools, and the Gradle wrapper. Android Studio isn't required.
- The Windows user folder contains spaces, which can break Android tools. The SDK and Gradle cache go in a path without spaces, such as `D:\Android`.
- The release APK targets `arm64-v8a` only to reduce size. The signing key is stored outside the project and must be backed up, because updates need the same key.
