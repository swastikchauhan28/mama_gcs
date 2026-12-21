# Phase 333 — Zenoh-only app migration (in progress)

Date: 2026-12-21. Model: GPT-6; exact build unavailable.

## Goal and decision

The owner clarified that the current rover no longer uses ArduPilot/MAVLink, selected removal of the legacy Android implementation and features, and chose **Unavailable** for map, health and RTK values until a validated Zenoh adapter exists. This is a broad migration, so the first edit removes active legacy view-model initialization and normal customer navigation before deleting shared source. The alternative of relabelling the old data as Zenoh was rejected because it would imply a data path that does not exist. The trade-off is that existing Bluetooth NTRIP/RTCM forwarding and historical vehicle telemetry are unavailable in this migration. Revisit only after a reviewed Zenoh replacement and real receiver feedback exist.

## Trust boundary and current scope

- Android entry: `MainActivity` now supplies an empty `VehicleState` and starts the read-only Zenoh model, settings and local planning. Old vehicle, BLE, Classic and TCP view models are not created by the Activity.
- Visible shell: connection shortcut uses Zenoh receive status; map and Systems summary mark rover measurements unavailable. Normal tabs and cards no longer advertise old transport setup.
- The Zenoh report remains bounded, session-only and unverified. It is not mapped to vehicle state, map position, RTK, health or Drive authority. No publisher or command path was added.
- The old route implementations and protocol source still compile in this checkout. Their removal and test migration remain open; this edit does **not** satisfy complete source removal.

## Verification and remaining gates

- Starting revision `41fda15f3b3de89a23684cc881bfc8c447825dd6`, clean isolated worktree before edits.
- `:app:compileDebugKotlin --no-daemon --max-workers=1 --console=plain` passed after the first shell changes and again after the dashboard change. Gradle was run with `ANDROID_HOME` set to the installed SDK for the process only.
- Full gate attempt: `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug` ran; 673 JVM tests in 111 suites had 0 failures, 0 errors and 1 existing skip, and the debug APK built. Initial Android-test compilation failed because `StationShell` gained a positional parameter; the signature was corrected to an optional final parameter. A subsequent `:app:assembleDebugAndroidTest :app:lintDebug` compiled the Android-test APK, but lint produced no completion output for several minutes and was interrupted. Lint is **not passed**.
- Remaining: final build, full tests, lint, healthy emulator/phone visual inspection, stale navigation cleanup, dead-code removal, dependency and secret review. The Pixel 3a and Swastik_phone emulators had Android ANRs before app installation in the preceding check and cannot provide UI acceptance from those boots.
- Builder-reported installed launcher authentication is not independent app acceptance. The protected Zenoh stack is still reported stopped, and physical stop/RC tests remain outstanding. Keep Drive locked and do not release this work.

## Review and recovery

Review `MainActivity`, `StationShell`, `DashboardScreen`, `MoreScreen`, `CapabilityGuideScreen` and local planning copy. Confirm that no old source is presented as live Zenoh data. The starting revision above is a source recovery point, not a verified customer release. The owner requested a WIP commit and push on a separate branch; do not install it on an operator phone or run physical rover commands based on it.

## 2026-12-21 USB phone display addendum

The owner explicitly approved a data-preserving debug install on the USB phone and use of the Desktop project's private `local.properties` for this test build. The configuration was copied only for compilation, never displayed or committed, and removed afterward. The first phone capture was portrait despite the owner's landscape-only requirement. Decision: set `MainActivity` to landscape in the manifest. A phone-wide rotation setting would affect other apps and would not enforce this app's intended layout; a runtime orientation call adds another code path. The cost is that the app can no longer follow portrait rotation. Revisit only if the product requirement changes. No rover command, Zenoh peer or caster connection was used.

The revised `:app:assembleDebug --no-daemon --max-workers=1 --console=plain` passed (5 executed tasks, 39 up-to-date). `adb install -r` succeeded without clearing app data. The final A059 screenshots were 2392×1080 both before and after restoring the phone's original `accelerometer_rotation=1` and `user_rotation=0`. Direct inspection found the Google map rendering, `Zenoh off · unverified`, unavailable rover position and measurements, unavailable telemetry/mode/battery in Systems, and locked Drive controls with emergency stop marked unavailable. Ignored local evidence: `app/build/phase333-phone-landscape-after.png`, `phase333-phone-systems2.png`, `phase333-phone-drive.png`, and `phase333-phone-restored.png`. This is a single-phone disconnected display check, not live Zenoh/RTK or physical safety acceptance. The manifest fix and these records are a follow-up to checkpoint `786736d`.
