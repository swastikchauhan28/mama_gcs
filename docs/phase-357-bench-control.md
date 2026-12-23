# Phase 357 — bench-only arm and drive

> **Updated the same day.** The sections below describe the first version. Where they differ, [Changes after the first version](#changes-after-the-first-version) is current: the telemetry field is set, the app can request control, and it reads the rover's replies.

Date: 2026-12-23. Baseline `caa5be6`, clean checkout. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner approved "Build arm and drive together" on a decision card before any edit. The owner authorized a commit and push later the same day, after the bench test. The cleanup previously planned as Phase 357 moves to Phase 358.

## Decision (D-357-01)

Context: the owner wants to arm and drive the rover from the app and says the open builder items are done. No written results were supplied, so those items stay **owner-reported, results not supplied**.

Choice: add a separate bench control to Drive for wheels-off tests. It is locked at every launch and does not satisfy or change any of the 12 `DriveSafetyGate` checks, which still cover driving on the ground. Alternatives: arm and disarm only (no drive test possible), or monitoring only (the owner drives with the R12).

## Behavior

- **Unlock:** needs a wheels-off confirmation, the rover command token and a 2-second hold. It also needs telemetry under 1 second old, no reported E-stop, ESP32 reported OK and control owner `app_only`. Unknown means no.
- **Arm:** a separate tap. Telemetry must confirm it within 3 seconds; otherwise the app sends a disarm. A rover armed elsewhere must be disarmed and armed again here before it can be driven.
- **Manual mode:** a separate button sends `set_mode` 1, because manual drive needs that mode. The approval card did not list this command.
- **Drive:** motion is sent at 10 Hz only while one control is held, up to 0.35 m/s. The turn limit of 0.5 rad/s is an app choice, not a rover-approved value. A stop caused by any lost condition stays latched until release.
- **Automatic lock:** lost telemetry, ESP32 loss, closing the connection, pausing the app or leaving Drive sends a zero if driving (except on ESP32 loss) and a disarm if this session armed the rover, then locks. After an E-stop or a change of owner the app locks and sends nothing more.
- **Disarm:** repeated every 0.5 seconds for up to 3 seconds until telemetry confirms it. After that the screen says to use the R12 E-stop.
- The app never sends `set_source`, so it cannot take control from the R12.

`RoverBenchControl.kt` holds the rules, `RoverBenchControlPanel.kt` the controls, and `RoverZenohTelemetryViewModel` is the only sender. It uses the existing mTLS Zenoh session. The token stays in memory, is dropped on every lock, and is not logged or saved.

## Blocked on one fact

`RoverZenohTelemetryParser.CONTROL_OWNER_FIELD` is unset because the repository does not record the name of the new telemetry field. **Until it is set, bench control cannot unlock on the real rover.** Set it from a real `rover/v1/telemetry` message; do not guess it.

## Verification

Linux cloud container, JDK 21, Android SDK 36, no map keys. A temporary init script outside the repository added Google's Maven Central mirror because Maven Central downloads failed intermittently.

- `:app:testDebugUnitTest`: 289 tests, 0 failures, 0 skips. 22 are new and run the production rules against an in-memory fake rover.
- Four safety rules were removed one at a time in a scratch copy: control owner, latched stop, armed-here and disarm on ESP32 loss. At least one test failed each time.
- `:app:lintDebug`: 0 errors, 28 warnings. Debug and Android-test APKs build.
- The test that kept command keys out of production now allows them only in `RoverBenchControl.kt`, allows one sender file, and fails if the app ever sends `set_source`.

Not checked: the panel has not been seen on a phone or emulator. The three new device tests compile but were not run. No command was sent over a real or loopback Zenoh session, and no rover was contacted.

## Known limits

- An ESP32 unplug and replug between two telemetry reports is invisible to the app. Only a latched stop on the rover covers it.
- The zero and disarm sent while a connection closes are not retried and may be lost. The rover's reported 0.4-second timeout then stops motion, but the rover may stay armed.
- Commands have no send time, so a stalled network could deliver old ones late.
- The app does not read `rover/v1/ack`, so a refusal shows only as "not confirmed".
- Local app roles do not restrict bench control; the rover command token does.

## First bench test

Wheels off the ground, rover secured, R12 on with the E-stop in hand and CH5 high. Check in order: unlock, arm, disarm; then the lowest speed; then release, leaving Drive, phone Wi-Fi off, ESP32 unplug and replug, R12 takeover and R12 E-stop, each while driving. Stop at the first unexpected result.

Rollback: remove the three new source files and their tests, and revert the edits listed by `git diff caa5be6`. There is no data migration.

## Changes after the first version

- **Control owner field:** the builder supplied `control_owner`, so `CONTROL_OWNER_FIELD` is set and bench control can unlock on the real rover.
- **Take app control:** the owner chose "Add the button" on a decision card. It sends `set_source` `app_only` once, on a tap, only from `auto` and while disarmed. It never overrides `r12_only`; the R12 can still take over.
- **Accepted telemetry values:** `sbus_takeover`, `esp32_watchdog`, `ESP32_USB_LOST_LATCHED` and `APP_LINK_LOST`. The last one had caused every message to be rejected and the session to close after 10 seconds. Speed is now signed. Other unknown values still reject the message, and the telemetry screen shows which value caused it.
- **Refusal reason:** the app reads `rover/v1/ack` and shows the rover's reason for refusing this session's request. Display only; the token is masked if a reply repeats it.

### Bench session, 23 December 2026

The owner operated the rover, which they reported was off the ground. Phone screens were read over USB; nobody but the owner tapped a bench control.

| Observation | Source |
|---|---|
| Arm refused at 14:43 IST with "Hardware SBUS arm switch is not engaged"; CH5 read 1002 (middle) and needs more than 1400 | Phone screen; value from the builder |
| Armed from the app at 14:51, then Manual mode | Phone screen (telemetry) |
| Forward, Reverse, Left and Right turn the wheels | Owner-reported |
| Left and Right first reported not working with the slider near 0.10 m/s, then working; the slider read 0.22 m/s afterwards | Owner-reported; slider from the phone screen |
| Disarmed at 0.00 m/s after the operator lock at 14:59 | Phone screen (telemetry) |

**Not confirmed:** that the wheels stop on release, that the R12 E-stop stops turning wheels during app drive, wheel direction against the labels, stops on lost Wi-Fi or app pause, and any driving on the ground. The builder reports `APP_LINK_LOST` does not block arming or Manual, but disarms AUTO and GUIDED; the app sends no `ping`.

**Known limit:** turn rate scales with the speed slider, so turning at low speed may be too weak to move the wheels. The cause is not confirmed.

Device tests added in this phase compile but were not run.
