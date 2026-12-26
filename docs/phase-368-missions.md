# Phase 368 — missions

> The 0.35 m/s speed limit below was replaced the same day by [Phase 369](phase-369-self-driving-speed.md).

Date: 2026-12-26. Baseline `93e9285` (`main`). Model: Claude Opus 5.6 (`claude-opus-5-6`). The builder answered [the questions](rover-mission-questions.md); the owner relayed the answers and says the new rover code is live. The builder tested it in simulation only.

## Rover facts (builder-reported)

- `rover/v1/cmd/mission` with `action` upload, start, pause, resume, abort or get. Replies come on `rover/v1/ack`. At most 500 points, 1000 m between points, arrival radius 0.5 m, one speed for the mission.
- Order: upload, `set_mode` 4, arm, `set_heading` once per rover restart, start. Start and resume never arm or change the mode.
- An E-stop, disarm, lost link or mode change pauses the mission; only `resume` continues it. **Exception:** after a GPS, RTK or heading loss under 30 s the rover continues by itself.
- Without `speed` the rover uses the last `set_speed`, or 0.60 m/s after a restart. `set_speed` also changes the stored mission.
- 3 s without a ping disarms in mode 4 only. In Manual the rover stops after 0.4 s without a manual message.

## Decision (D-368-01)

- Drive uploads the current plan from the Plan page, then takes separate taps: set guided mode, arm, hold 2 seconds to start or resume. Pause, Abort and Stop (disarm) are always available while unlocked.
- `speed` is always sent, 0.10 to 0.35 m/s. `on_link_loss` is always `stop` and `rtk_fixed` always `true`.
- Start and resume are offered only while telemetry reports the same mission ID this session uploaded or read back with `get`, and its speed and `speed_set_mps` are at most 0.35. Every upload gets a new ID.
- If telemetry does not confirm a pause or abort within 2 seconds, the app disarms. It also disarms if a mission starts before the operator taps start.
- App limits that the rover does not have: the first point must be within 50 m of the rover, and uploading needs a disarmed rover.
- `ESP32_DISCONNECTED` is now a known fault and blocks control. Replies up to 64 KB are read. A wrong token now shows a message.

## Limits

- **`set_heading` is not in the app.** Its message format was not given. Until then the heading must come from another source, or the rover refuses with `no_heading`.
- Tested only against a fake rover and the builder's example messages, never against the rover.
- Missions stop when the operator leaves Drive or the phone loses the rover.

Rollback: revert this change; there is no data migration.
