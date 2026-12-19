# Phase 325 — Wide landscape Drive visual check

## Goal and scope

The owner approved a visual-only check of the wide Drive layout on the existing Pixel 3a emulator. Baseline `dde2ece6bd9dcb52c84371ce5cc899eae8761be7`, clean worktree. Model GPT-6; exact build unavailable. No production code, dependency, permission, endpoint or saved app data changed. The emulator remained disconnected from the rover and NTRIP caster.

## Verification

- `scripts/Wait-AndroidEmulatorHealthy.ps1 -Serial emulator-5554 -Adb <Android SDK adb> -QuietSeconds 20` passed before and after the visual check: no new crash or ANR events in either 20-second observation. This checks the emulator, not the app's physical operation.
- Original emulator settings were `wm size`: physical 1080×2220 with no override; `wm density`: physical 440 with no override; system auto-rotation `1`, user rotation `1`, window rotation free. A temporary 2400×1600 override still chose the compact Drive branch, so the viewport was set to 2800×2000 to exercise the side-by-side branch. The first screenshot did not establish wide-branch coverage.
- At 2800×2000, the Drive screen displayed a map column on the left and an independently scrollable status/control column on the right. `Zenoh off · unverified`, `EMERGENCY STOP · UNAVAILABLE`, `DRIVE LOCKED · MONITORING ONLY`, disabled Forward/Reverse/Stop/Arm/Disarm/Set mode/Set speed controls, and `LOCKED · 12 REQUIRED` remained readable without visible overlap. Captures: `app/build/phase325-pixel3a-wide-drive.png`, `app/build/phase325-pixel3a-wide-drive-scroll.png`, and `app/build/phase325-pixel3a-wide-drive-scroll2.png` (ignored build artifacts).
- The emulator showed “Map not configured,” so this did not verify real map tiles or live telemetry. Follow-up inspection found both map-key properties present in the owner's `OneDrive/Desktop/mama_gcs/local.properties`, but this isolated checkout has no `local.properties` or map-key environment variable; its generated debug `BuildConfig` has an empty MapTiler key and `GOOGLE_MAPS_CONFIGURED=false`. Only presence flags were inspected, never values. This explains this test APK's placeholder and does not establish a map-rendering defect in a correctly configured build. The Rover status list still contains legacy aircraft-oriented `Throttle`, `Climb rate`, and `VFR_HUD altitude MSL` rows; these are a separate rover-specific usability follow-up, not a wide-layout failure.
- Restored `wm size` to no override, physical density 440, auto-rotation `1`, user rotation `1`, and free window rotation; verified with ADB. No physical phone, Cube, Jetson, ESP32, motor, NTRIP account, or live rover service was contacted.

## Result and next step

Wide landscape layout inspection passed for the disconnected state. This is a synthetic display check only. The protected deployed command writer and measured physical stop/RC handover evidence remain prerequisites for any app-driven movement. Review the legacy telemetry labels in a separately scoped rover UI phase.
