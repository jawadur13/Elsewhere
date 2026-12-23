# Elsewhere: Android mock location app

An all-in-one Android app that sets a fake location, plays routes, and switches the related phone settings itself. It is **not a VPN**; the original folder name "VPN" was random.

## Read first
1. `docs/PROJECT-CONTEXT.md`: what was discussed and decided, and why
2. `docs/superpowers/specs/2026-12-22-mock-location-app-design.md`: approved design
3. `docs/superpowers/plans/2026-12-22-elsewhere-build-plan.md`: build plan

## Current status (2026-12-23)
- Design and spec: approved by the user. Name: approved.
- Build plan: approved by the user. Tasks run one after another in the main session.
- Milestone 1, Tasks 1–4: done and committed. The tools are in `D:\Android`.
- Task 5 (phone tests): in progress. Google Maps follows the mock location. See `docs/findings/milestone-1.md` for what is still untested.
- Redesign (version 0.2): the user chose design A, "The sky over there" (`docs/design/redesign-options/A-sky.png`). It builds and all 24 unit tests pass, but it hasn't been seen on the phone yet. Map and search are still Milestone 2.
- **Next step:** install 0.2 on the phone, check how it looks, then finish the Task 5 tests.
- Build command: `. .\tools\env.ps1`, then `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline --configuration-cache -q`. Leave out `--offline` after changing dependencies.

Update this section whenever a task or milestone finishes.

## Rules
- Never create artifacts or send anything off the user's PC until they say so. Show designs and documents as local files.
- Tell the user before large downloads or installs. Tools go in `D:\Android`, not the user folder, because its path contains spaces.
- No Android Studio or emulator. Test on the user's phone over USB.
- Don't add mock-detection bypass, VPN, or IP features.
- Milestone 1 findings must be reviewed with the user before Milestone 2 is planned.
- Don't promise that Google Location Accuracy can be automated. It's unproven.
- Explain things to the user in plain language with exact tap-by-tap phone steps.
