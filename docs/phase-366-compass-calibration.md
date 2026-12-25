# Phase 366 — compass calibration and direction check

Date: 2026-12-25. Baseline `f1f9235`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner asked for a calibration feature like the one in Mission Planner, on the rover builder's advice. This was read as compass calibration first, because the hand test that day found heading errors of about 30 degrees.

## Decision (D-366-01)

- Add one command, `cmd/calibrate` (`start`, `save`, `cancel`), and one page, **Vehicle configuration → Calibration**. The command does not move, arm or change the mode of the rover.
- The rover has no such command yet. The app offers it only while telemetry carries a valid `calibration` report, so older rover software is never sent it. The proposed message is in [the rover message](rover-calibration-message.md); the builder has not agreed to it yet.
- The direction check works with telemetry the rover already sends (`heading_deg`, the heading it steers by, or `imu_heading_deg` from older rover software) and sends nothing.
- The accelerometer is calibrated in the same run as the compass, with guided positions (added the same day at the owner's request). The sensor learns both from the same movements and saves them together, so no second command is needed.
- Not included: remote and motor calibration. The rover reports no stick channel values, and motor calibration would move the wheels.
- Alternative: calibrate only on the Jetson. This needs no new command, but the owner cannot see progress or repeat it in the field.

## Behavior

- Start needs a typed token, telemetry under 1 second old, a disarmed rover and no E-stop. Save needs reported accuracy 3. Success is shown only when telemetry says `saved`.
- Closing the page, leaving the app, arming or an E-stop cancels. A cancel never asks the rover to save. An unanswered start is withdrawn.
- The direction check marks each direction good within 10 degrees, and separates one constant error (mounting or a wrong north) from an uneven one (likely magnetism). The 10 degrees is this project's own limit. Readings stay in memory and are cleared when a calibration starts.

- Guided steps follow Mission Planner's order: level, left side, right side, nose down, nose up, on its back, then nose to north, east, south and west. They send nothing. If the rover reports `accel`, the app accepts a position only within about 25 degrees and near 1 g for 2 seconds; otherwise the operator taps Done. Each step, or all tilting, can be skipped. Save waits until every step is done or skipped.
- The direction check shows two dials: the phone's own compass and the rover's reported heading. The phone compass gives the direction of the top of the screen, needs no permission, runs only while the page is open, and is never sent or recorded. It warns when the phone is tilted or its sensor accuracy is low. A phone case magnet or nearby metal can still make it wrong.

## Limits

- App checks cannot replace the rover's own. The rover must refuse arming while calibrating and must time out by itself.
- The direction check depends on how well the operator finds north and aims the rover.
- Calibration does not correct magnetism that changes with motor current.

## Verification

See the handover entry for this phase. Rollback: revert this change; there is no data migration.
