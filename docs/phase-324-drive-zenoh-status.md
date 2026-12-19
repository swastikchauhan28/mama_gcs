# Phase 324 — Read-only Zenoh status on Drive

## Goal and scope

The owner approved a bounded Drive UI phase: show the same unverified Zenoh receive status already shown on Operate and open the existing Zenoh details page when tapped. D-324-01 records the decision drafted before code. Baseline `22146bdd293423e3c6c8eea96b40789441b7de03`, clean isolated worktree. Model GPT-6; exact build unavailable.

The existing Activity-owned `RoverZenohTelemetryViewModel.state` is collected once in `MamaGcsApp`. Its `RoverZenohUiState` has session/opening flags, a local monotonic receipt time and bounded parser report; this phase adds no new state, storage, queue or network subscriber. `MamaGcsApp` passes the same immutable snapshot to `DashboardScreen` and `ControlScreen`. Both use one read-only status-label function and chip, while Drive uses its own test tag. The chip opens the pre-existing `rover-zenoh` route. No connection attempt occurs on tap. The existing status clock refreshes at 250 ms while the session is open; existing receive-age rules show recent through 1,000 ms, stale through 2,500 ms, then silent. This is a receipt indicator, not a component-health or control-authority indicator.

The trust boundary remains explicit: a local Zenoh receipt is unverified, cannot populate the MAVLink `VehicleState`, and cannot satisfy `DriveSafetyGate`. `ControlScreen` still calls `DriveSafetyGate.assess()` with default-false evidence and renders disabled movement, arm and stop actions. The existing global badge continues to describe the separate MAVLink feed. There is no new permission, dependency, endpoint, credential, command publisher, persistence or rover configuration.

## Verification and limits

- With process-local `ANDROID_HOME=C:\Users\swastik\AppData\Local\Android\Sdk`, `./gradlew.bat :app:testDebugUnitTest --tests 'com.mamadrones.gcs.presentation.screens.RoverZenohStatusLabelTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed in 1m 31s (88 tasks: 21 executed, 67 up-to-date). Two focused JVM cases cover off/opening/waiting and recent/stale/silent labels at deterministic receipt ages.
- The existing Pixel 3a emulator passed 20-second Android boot/window/crash/ANR checks before and after. `adb install -r` succeeded for the rebuilt debug and androidTest APKs without clearing data. `RoverZenohTelemetryTest#driveShowsUnverifiedReceiveStatusWithoutUnlockingCommands` passed (1 test): off and recent labels, details callback and a disabled Forward action using synthetic state. This is targeted coverage, not a full suite or physical test.
- Visual inspection at 2220×1080 landscape showed the Drive chip fully readable as `Zenoh off · unverified`, above the unavailable emergency stop and locked panel. Tapping it opened the existing receive-only Zenoh details page and left the session disconnected. Ignored captures: `app/build/phase324-pixel3a-drive.png` and `app/build/phase324-pixel3a-zenoh-details.png`. The original free rotation and system settings 1/0 were restored; the test-started emulator was stopped.
- Final diff review and `git diff --check` found no command publisher, new endpoint, permission, dependency, credential, persistence or bypass of `DriveSafetyGate`. No physical phone, rover, caster, motor or live network peer was contacted. The keyless test APK showed no map tiles, so imagery layout was outside this check.

Synthetic receipt age verifies status copy and navigation only. It cannot prove rover identity, command authority, physical stop or customer readiness. A recent unverified chip may coexist with a disconnected MAVLink badge, because they describe separate inputs. The Pixel 3a check covered the compact landscape branch; the wider side-column branch compiled but was not visually inspected in this phase.

## Recovery and next step

Rollback is a reviewed inverse of this UI route/label addition, its tests and documentation; no app-data migration exists. The baseline is a source recovery reference, not a verified customer release. The protected deployed command protocol and measured physical-stop evidence remain separate gates before any live Drive sender.
