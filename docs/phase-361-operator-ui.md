# Phase 361: operator screens, message inspector and vehicle configuration

Date: 2026-12-24. Baseline `b156257` (Phase 360). Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner asked for a friendlier operator UI with a message inspector, analyze tools and vehicle configuration.

## Decision (D-361-01)

- Build these screens on the telemetry and reply topics the app already receives. No new subscription, command, permission, dependency or saved setting is added.
- Vehicle configuration is **read-only**. The recorded rover protocol has no message for reading or changing settings, so the screen says so instead of showing controls that do nothing.
- The app does not subscribe to `rover/v1/**`. That would also receive command messages, which carry the rover token.
- Status wording drops "Zenoh ... unverified" for plain words ("Rover data live", "Rover data delayed"). This changes D-318-01 and D-324-01 wording only: timing rules are the same, and no command check reads these labels. Detail pages still say values are reported by the rover.
- The footer said "Monitor only · App stop unavailable", which has been wrong since Phases 357 and 360. It now says whether app driving is locked and points to the R12 E-stop.

## What changed

- **Menu:** ten large tiles. Pages are grouped as Vehicle configuration, Analyze tools, Connect rover and Application settings.
- **Header:** mode, arming and GPS on every page except Operate, which shows them under the map. Small windows show only the arming or E-stop state.
- **Operate:** six readings under the map, plus the most urgent fault in words with what to check.
- **Message inspector:** each topic with rate, age, size and counts, and every field of the newest message. Tap a number to chart it.
- **Live charts, Link quality, Event log:** the last 300 messages, gaps over 1 second, skipped `seq` numbers, and up to 200 changes such as mode, arming, stops and faults.
- **Vehicle configuration:** Summary, Sensors & parts, Remote & modes, Faults & limits, Drive & safety.

`RoverMessageLog` holds the history in memory and is display-only. The view model still has the only sender.

## Data limits

- Counters and charts reset on each connection. Events stay until the app closes or the operator clears them. The event log is written to a file only when the operator taps **Save to file**.
- Coordinates appear in the inspector but not in charts, events or the saved file.
- Text is shown only for known fields. Other text shows its length only. Reply text is shown only for this app's bench requests, with the token masked.
- "Skipped messages" can include messages the app itself dropped during a burst.

## Verification

Linux cloud container, Android SDK 36, no map keys, a Maven Central mirror set in a temporary init script outside the repository.

- `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`: 310 JVM tests, 0 failures; lint 0 errors, 30 warnings; debug and device-test APKs build.
- New JVM tests cover rates, gaps, skipped numbers, event changes, bounds, reconnects and token masking.
- `RoverMessageFieldsTest` is a device test because it needs Android's JSON classes. It compiles, and a temporary copy passed under Robolectric.
- Screens were drawn with sample data in a temporary Robolectric harness, at 915×412 dp and at 780×360 dp with 1.3× text, in dark and light themes. The harness is not in the repository.
- Device tests that asserted the old menu, footer and status wording were updated; they compile and were not run.

## Not checked

- `500a6dc` was viewed on the phone with the live rover on 2026-12-24, viewing only: no crash or overlap. Eight display fixes made after that were rendered with sample data, not on the phone. The lower Operate position box was not rendered at all.
- The R12 switch map is builder-reported, and the remote was adjusted later the same day.

Rollback: revert this change. There is no data migration.
