# Phase 371 — show the distance travelled in Go to point

Date: 2026-12-26. Baseline `d03f196`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner asked for the app to show how far the rover travels during Go to point.

## Decision (D-371-01)

- Drive shows "Travelled: about X m" while a target runs. After it ends, the figure stays as "Last Go to point" until the next target is sent or the app closes.
- The rover reports only the distance left (`dist_m`), so the app adds up the GPS track itself. Start distance minus distance left was rejected: it is wrong when the rover does not drive straight.
- It counts only while a target from this app is active, the rover is armed and in guided mode, and GPS has RTK float or fixed.
- A position counts once it is 0.1 m (RTK fixed) or 0.5 m (RTK float) from the last counted one, so that GPS noise does not add distance. These steps are assumptions, not measured on this rover.
- Display only. It sends nothing to the rover and never permits a command. Missions and manual driving are not counted.

## Limits

- The figure can be short by up to one step, and by any roll after the disarm. A jump in the GPS position, such as float changing to fixed, adds distance. Turning in place can add a little if the antenna is not above the turning point.
- After a gap in telemetry or RTK during a drive, the missing part is counted as a straight line.
- With the wheels up it stays at 0.0 m.
- Tested only against a fake rover.

Rollback: revert this change; there is no data migration.
