# Phase 372 — five-step operator guide

Date: 2026-12-26. Baseline `74c5e66`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner asked for a guide of five steps, each open only when the one before it is green, and supplied the builder's conditions.

## What changed

- A five-step guide: 1 Connect, 2 Check sensors, 3 Set heading, 4 Plan, 5 Drive. Each step lists its conditions with a tick or a cross and says what to do.
- E-STOP, DISARM, armed, mode and who has control are in a bar on every page. Under `r12_only` only E-STOP works, and the bar says to use switch F.
- Missions and the heading drive moved from the Drive page to the guide. Drive keeps driving by hand and Go to point.
- "Connection lost" now appears after 2 seconds without telemetry. The app then locks and asks for a disarm. Driving by hand and every start still need a report from the last second.
- Arming, driving by hand and every start need the remote (`sbus`) reported OK. Targets and missions also need the IMU, and RTK float or fixed.
- `heading_ready` decides whether the heading may be used. Rover software that does not send it still needs `heading_source` `gps_cog+gyro`.
- The app asks for a disarm once the heading is set and once a mission is complete. It never arms, starts or resumes by itself.
- A plan that was changed after its upload must be uploaded again.

## Decision (D-372-01)

- **Changing page no longer locks or disarms**, because the stop buttons are now on every page. Closing or pausing the app still does both.
- After an unlock the token stays in memory until the connection closes, only for E-STOP and DISARM. Every other command, also clearing an E-stop, still needs the token to be typed after a lock.

## Limits and open points

- **Only one of the "3 ways" to set the heading is built** (the straight drive). The owner's message with the other two has not arrived.
- Step 2 accepts RTK float, as the builder wrote, but the heading drive needs RTK fixed and the app uploads missions with `rtk_fixed` true. With float the rover would hold and report `rtk_not_fixed`.
- Modes 2 and 3 are not offered anywhere in the app; it only shows their names if the rover reports them.
- Calibration still shows the lifting steps. The builder's new process has not arrived.
- Tested only against a fake rover. The parser tests, the guide's navigation and page drawings passed in a temporary Robolectric harness that is not in the repository.

## Follow-up, 2026-12-26

The owner asked for the usual first screen. The app opens on the map again (Operate), with a button to the guide. Pages opened from the guide lead back to it. The side list now scrolls to the open page.

Rollback: revert this change; there is no data migration.
