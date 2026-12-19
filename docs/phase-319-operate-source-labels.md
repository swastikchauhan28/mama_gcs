# Phase 319 — Operate source labels

## Goal and scope

Make the two visible connection reports on Operate unambiguous. The older `VehicleState` connection shortcut and map state describe the MAVLink feed; the Phase 318 chip describes a separate, receive-only Zenoh session. A recent Zenoh report can coexist with a disconnected MAVLink map. This phase changes display text and its matching Android UI assertions only. See D-319-01 for alternatives and revisit conditions.

Input path: existing MAVLink transport → `VehicleState.connectionStatus` → `StationShell.ConnectionShortcut` and `DashboardScreen.MapWorkspace`. Separate Zenoh input → `RoverZenohTelemetryViewModel` → unverified status chip. No merge or promotion between those paths was added. No new data structure, storage, permission, endpoint, dependency or command was added. The relevant trust boundary is unchanged: unauthenticated Zenoh reports remain unverified and do not populate the map or authorize control.

## Verification and limits

- Baseline: `b2deab9d14e3bbff5adac9735af2cc8357389ad6`, clean isolated checkout. The separate Desktop checkout has unrelated dirty work and was not edited. Model GPT-6; exact build unavailable.
- With process-local `ANDROID_HOME=C:\Users\swastik\AppData\Local\Android\Sdk`, `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed: 79 tasks, 14 executed and 65 up-to-date. This compiles the revised UI assertions but does not run them.
- `./gradlew.bat :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` reached `:app:lintAnalyzeDebug`, used CPU for several minutes and produced no final report; it was stopped. Lint remains incomplete for this change.
- `git diff --check` passed. The production diff contains string changes only. The changed-file list was inspected; there are no new network paths, control actions or secret values.
- The test-started `Swastik_phone` emulator reached Android boot but `Wait-AndroidEmulatorHealthy.ps1` failed after detecting an Android error dialog. No instrumentation was run and no screenshot was accepted. The emulator was stopped. Landscape clipping with the longer labels therefore remains unverified.

## Recovery and next check

These copy changes are reversible with a reviewed inverse patch to the four changed source/test files and the two phase notes; no migration or saved data is involved. The baseline commit is a source reference, not a qualified customer release. On a healthy disposable device, install the debug and test APKs, run `HeartbeatTimingUiTest` and `VisualLayoutRegressionTest`, and inspect Operate in landscape with disconnected MAVLink and synthetic Zenoh recent/stale states. A live rover or caster is unnecessary. Physical operation remains gated by Phase 317 builder evidence.
