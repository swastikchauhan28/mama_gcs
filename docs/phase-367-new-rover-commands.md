# Phase 367 — new rover commands

Date: 2026-12-25. Baseline `e379b92` (PR 5). Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner relayed the builder's list of rover changes, which go live when the rover software is restarted, and asked for the app to follow them.

## Decision (D-367-01)

- **E-stop clear.** The app may now send `cmd/estop` with `estop:false`. This replaces the earlier rule that the app never clears a stop. It takes a typed token, the wheels-off confirmation and a 2 second hold, and is sent once. The report must be fresh and show an E-stop, a disarmed rover, the ESP32 OK and an owner other than `r12_only`. The app stays locked afterwards. It uses the same send queue as E-STOP, so a stop pressed right after it cannot be undone by it.
- **Target order.** Go to point can be sent while disarmed: goal, then `set_mode` 4 after the rover accepts it, then the operator taps **Arm and start**. The app never arms by itself. A target that is not armed within 60 seconds expires with a disarm request. The earlier order (arm in Manual, then goal and mode 4) still works in the app.
- **Ping.** Sent every second while Drive is unlocked with `app_only` control, not only during Go to point. It stops when the panel locks, so leaving the page still lets the rover disarm.
- **Telemetry.** `goal_state`, `dist_m`, `blocked_by` and `mission` are shown on Drive and state changes are in the event log. All are optional, and none of them permits a command.
- **Already correct.** Arm was already sent as true/false, and a refused Go to point already showed the rover's `msg`.
- **Not built: mission upload, start, pause, resume, abort, get.** The message format, speed field and arming order are unknown. See [the questions](rover-mission-questions.md).

## Limits

- Tested only against a fake rover built from the owner's description, never against the old or new rover software.
- An unknown fault name, mode number or component still makes the app refuse the whole telemetry message, on purpose.
- Speed stays limited to 0.35 m/s and turning to 0.5 rad/s.

## Verification

See the handover entry for this phase. Rollback: revert this change; there is no data migration.
