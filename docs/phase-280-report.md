# Phase 280 — Landscape RTK status hierarchy

## Goal and scope

The owner approved a display-only RTK/GPS Inject refinement for the landscape rover app. Baseline HEAD is `d35121808d7cc432e9f52950930f9a10d00931ed`; multiple unrelated Phase 276–279 and output changes were dirty and preserved. The implementation changes only presentation in the existing NTRIP stream and session-log panels. Model identifier unavailable.

## Design and data path

`ClassicBluetoothScreen` and `TcpTelemetryScreen` continue to own their current link/session state and compose `NtripStreamPanel`, `ReceiverRtkPanel` and `RtkSessionLogPanel`. `NtripStreamPanel` now groups caster input rate, app-forwarded validated RTCM rate, validated/forwarded frame counts and cumulative caster bytes into wrapping summary tiles. Timing, observed RTCM groups and message types remain visible below. `RtkSessionLogPanel` groups Cube-reported GPS fix duration/freshness, stream totals, frame/rejection/GGA counts and GPS quality into matching wrapping tiles; timestamped events and trend remain below with their existing expand controls.

The source objects remain read-only inputs. No new state, persistence, external input, network request, credential path, transport callback or correction gate is added. The tiles wrap using available width and retain Android text scaling. Existing semantic text, status meanings and test tags remain. The current dirty NTRIP panel's secondary-color change was preserved.

## Boundaries and risks

The UI distinguishes caster bytes, validated RTCM and app-side forwarding from receiver acceptance. Cube GPS fix remains labeled as receiver-reported. No caster, GGA, Bluetooth, Cube, motor or vehicle action is changed. Main risk is vertical growth at 2× text and long metric labels; the existing screen and detailed log stay vertically scrollable. No new dependency or data migration.

## Verification

`:app:compileDebugKotlin --offline --no-daemon --max-workers=1 --console=plain` passed on 2026-12-11. It emitted only existing deprecation warnings in GuidedDemoScreen/MamaGcsApp and kapt toolchain warnings; no warning points to either edited panel. `git diff --check` passed. UI tests and visual capture were not run in this phase. No live hardware or caster check is in scope. Existing synthetic Android UI assertions target the preserved stream and log tags/text, but their run remains outstanding.

## Recovery

Rollback is a scoped inverse of the `NtripStreamPanel.kt` and `RtkSessionLogPanel.kt` presentation changes, preserving the pre-existing secondary-color change and unrelated dirty work. No operator data conversion is needed. This report and changes are uncommitted unless a later explicit commit request is made.
