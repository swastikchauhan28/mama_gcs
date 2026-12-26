# Phase 369 — operator chooses the self-driving speed

Date: 2026-12-26. Baseline `b3eec95`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner corrected the earlier 0.35 m/s limit: "the GCS controls the rover's speed, so please don't use a fixed 0.35 m/s limit. Let the operator choose."

## Rover facts (builder-reported)

- `rover/v1/cmd/set_speed` accepts 0.10 to 1.20 m/s, also while driving, and changes the current and later goal or mission. It never starts the rover. The reply carries the accepted `speed`.
- The rover returns to 0.60 on every restart. `speed` in a goal or upload overrides `set_speed`.
- `speed_set_mps` is the chosen speed and `gps_speed_mps` the measured one, or null. `vel_mps` is not the real speed.
- `set_speed` does not change manual driving, the R12 or the `set_heading` drive (always 0.30 m/s).

## Decision (D-369-01)

- Go to point and missions use a speed from 0.10 to 1.20 m/s that the operator chooses. The slider starts at 0.35. Moving it sends nothing; the **Set** button does, so a stray touch cannot speed the rover up.
- The app sends 0.35 once after each unlock with app control. It cannot do so on connecting, because it holds the command token only while unlocked. Targets and missions wait until the rover accepts a speed, and every goal and upload repeats the accepted speed.
- A refused or unanswered change keeps the old speed. A mission may not start or resume while the rover reports a different set speed.
- **Manual driving keeps its 0.35 m/s and 0.5 rad/s limits.** The owner's message is about `set_speed`, which does not affect manual driving.
- Operate, Drive and the connection page show the GPS speed, or `--`, instead of `vel_mps`.

## Limits

- 1.20 m/s is more than three times the speed used in any test so far, with no obstacle sensing. Stopping distance at that speed has not been measured.
- Tested only against a fake rover and example messages.

Rollback: revert this change; there is no data migration.
