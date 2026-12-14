# Phase 287 — Synthetic BLE background continuity test seam

## Goal and baseline

Phase 286 extended the connected-device service to BLE and recorded BLE lifecycle phone testing as the next step. The owner approved adding a synthetic BLE backend seam and a fake-backend phone test. Baseline: `1138a3d`. The worktree already contained unrelated dirty files and generated outputs; they were preserved. Model: GPT-6 family; exact build unavailable.

## Scope and execution path

- `VescBluetoothDiscoveryViewModel` now depends on `BleConnectionBackend`, which represents the per-ViewModel scanner, GATT state, connection, subscription and byte transport.
- `AndroidBleConnectionBackend` is the production adapter. It delegates to the existing `BleDeviceScanner` and `BleMavlinkTransport`; a ViewModel-scoped Hilt binding preserves screen/session ownership. The ViewModel still stops discovery on background and retains an active GATT session until manual disconnect or link failure.
- `BleStabilityHistory` is the history boundary. Hilt still binds the same singleton `BleStabilityHistoryRepository`; the test injects an in-memory implementation so `recoverInterruptedRun()` and test cleanup never read or modify the operator's saved BLE history.
- The test uses `FixtureTestActivity`, a fake backend, and an in-memory history. It starts the real ViewModel's BLE connect path and foreground service, backgrounds/resumes the Activity, verifies scan stop without GATT close, then disconnects and verifies the backend closes and service stops. It does not start MAVLink receive or send data.

## Data, trust boundaries and failure behavior

The backend and in-memory test history are bounded to one test/ViewModel and are discarded at teardown. Production continues using the existing scanner/GATT transport and persisted history implementation. No dependency, permission, persistence format, command path, Cube setting, caster destination or radio connection was added. The synthetic test cannot prove GATT compatibility or physical radio continuity; process death, force-stop, policy, radio loss and remote closure remain possible.

## Verification and status

- `:app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` — passed (`BUILD SUCCESSFUL`, 6m 7s; 69 tasks, 20 executed and 49 up-to-date). Lint completed without a reported failure. Existing KAPT/deprecation warnings appeared during compilation.
- Earlier incremental attempts exposed and corrected two test/adapter `close()` override mismatches. A subsequent incremental Hilt run could not resolve the new binding type; rerunning Kotlin stub generation and Hilt processing from scratch succeeded, and the final combined build/lint passed.
- `adb devices -l` — no attached device. `BleBackgroundContinuityTest#bleSessionSurvivesBackgroundAndManualDisconnectStopsIt` was not run. No emulator was started; no Bluetooth radio, Cube or GATT peer was contacted.
- `git diff --check` — passed before the report update; rerun before commit.

## Rollback and next step

Rollback is a scoped source inverse: restore direct BLE scanner/transport and history repository dependencies in the ViewModel and remove the fake backend test and Hilt bindings. It needs no migration and changes no saved data. Do not apply without owner direction. Next, run the focused test on the USB phone, then verify the launcher is foreground and the keepalive service has stopped. Keep physical Cube/GATT acceptance separate.
