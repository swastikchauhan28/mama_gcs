# Phase 286 — Background continuity for remaining telemetry links

## Goal and baseline

The owner requested that a connected Mama GCS session remain active when the app is backgrounded, and disconnect when the owner chooses Disconnect. Phase 285 implemented this for Classic Bluetooth/NTRIP. This phase extends the same policy to UDP, TCP/Wi-Fi and BLE telemetry. Baseline: `d157a35718d08269b373ce9246b94a2c6e44c86b`. The worktree already had unrelated local changes; they are preserved. Model: GPT-6 family; exact build unavailable.

## Scope and execution path

- UDP: operator opens the saved endpoint in `ConnectionViewModel.openSocket()`. The connected-device service starts from that visible action. Backgrounding no longer calls `closeSocket()`; manual close, authorized endpoint clearing, setup failure or ViewModel destruction closes the link/service.
- TCP and optional NTRIP: operator connects from `TcpTelemetryViewModel.connect()`. Backgrounding no longer calls `disconnect()`; manual disconnect or TCP/NTRIP/link failure closes the current session and service. The RTK forwarding gates remain unchanged.
- BLE: operator starts GATT from `VescBluetoothDiscoveryViewModel.connectGatt()`. The service starts after exclusive link-gate acquisition. Backgrounding stops discovery scans but leaves an already connected GATT receive session active. Manual disconnect, setup/receive failure or ViewModel destruction closes the link/service.
- All paths reuse non-exported, non-sticky `ConnectionKeepaliveService` and its ongoing notification. Each ViewModel has an in-memory owner token; service teardown occurs only after the final owner releases its token, preventing cleanup from an unrelated idle screen from stopping an active connection. The service does not own sockets or recreate ViewModels/sessions.

## Data, trust boundaries and failure behavior

The service stores no URL, password, coordinates, endpoint or peer identity. Existing transports/ViewModels remain session owners. Connections start from a visible, user-initiated action. Normal backgrounding is no longer a teardown signal. Remote closure, link loss, Android process death/force-stop, radio/network loss and OS policy may still terminate sessions. The service does not automatically reconnect; the operator must reconnect. BLE discovery remains foreground-only.

No MAVLink arm, mode, steering, speed, mission, emergency-stop or generic send path changed. No new Cube/caster destination, connection credential persistence, dependency or migration was introduced.

## Verification and status

- Baseline and dirty worktree checked; unrelated files/assets preserved.
- `:app:compileDebugKotlin :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` — passed (`BUILD SUCCESSFUL`, 34 tasks; 13 executed, 21 up-to-date). Existing Kotlin deprecation/kapt warnings remain; lint report contains pre-existing `UnusedAttribute` for BLE `usesPermissionFlags` on minSdk 26. No new lint errors.
- `:app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` — passed (`BUILD SUCCESSFUL`, 79 tasks; 14 executed, 65 up-to-date).
- On the USB A059 phone (Android 17 / API 37), installed both APKs with `adb install -r`, preserving app data. `ClassicNtripEndToEndShutdownTest#backgroundKeepsCasterAndRadioUntilManualDisconnect` passed (`OK (1 test)`, 2.978 s). It uses a fake Classic serial socket and localhost synthetic caster, backgrounds/resumes the real Activity/ViewModel/service, and checks that explicit Disconnect closes both. Output: `app/build/phase286-phone/instrumentation.txt`. Post-test boot remained complete, launcher returned, no app error/ANR window was found, and the connection service was no longer running.
- `git diff --check` — passed; Git reported existing LF-to-CRLF working-copy notices.
- Follow-up TCP test: added `TcpBackgroundContinuityTest#tcpSessionSurvivesBackgroundAndManualDisconnectStopsIt`, with a loopback server and synthetic heartbeat. `:app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed (60 tasks; 7 executed, 53 up-to-date). The first phone install attempt was blocked when USB disappeared. After reconnection, the test passed on the A059 phone (`OK (1 test)`, 2.863 s). It checks a fresh heartbeat, foreground service active while the Activity is backgrounded, TCP peer remains open, then manual Disconnect closes the socket and stops the service. Output: `app/build/phase286-phone/tcp-instrumentation.txt`. Post-test boot remained complete, launcher returned, no error/ANR window was found, and the service was stopped.
- Follow-up UDP test: added `UdpBackgroundContinuityTest#udpSessionSurvivesBackgroundAndManualDisconnectStopsIt`, using an ephemeral loopback UDP endpoint and synthetic MAVLink heartbeats. `:app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed (60 tasks; 6 executed, 54 up-to-date). First test run reached teardown but failed because the test cleared its ViewModelStore off the Android main thread; the teardown was corrected, rebuilt, and rerun. The corrected test passed on the A059 phone (`OK (1 test)`, 2.768 s). It verifies the UDP socket and foreground service remain active in background, another heartbeat is received, then manual Disconnect closes the socket and stops the service. Outputs: `app/build/phase286-phone/udp-instrumentation-retry.txt` (pass) and `udp-instrumentation.txt` (initial teardown failure). Post-test boot remained complete, launcher returned, no error/ANR window was found, and the service was stopped.
- BLE transport-specific lifecycle instrumentation and physical Cube/caster/rover checks were not run. Synthetic phone results cover Classic, TCP and UDP; no physical continuity or rover behavior is claimed.

## Rollback and next step

Rollback is a scoped inverse: restore UDP's background close, TCP's background disconnect and BLE's background disconnect, and remove those service owner-token integrations. No migration or stored data is involved. Do not apply rollback without owner direction. Next, add/run the BLE transport-specific phone lifecycle check when safe and available.
