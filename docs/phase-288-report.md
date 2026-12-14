# Phase 288 — Phone-connected Robot Health dashboard

## Scope and baseline

Owner approved a landscape dashboard with existing battery/sensor/GPS/link evidence and a bounded session-only timeline. Rover has phone-only connectivity. Baseline f3d236c; unrelated edits and Phase 287 verification-record updates were preserved. Model gpt-6-astra. Decision D-288-01.

## Execution path and ownership

Existing selected-source MAVLink reception → VehicleState → activity DashboardViewModel → RobotHealthMonitor sampled each second → RobotHealthSnapshot → MamaGcsApp health route → RobotHealthScreen. Systems now labels the destination Robot health. Detailed evidence retains the prior HealthScreen. No parser, source filter, transport, command or hardware parameter changed.

The observer is owned by the activity ViewModel so navigation does not reset history. Process death discards it; a new active diagnostics session or selected source resets history. Disconnection retains the last readings with stale labels and records observed state transitions. Timing uses elapsed time for recency/rate and local wall time for event labels. Sampling can miss changes between samples or while Android suspends the process.

## Data and boundaries

Snapshot has at most 16 battery cards plus connection, sensors/software and GPS. Events are fixed-category descriptions with first/last observation timestamps and capped repeat counts. The 60-row ring removes oldest rows and exposes the removed count. Consecutive warning reports are grouped; arbitrary remote text, coordinates, raw packets and credentials are excluded. Source models remain unchanged. No database, export, permission, dependency or server destination added.

Five-second heartbeat/sensor/GPS and ten-second battery display windows mark stale values. Freshness is separate from physical health. Sensor faults require present AND enabled AND not-healthy bits. Battery warnings use Cube charge-state codes, not guessed thresholds. No measurement provides a safe-to-operate verdict. A phone-only link cannot observe a rover while disconnected. Motor/controller temperatures, crash history, fleet storage and 24/7 onboard monitoring remain unavailable.

## Verification

- Initial combined command: `./gradlew.bat :app:testDebugUnitTest --tests com.mamadrones.gcs.core.health.RobotHealthMonitorTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` passed in 15m 15s; 97 tasks (33 executed, 64 up-to-date). Seven focused JVM tests passed with zero failures/errors/skips. Existing kapt/deprecation warnings remain. XML: `app/build/test-results/testDebugUnitTest/TEST-com.mamadrones.gcs.core.health.RobotHealthMonitorTest.xml`.
- Existing Pixel 3a was started without snapshots or wipe, but did not complete boot during the resource-constrained attempt. It was stopped via `adb emu kill` to release memory. No app installation or test ran on that attempt; startup output is under `app/build/phase288-health/`.
- Owner then authorized a data-preserving debug update and synthetic visual check on the USB A059. Both APKs installed with `adb install -r`. Focused `RobotHealthDashboardTest` passed `OK (1 test)`; window check returned launcher with no error dialog or keepalive-service record. Screenshot inspection found the isolated fixture omitted the app's Surface/content colors and system-bar spacing. This first screenshot is not visual acceptance. The fixture was corrected to supply Material Surface/content colors and safe drawing insets. The test APK rebuilt and the final phone run passed `OK (1 test)` in 2.268s. Final screenshot `app/build/phase288-health/phone-landscape-final.png` was visually inspected: readable headings, forest theme, two scrollable columns, no status-bar overlap. This is an isolated composable fixture, not a full navigation or physical-telemetry test. Final `:app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` passed in 5m 4s (69 tasks; 9 executed, 60 up-to-date). Lint analysis ran for the corrected test; main/unit analysis and unchanged report were reused. Report: 0 errors, 13 existing warnings.
- No Cube, radio or caster was used. No display settings were changed. Physical health acceptance remains separate.

## Review and rollback

Review core/health/RobotHealthMonitor, DashboardViewModel ownership, root UI wiring and RobotHealthScreen. Check missing/stale states, independent sensor mask handling, session/source resets, ring bounds and no arbitrary remote text in events. Roll back by reversing only Phase 288 source/test/record changes; no migration or saved history is involved. Baseline is not claimed as a production-qualified release. Owner requested commit and push after verification.


## Final review notes

- Post-test phone window was the launcher, with no Android error dialog or running keepalive-service record. Evidence: `app/build/phase288-health/phone-cleanup.txt` and `phone-test-final.txt`.
- Tracked diff whitespace check passed; new files separately checked as UTF-8 without trailing whitespace. Reviewed changed production flow and new files for unexpected commands, endpoints, persisted data and embedded credentials; none introduced. This was a scoped manual secret review, not a repository-wide secret audit.
- Seven focused JVM methods and one focused Android method passed; the full software suite, enlarged-text layout, app navigation end-to-end and live hardware were not rerun. The aborted emulator startup was not counted as a test pass. Saved phone data and display settings were preserved.

## Status

Implementation and focused synthetic verification complete. Updated debug app is installed on the authorized A059 without clearing data. Owner requested commit and push after verification. Real rover data/field acceptance and customer release gates remain open.
