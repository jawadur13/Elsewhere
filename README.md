# Elsewhere

A free, open source fake GPS (mock location) app for Android. It sets your phone's location to anywhere you choose, for testing apps and for privacy.

**[Download Elsewhere.apk](https://github.com/jawadur13/Elsewhere/releases/latest/download/Elsewhere.apk)** (version 0.6, 12 MB, Android 12 or newer)

Website: [elsewhere.jawadurrafid.com](https://elsewhere.jawadurrafid.com)

This is an early test build. It has only been tried on one phone, a Redmi Note 11 Pro+ 5G with Android 13.

## What it does

- Sets a fixed location: search for a place, pick it on a map, choose a built-in city, or type coordinates.
- Follows a route at the speed you choose, from walking to driving. You can pause it or let it repeat.
- Stops by itself after a set time, if you want.
- Saves places with a name. You can also save where you really are, then pick it later with one tap. The last 20 places you used are kept too.
- Colours the screen like the sky at the chosen place: day, dusk or night.
- Stops from the app or from its notification.
- Has an optional **Extra stable mode** that pauses Wi-Fi and Bluetooth scanning until you stop.

Saved places stay on your phone. The app uses the internet for three things, and each service can see your IP address:

- The map comes from [OpenFreeMap](https://openfreemap.org), which also sees the area you look at.
- Place search uses OpenStreetMap's [Nominatim](https://nominatim.org), which also sees what you search for.
- New versions of the app come from GitHub.

## Install

1. Open the download link on your phone, then open the downloaded file. If Android asks, allow your browser to install apps.
2. Open Elsewhere. The setup guide takes you through the rest:
   - Allow precise location.
   - Turn on Developer options: open **Settings > About phone** and tap **Build number** 7 times. On Xiaomi phones, tap **OS version** or **MIUI version** instead.
   - In **Developer options**, tap **Select mock location app** and choose **Elsewhere**.

## Use

1. Choose a city or a saved place, tap **Pick on map** to search or move the map, or type coordinates. To save a place with a name, tap **Add place**.
2. Tap **Start**. Your phone now reports that place.
3. Tap **Stop** to go back to your real location.

To rename or remove a saved place, press and hold it.

To move along a route, tap **Make a route**, tap dots on the map, choose a speed, and tap **Start moving**. You move in straight lines between the dots, not along roads.

### Updates

When a new version is out, Elsewhere shows a popup when you open it, as long as the fake location is off. Tap **Update**, then confirm on Android's install screen. The first time, Android also asks you to let Elsewhere install apps. Your saved places stay.

Version 0.4 can't update itself, and newer versions are signed with a different key. If you have 0.4, uninstall it first and then install the new version. That deletes the places you saved in 0.4.

### Extra stable mode (optional)

This needs a one-time permission from a computer with [ADB](https://developer.android.com/tools/adb):

```
adb shell pm grant com.elsewhere.app android.permission.WRITE_SECURE_SETTINGS
```

On Xiaomi phones, first turn on **USB debugging (Security settings)** in Developer options. Without this permission, the rest of the app still works.

## Good to know

- Apps can tell that the location is a mock one, and Elsewhere doesn't hide it. Some apps may refuse to work.
- Your IP address doesn't change. This isn't a VPN.
- Google Maps Timeline and location sharing may record or show the fake location. Pause them first if that matters to you.
- The longest measured session so far is 14 minutes, 5 of them with the screen off.
- If your phone closes Elsewhere while the fake location is on, Google Maps may stay at the fake place. Open Elsewhere, press **Start**, then **Stop**.

## Build it yourself

You need JDK 17 and Android SDK platform 35.

```
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows, use `.\gradlew.bat`. The APK is written to `app/build/outputs/apk/debug/`.

## Contributing

Bug reports, ideas and code are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md). To report a security problem, see [SECURITY.md](SECURITY.md).

## Licence

Elsewhere is open source under the [MIT License](LICENSE).

The Gabarito and Figtree fonts keep their own licence, the SIL Open Font License. The texts are in [docs/licenses](docs/licenses).

The map is drawn with [MapLibre](https://maplibre.org), using tiles from OpenFreeMap © OpenMapTiles and data from [OpenStreetMap](https://www.openstreetmap.org/copyright).
