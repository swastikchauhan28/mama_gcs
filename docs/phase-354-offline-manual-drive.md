# Phase 354 — offline manual-drive tests

Date: 2026-12-22. Baseline `f7a33e0`, clean checkout. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner approved this phase as test code only, with a push to the review branch.

## Decision before implementation (D-354-01)

Context: the builder's bench report gives the manual command format and stop behavior. Manual commands have no acknowledgement and are silently blocked under `r12_only`. Phase 327 covers tokens, request IDs, mode confirmation and timeouts, but not what an app may send while the operator holds a drive control.

Choice: add a deterministic sender model and a fake rover under `app/src/test`. The model sends only while every condition holds, and any lost condition latches it off until the operator releases the control. Nothing in `app/src/main` changes. Alternatives: a hidden production sender (creates a live command surface before the open safety items close), or extending the Android loopback suite (needs an emulator and would retest routing, not rules).

Rules under test:

- Send at 10 Hz, only with the control held, telemetry received within 1 s, mode MANUAL, armed, no E-stop, ESP32 reported OK and the app confirmed as control owner. Unknown means no.
- Losing any condition stops the stream. Recovery alone never resumes it; the operator must release and press again.
- Release, stale telemetry, backgrounding, invalid input or a stalled app sends one zero command, then silence. Loss of ownership or an E-stop sends nothing further.
- Out-of-range values are refused, not clamped. The limits (0.35 m/s, the bench-test speed, and 0.5 rad/s) are test assumptions, not approved rover limits.

Limits: the fake rover applies the builder's reported rules, so passing tests cannot verify the real rover, its network protection or a physical stop. Rollback: remove the two test files and these notes.

## Result

Added `SyntheticManualDrive.kt` (sender model and fake rover) and `SyntheticManualDriveTest.kt` (17 tests) under `app/src/test/java/com/mamadrones/gcs/data/transport`. No production source, dependency, permission or endpoint changed.

Verification on 2026-12-22 in the Linux cloud container: the 17 new tests passed. As a check on the tests, removing the latch made 7 of them fail; the latch was then restored. The full `:app:testDebugUnitTest :app:lintDebug` run passed with 702 tests, 0 failures, 1 existing skip, and lint at 0 errors and 31 warnings. One test also scans `app/src/main` and confirms there is no rover command key or Zenoh publisher, and that all 12 Drive gate checks stay unsatisfied. No APK, phone, emulator, rover or network endpoint was used for this phase.

## Findings for the real integration

1. **The app cannot see who owns control.** The telemetry it parses has `mode_source` but no `auto`/`app_only`/`r12_only` value. Manual commands are silently blocked under `r12_only`, so an operator would get no explanation. The builder needs to add the current control owner to `rover/v1/telemetry`. Until then these rules always refuse to send.
2. **The app cannot cover a brief USB unplug.** Telemetry arrives about five times a second, so a quick replug can go unseen while the control is held, and the fake rover moves again under the reported behavior. The stop has to latch on the rover.
3. **`set_source` can remove R12 ownership** under the reported behavior. The rover has to refuse it.
