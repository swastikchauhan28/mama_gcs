# Phase 370 — set the heading from the app

Date: 2026-12-26. Baseline `5c3296e`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner relayed the builder's `set_heading` messages, captured from the rover code with a simulated rover.

## Rover facts (builder-reported)

- `rover/v1/cmd/set_heading` with `action` start or cancel. `ok` means the drive has started, not finished. `heading_drive` in telemetry gives idle, running, done or failed, with one or more reasons.
- It needs RTK fixed, mode 4 and an armed rover. It drives straight ahead, about 2 m and at most 4 m, and deletes the old heading and any single goal. It never restarts by itself.
- Its speed is fixed on the rover and `set_speed` does not change it: 0.30 m/s until the owner rebuilds and restarts the rover, then 0.60 m/s.
- The heading is usable only while `heading_source` is `gps_cog+gyro`. A compass calibration deletes it although the state still says `done`.

## Decision (D-370-01)

- Drive offers the heading drive after guided mode and arm, with a 2 second hold, and a cancel button. Guided mode can now be set without a stored mission.
- Go to point, mission start and mission resume are refused unless `heading_source` is `gps_cog+gyro`. Uploading is still allowed.
- An unanswered start is cancelled, and a cancel that telemetry does not confirm within 2 seconds disarms the rover.
- **The unlock confirmation changed.** It now accepts either wheels off the ground or an area clear of people and obstacles, because the heading drive works only on the ground. The remote's E-stop in hand is still required.

## Limits

- The heading drive cannot be tested with the wheels up: the rover reports `not_moving`. After a restart, Go to point and missions therefore cannot be tested wheels up either.
- Tested only against a fake rover and example messages. There is no obstacle sensing.

Rollback: revert this change; there is no data migration.
