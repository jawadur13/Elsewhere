# Milestone 1 Findings

**Status: in progress.** Only observed results are recorded here. Tested on 2026-12-23 on the target phone (Android 13, HyperOS, build V816.0.9.0.TKCINXM).

## Google Maps test

| Check | Result |
|---|---|
| Maps moves to the mock location | Yes. The user saw the dot move to Tokyo |
| Time to move | Not measured |
| Flicker back to the real location | Not measured |
| Still mocked after 5 minutes with the screen off | Not tested |
| Time to return after Stop | Not measured |
| Failed sources | Not recorded |

The sessions so far lasted 1 min 49 s and 12 s, with Wi-Fi and Bluetooth scanning off for most of that time. The planned 10-minute test with all 3 settings on hasn't been run.

## Setting control

| Setting | Direct | Shell (Shizuku) | Decision |
|---|---|---|---|
| Wi-Fi scanning | Turning off works, confirmed by the Wi-Fi service. Turning on not yet seen | Not tested | Pending |
| Bluetooth scanning | Turning off works. Turning on not yet seen | Not tested | Pending |
| Google Location Accuracy | Not investigated | Not investigated | Pending |

`WRITE_SECURE_SETTINGS` and the mock location permission were both granted by ADB without being refused.

## Crash recovery

Not tested as planned. However, Fake Traveler had left the GPS, network and fused providers mocked while it wasn't running, and opening Elsewhere cleared all three.

## Is Extra stable mode needed?

Pending the 10-minute test.

## Behaviour to review

Stop restores the values from when Start was pressed. If the user changes a scanning setting by hand during a session, Stop undoes that change. This happened in the first session.
