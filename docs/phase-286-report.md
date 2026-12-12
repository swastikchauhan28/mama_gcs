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
- `git diff --check` — passed; Git reported existing LF-to-CRLF working-copy notices.
- Instrumentation, emulator/phone, Cube, caster and rover checks: not run. No physical continuity is claimed.

## Rollback and next step

Rollback is a scoped inverse: restore UDP's background close, TCP's background disconnect and BLE's background disconnect, and remove those service owner-token integrations. No migration or stored data is involved. Do not apply rollback without owner direction. Next, perform a data-preserving background/resume/manual-disconnect check on a healthy Android device when available and authorized.
