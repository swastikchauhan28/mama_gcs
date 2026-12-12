# Phase 285 — Keep the Classic Cube session active in background

## Decision and baseline

- Date: 2026-12-12. The owner explicitly requested that a connected Mama GCS session remain connected when the app is backgrounded and close when the owner uses Disconnect. Baseline revision: `d4176a2d1970a16a686b7d08c25eeac127f37bdb`. The working tree already had unrelated local changes, including `docs/HANDOVER.md`; they were preserved. Model: GPT-6 family; exact build unavailable.
- Root cause: `ClassicBluetoothViewModel.onStop` called `disconnect()`, which stopped NTRIP and closed the selected Bluetooth Classic transport. `ProcessLifecycleOwner` invokes this when the application moves to the background.

## Scope and design

- Add an Android connected-device foreground service, started by the visible, user-initiated Classic Bluetooth Connect action. It posts a persistent notification while the Classic Cube telemetry / NTRIP ViewModel session remains active.
- Remove background-stop behavior from that Classic Bluetooth ViewModel. Keep manual `disconnect()` and `onCleared()` cleanup; explicit Disconnect closes NTRIP, the Classic socket and the service.
- The service is non-exported and non-sticky. It stores no caster URL, credentials, coordinates, host or peer identity, and it does not reconnect after process death or link failure. Existing typed RTCM/MAVLink 233 write path and command rejection remain unchanged.
- Add Android `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_CONNECTED_DEVICE` permissions. The notification opens Mama GCS so the operator can manually disconnect.
- Alternatives: simply remove `onStop` (does not protect the process under Android background pressure); move the complete transport/session architecture into the Service (broader refactor). The bounded service approach relies on the existing Activity-scoped ViewModel staying alive while the foreground service keeps the process important.

## Verification

- `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon --max-workers=1 --console=plain` — passed on the source before a redundant API guard was removed; a final run of both compile tasks plus lint passed afterward.
- `:app:testDebugUnitTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` — passed: JUnit XML reports 600 tests, 0 failures, 0 errors, 0 skipped. This run preceded the final redundant API-guard-only cleanup.
- Final `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` — `BUILD SUCCESSFUL`; 46 tasks, 14 executed, 32 up-to-date; lint has 0 errors and 13 warnings (existing API/dependency/credential notices).
- Updated `ClassicNtripEndToEndShutdownTest` to exercise background continuity and explicit-stop behavior; the Android test compiles but was not executed. The existing emulator health issues and the risk of restarting the user's active phone session prevented device execution. No phone APK install, live Cube, radio, caster or motor output was used.
- `git diff --check` passed before the final small source cleanup; repeat in final review. No secret values or raw traffic were read.

## Risks and limits

- This is a best-effort background session, not a guarantee that only a manual Disconnect can end a link. Android force-stop/process death, Bluetooth/radio loss, socket errors, OS policy and network loss can still terminate it. The service is `START_NOT_STICKY`; it deliberately does not reconnect using stale peer or caster credentials.
- Scope is the Bluetooth Classic Cube/NTRIP flow. Other transports (UDP, TCP, BLE) retain their previous lifecycle behavior and are not covered by this phase.
- The persistent notification has no direct Disconnect action; tap it to return to Mama GCS and use the in-app Disconnect control.
- No physical link, correction delivery, receiver acceptance, RTK fix, rover stop or safety behavior was tested. Movement/arm/mode/mission/emergency-stop commands remain unavailable.

## Recovery and next step

- Rollback is a scoped inverse: remove `ConnectionKeepaliveService`, its manifest registration/permissions, restore the Classic ViewModel background observer and prior safety notice, and restore the prior synthetic test expectation. No data migration or saved data change is involved. This revision is a source baseline, not a verified physical release.
- Next: after the owner stops any live session and approves a data-preserving debug install, run the updated synthetic lifecycle instrumentation on the USB phone or a healthy existing emulator, then manually test background/resume and explicit Disconnect on the secured bench. Do not run with rover motors enabled.