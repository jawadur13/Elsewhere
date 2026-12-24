# Milestone 1 Findings

**Status: tests done, waiting for the review.** Only observed results are recorded here. Tested on 2026-12-23 and 2026-12-24 on the target phone (Android 13, HyperOS, build V816.0.9.0.TKCINXM). The Google Maps, Extra stable mode and crash tests below used the released version 0.6.

## Google Maps test (2026-12-24)

A 14-minute session in Tokyo with Extra stable mode off, and Wi-Fi scanning, Bluetooth scanning and Google Location Accuracy all on.

| Check | Result |
|---|---|
| Time to move | Maps showed Tokyo in the first clear picture, 6 seconds after pressing Start. That includes switching to Maps |
| Flicker back to the real location | None in 5 minutes with Maps open: 228 pictures, about 1.4 seconds apart, never more than 3 seconds |
| 5 minutes with the screen off | Still in Tokyo. The USB cable was out, and the phone had started saving power (light Doze). A reading every 5 to 6 seconds showed all sources still mocked and the session running |
| Maps after the screen was back on | Still in Tokyo when opened about a minute after unlocking. The first moment after unlocking wasn't recorded |
| Time to return after Stop | Maps showed the real location in the first clear picture, 5 seconds after pressing Stop |
| Failed sources | None |

A jump shorter than the gap between two pictures or readings would have been missed.

An earlier automated run on 0.3 went from On to Off without the script pressing Stop. Nothing like that happened in this session.

## Setting control

| Setting | Direct | Shell (Shizuku) | Proposed decision |
|---|---|---|---|
| Wi-Fi scanning | Works both ways: off on Start, on again after Stop. Confirmed by the Wi-Fi service | Works both ways | Direct |
| Bluetooth scanning | Works both ways, read back from the stored setting | Works both ways, read back from the stored setting | Direct |
| Google Location Accuracy | Not investigated | Not investigated | Manual |

`WRITE_SECURE_SETTINGS` and the mock location permission were both granted by ADB without being refused.

## Crash recovery: one bug found

The app was force-stopped during a session with Extra stable mode on, then opened again.

- While the app was dead, the phone stayed in Tokyo and both scanning settings stayed off. This lasts until the app is opened again.
- Opening the app turned both scanning settings back on and removed the fake GPS, network and fused sources.
- **Bug:** Google Maps stayed in Tokyo. Google's location service was still in mock mode more than a minute later. Pressing Start and then Stop fixed it.

**Cause:** `MockEngine.stop()` calls `setMockMode(false)`. In play-services-location 21.3.0 that call does nothing unless the same process turned mock mode on first, and a restarted app is a new process. Google's own log shows no "unmocked" entry until the Start and Stop.

**Likely fix, not tested yet:** when recovering from a crash, call `setMockMode(true)` and then `setMockMode(false)`.

Anything that kills the app during a session could cause this, possibly including installing an update. Only a force-stop was tested, once.

## Is Extra stable mode needed?

Not on this phone: there was no flicker with all 3 settings on. This was one session, indoors and standing still. Proposal: keep it as an option, off by default, for phones where the location jumps.

## Behaviour to review

Stop restores the values from when Start was pressed. If the user changes a scanning setting by hand during a session, Stop undoes that change. This happened in the first session.
