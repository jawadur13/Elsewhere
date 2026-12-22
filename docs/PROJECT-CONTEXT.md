# Project Context

Record of the planning conversation on 2026-12-22, so a new session can continue without it.

## What the user wants
- Location spoofing for legitimate use: privacy, testing location-dependent features, QA, security research.
- One APK containing all the options, instead of a separate mock app plus repeated trips through phone settings.
- The main check: after setting a location in the app, Google Maps should show it.

## The problem with their current app
They use **Fake Traveler** from Google Play. Each session it tells them to turn off three settings, which they must then turn back on by hand:
1. Wi-Fi scanning
2. Bluetooth scanning
3. Google Location Accuracy

They want Elsewhere to control all three from inside the app.

## Decisions

| Topic | Decision | Reason |
|---|---|---|
| Name | Elsewhere (`com.elsewhere.app`) | User approved. Name availability wasn't checked |
| Movement | Fixed location + routes | User chose option B; the floating joystick is excluded |
| Technology | Native Kotlin + Jetpack Compose | Direct access to location APIs, small APK, reliable in background |
| Map | OpenStreetMap data through MapLibre | No Google Maps key |
| Phone settings | Turn off on Start, restore on Stop | User requirement. Offered as "Extra stable mode", because mocking Google's fused location may make it unnecessary |
| Detection bypass | Excluded | Not needed for the stated uses |
| Testing | Real phone over USB | An emulator uses too much RAM and disk, and can't show HyperOS behaviour |

## What the user has been told
- Android doesn't let an app select itself as the mock location app. It takes a one-time manual step or an ADB command.
- Automatic switching needs a one-time permission from the PC. Shizuku may be needed for Wi-Fi scanning on Android 13, and usually has to be restarted after a reboot.
- Google Location Accuracy may have to stay manual.
- Google Maps should follow the mock location, possibly with a few seconds' delay or occasional flicker. Some other apps detect mock locations.
- The app doesn't change the IP address. Google Timeline and location sharing may record or show the fake location, so pause them while testing.
- Some banking apps may complain while Developer options is on.
- Routes join points with straight lines, not along roads.

## Phone
- Redmi Note 11 Pro+ 5G, Android 13 (TKQ1.221114.001), HyperOS 1.0.9.0.TKCINXM, security update 2024-12-01
- Developer options: tap **OS version** 7 times in About phone
- Needs USB debugging and USB debugging (Security settings), possibly with a Mi account and SIM
- Needs Autostart on and battery saver set to No restrictions

## PC (checked 2026-12-22)
- Windows 11 Pro, i5-1135G7 (4 cores, 8 threads), 15.7 GB RAM with 1.9 GB free at the time
- Free disk: C: 25 GB, D: 12 GB, P: 6 GB
- Java, ADB, Gradle, and Flutter weren't on the PATH, and no Android SDK was found in the default location. Node.js is installed.

## Estimates given
- APK 15–30 MB; installed 50–100 MB; with map cache 100–200 MB
- PC: 4–6 GB disk, 1.5–3 GB download, 2–4 GB RAM during builds
