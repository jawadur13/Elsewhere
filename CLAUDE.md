# Elsewhere: Android mock location app

An all-in-one Android app that sets a fake location, plays routes, and switches the related phone settings itself. It is **not a VPN**; the original folder name "VPN" was random.

## Read first
1. `docs/PROJECT-CONTEXT.md`: what was discussed and decided, and why
2. `docs/superpowers/specs/2026-12-22-mock-location-app-design.md`: approved design
3. `docs/superpowers/plans/2026-12-22-elsewhere-build-plan.md`: build plan

## Current status (2026-12-22)
- Design and spec: approved by the user. Name: approved.
- Build plan: written. The user hasn't yet reviewed it or chosen how to run it.
- Nothing is installed, no code exists, and git isn't initialised.
- **Next step:** get the user's go-ahead on the plan, then start Milestone 1, Task 1.

Update this section whenever a task or milestone finishes.

## Rules
- Tell the user before large downloads or installs. Tools go in `D:\Android`, not the user folder, because its path contains spaces.
- No Android Studio or emulator. Test on the user's phone over USB.
- Don't add mock-detection bypass, VPN, or IP features.
- Milestone 1 findings must be reviewed with the user before Milestone 2 is planned.
- Don't promise that Google Location Accuracy can be automated. It's unproven.
- Explain things to the user in plain language with exact tap-by-tap phone steps.
