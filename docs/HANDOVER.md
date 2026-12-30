# Current handover

## 2026-12-30 — Phase 373 saved rover login

- Done: the app keeps the rover address, account, password, command token and NTRIP address, encrypted, after the first successful use. See [Phase 373](phase-373-saved-login.md).
- Changed rule: these were session-only. The tick and the 2 second hold are still needed before every unlock.
- Phone: Phase 372 with the map as first page (`7978b6b`) was installed on 2026-12-26. Phase 373 (`0525b4b`) was installed in place on 2026-12-30 and started without a crash; its pages were not seen, because the phone was locked.
- Verification: 378 JVM tests, 0 failures; lint 0 errors, 29 warnings; both APKs build. The device tests, including new ones for the encrypted file, were compiled, not run.
- Broken or risky: not tried with the rover. Anyone who can open the app on the unlocked phone can control the rover.
- Next: type everything once, connect, close the app, connect again without typing. For the address, a router that always gives the Jetson the same one. The cleanup is now Phase 374.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-26 — Phase 372 five-step operator guide

- Done: a five-step guide, one tap from the map that the app opens on, and E-STOP and DISARM are on every page. See [Phase 372](phase-372-five-step-guide.md).
- Changed: changing page no longer locks or disarms; closing or pausing the app still does. "Connection lost" comes after 2 seconds instead of 1; driving by hand still stops after 1.
- Phone: Phase 372 (`c2c694a`) was installed in place on 2026-12-26. That build opens on the guide; the change back to the map is not installed yet. It was not tried with the rover.
- Verification: 375 JVM tests, 0 failures; lint 0 errors; both APKs build. Device tests were updated and compiled, not run.
- Broken or risky: not tried with the rover. Only one way to set the heading is built. Calibration still shows steps that need lifting; do not use them.
- Next: the owner's messages with the other two ways to set the heading and the new calibration; phone install; wheels-up check. The cleanup is now Phase 373.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-26 — Phase 371 distance travelled in Go to point

- Done: Drive shows how far the rover has driven during Go to point, added up from GPS, and keeps the figure after it ends. Display only. See [Phase 371](phase-371-distance-travelled.md).
- Phone: Phase 370 (`210809e`) was installed in place on 2026-12-26 and Drive opened; it was not tried with the rover. Phase 370 is in `main` (PR 7). Phase 371 is not installed yet.
- Verification: 367 JVM tests, 0 failures; lint 0 errors; both APKs build. Device tests were compiled, not run. The new line was drawn and checked in a temporary Robolectric harness that is not in the repository.
- Broken or risky: not tried with the rover. The GPS step sizes are assumptions.
- Next: as in Phase 370. The cleanup is now Phase 372.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-26 — Phase 370 set the heading from the app

- Done: Drive can start and cancel the rover's heading drive. Go to point and missions wait for a GPS heading. See [Phase 370](phase-370-set-heading.md).
- Changed: the unlock confirmation no longer requires wheels off the ground, because the heading drive works only on the ground.
- Phone: Phase 369 (`5c3296e`) was installed in place on 2026-12-26 and Drive opened; it was not tried with the rover. Phase 370 is not installed yet.
- Verification: 365 JVM tests, 0 failures; lint 0 errors; both APKs build. Device tests were compiled, not run. The parser tests, the hold behavior and a page drawing passed in a temporary Robolectric harness that is not in the repository.
- Broken or risky: not tried with the rover. The heading drive moves the rover on the ground at 0.30 or 0.60 m/s without obstacle sensing. The owner has not yet done the wheels-up check of Phases 367 to 369.
- Next: phone install, wheels-up check of E-stop, clear, arm and manual, then the first heading drive outdoors. The cleanup is now Phase 371.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-26 — Phase 369 operator chooses the self-driving speed

- Done: Go to point and missions use a speed the operator chooses, 0.10 to 1.20 m/s, starting at 0.35. This replaces the 0.35 limit in Phase 368. Manual driving keeps 0.35. The speed shown is now the GPS speed. See [Phase 369](phase-369-self-driving-speed.md).
- Verification: 362 JVM tests, 0 failures; lint 0 errors; both APKs build. Device tests were compiled, not run. The parser tests, the slider and button behavior and a page drawing passed in a temporary Robolectric harness that is not in the repository.
- Broken or risky: not tried with the rover and not installed. Stopping distance above 0.35 m/s is unknown, and there is no obstacle sensing.
- Next: as in Phase 368. The cleanup is now Phase 370.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-26 — Phase 368 missions

- Done: Drive can upload the current plan and start, pause, resume, abort and read back a mission. `ESP32_DISCONNECTED` no longer makes the app refuse telemetry. See [Phase 368](phase-368-missions.md).
- Phone: Phase 367 (`ddc47ad`) was installed in place on 2026-12-25 and Drive opened; it was not tried with the rover. Phase 368 is not installed yet. PRs 5 and 6 are in `main`.
- Verification: 360 JVM tests, 0 failures; lint 0 errors; both APKs build. Device tests were compiled, not run. The parser tests with the builder's examples, the start-button test and a page drawing passed in a temporary Robolectric harness that is not in the repository.
- Broken or risky: not tried with the rover. The Phase 367 app on the phone refuses all telemetry and locks Drive while the ESP32 is disconnected; E-STOP can still be sent. A running mission can continue by itself after a short GPS loss. There is no obstacle sensing.
- Next: the builder sends the `set_heading` message; phone install; then a wheels-off check. The cleanup is now Phase 369.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-25 — Phase 367 new rover commands

- Done: Bench control can clear an E-stop (one 2 second hold), accepts a target before arming, pings every second while unlocked with app control, and shows `goal_state`, `dist_m`, `blocked_by` and `mission`. Built on `e379b92` (PR 5). See [Phase 367](phase-367-new-rover-commands.md).
- Changed rule: the app may now send `estop:false`, at the owner's request. The tests that said "never clears" and "no ping without a target" were changed to match.
- Verification: 352 JVM tests, 0 failures; lint 0 errors, 30 warnings; debug and device-test APKs build. Device tests were compiled, not run. The new parser test, the clear-button test and page drawings with sample values passed in a temporary Robolectric harness that is not in the repository.
- Not built: mission upload, start, pause, resume, abort and get. The builder must answer [the questions](rover-mission-questions.md) first.
- Broken or risky: never tried with the old or new rover software. The rover change goes live when the owner restarts the rover. Until this build is on the phone, the older app cannot clear an E-stop and does not ping in Manual, so the new software may disarm it after 3 seconds. An unknown fault name, mode or component makes the app refuse telemetry and lock.
- Next: owner's push and phone install, then the rover restart, then a wheels-off check of E-stop, clear, arm and Go to point. The cleanup is now Phase 368.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-25 — Phase 366 compass calibration and direction check

- Done: Vehicle configuration has a Calibration page. The direction check records north, east, south and west from `heading_deg` (`imu_heading_deg` on older rover software), shows the errors and sends nothing. Compass calibration (start, save, cancel) stays unavailable until the rover sends the `calibration` report in [the rover message](rover-calibration-message.md). See [Phase 366](phase-366-compass-calibration.md).
- Changed guard: `SyntheticManualDriveTest` limited command keys to `RoverBenchControl.kt`. It now also allows `RoverCalibration.kt`, with `rover/v1/cmd/calibrate` as its only key.
- Verification: 339 JVM tests; the first full run had one failure, that guard, which passes after the change. Lint 0 errors; debug and device-test APKs build. Device tests were compiled, not run. The parser checks and page drawings passed in a temporary Robolectric harness that is not in the repository.
- After the guided steps were added: 345 JVM tests, 0 failures; lint 0 errors; both APKs build. The dials and position pictures were drawn with sample values only.
- Phone: `aac5f51` was installed in place on 2026-12-25 and the page opened without a crash, with no rover connected. The owner then asked for a compass; `a645a19` with the phone compass was installed the same day and its reading was live and steady. The guided positions the owner then asked for were installed as `5554aca`; the page opens, but the steps were not run. The later change to `heading_deg` was approved for install; its result is not recorded here yet.
- Rover (builder-reported, 2026-12-25): the heading now comes from accelerometer and gyro only. It is set once from the magnetometer at standstill, then from the GPS track at 0.50 m/s or more. The app never asks for more than 0.35 m/s, so app driving alone cannot trigger the GPS correction. The builder was asked to change this.
- Broken or risky: the page was not used with the rover connected, the guided steps were never run with a rover, tilting a heavy rover can injure someone, the phone compass was not checked against a real one, and the builder has not agreed to the message. The heading failed the hand test on 2026-12-25 by about 30 degrees, so Go to point must not be used on the ground.
- Next: owner's review, push and phone install; the builder adds the rover side. The cleanup is now Phase 367.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-24 — Bench test on build 313e451 (owner-reported)

- Wheels off the ground: Forward from the app worked and stopped on release. An earlier app E-STOP latched on the rover.
- In `app_only`, R12 CH5 low still E-stops, but CH5 middle did not clear it, and driving continued to work with CH5 in the middle. To clear: Button A on, CH5 low, then middle.
- Open for the rover builder: should CH5 middle disarm and clear E-stop in `app_only`? `docs/hardware-integration.md` says middle disarms and clears.

## 2026-12-24 — Phase 365 telemetry after an app E-STOP

- Found on the owner's phone: after an app E-STOP the rover reports `mode_source` `gcs_estop`; the app refused every such message, showed no rover data and reported E-STOP as not confirmed.
- Changed: any plain-word `mode_source` is accepted (it is display only); `gcs_estop` shows as "App E-stop". All other checks are unchanged.
- Verification: 328 JVM tests, 0 failures; lint 0 errors. A temporary JVM check parsed a `gcs_estop` report; the updated device test was compiled, not run. The cleanup is now Phase 366.
- Phone: not installed yet.

## 2026-12-24 — Phase 364 E-STOP sent ahead of other messages

- Changed (owner approved; audit finding L2): E-STOP and its retries are published at Zenoh real-time priority with blocking congestion control and no batching. Every other message is unchanged.
- Limits: it cannot overtake bytes already handed to the socket. The send runs off the screen thread, so a jammed link does not freeze the screen; Zenoh's own timeout may still close the session. The R12 E-stop remains the main stop.
- Verification: 328 JVM tests, 0 failures; lint 0 errors; debug APK built; device tests compiled, not run. The priority received by the rover has not been observed.
- Phone: 0449ead installed in place on 2026-12-24; the app opened and the saved certificates were still there. E-STOP has not been tried on the rover with this build. The cleanup is now Phase 365.

## 2026-12-24 — Phase 363 saved rover key and E-STOP after bad telemetry

- Done: after the first accepted connection the rover CA, client certificate and key are saved in Android Keystore, so the files are no longer picked every time. Refused telemetry no longer closes the session, so the app's E-STOP stays available, and one wrong future time no longer blocks later messages. The owner approved both. See [Phase 363](phase-363-saved-rover-key.md).
- Verification: 327 JVM tests, 0 failures; lint 0 errors; debug and device-test APKs build. The JVM tests include real loopback mTLS on TLS 1.2 and 1.3 with synthetic certificates.
- On the phone, 2026-12-24: installed in place on the owner's A059. The two `RoverTlsVaultTest` device tests passed in a separate test app with synthetic certificates. With the real rover, the owner reports that a second connection worked without picking files.
- Also in this build: the lost-app warning keeps the mode it started in (Phase 362c), and the "not verified" wording is gone from the connection screens at the owner's request. The telemetry source checks did not change.
- Broken or risky: keeping E-STOP available after refused telemetry has been tested only by unit tests of the time rule, not with the real rover.
- Next: the owner deletes the certificate files from the phone after confirming a safe copy exists. The cleanup is now Phase 364 and needs approval.
- Do not touch: field Drive gate, rover credentials, motor power or `main`.

## 2026-12-24 — Phase 362b app-link warning wording

- Done: the owner asked to fix the "Rover lost contact with the app" warning. It now shows only in the self-driving modes (2-4). Otherwise the fault is listed as "App is not controlling the rover" and is left off the Operate warning strip. No ping or fault handling changed. A loss that happens in modes 2-4 keeps the real warning after the rover disarms, until the fault clears.
- Why: the app pings only during Go to point, so the rover reports APP_LINK_LOST whenever the app is idle.
- Verification: JVM tests and lint.
- Next: phone install. The cleanup is still Phase 363.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-24 — Phase 362 keep Wi-Fi awake during a rover session

- Done: the owner asked to fix telemetry flipping between recent and stale. While a rover session is open the app holds a low-latency Wi-Fi lock and keeps the screen on. The stale limits are unchanged.
- Why: the builder reports the Jetson publishes a steady 5 Hz and that delays build up on the TCP link to the phone. Phone Wi-Fi power saving is a likely cause, not proven.
- Verification: 312 JVM tests and lint pass after merging `main`. On the owner's phone, about one minute near the router: 0 of 28 checks stale (7 of 28 before, on an older app version, so not a like-for-like comparison), 5 samples/s, 0 rejected, motor power off.
- Next: watch for stale at range and with motors on; get GPS to RTK float or fixed. The lock may not apply with the app in the background. The cleanup is now Phase 363 and needs approval.
- Do not touch: field Drive gate, rover credentials, TLS policy, stale limits or `main`.

## 2026-12-24 — Phase 361 operator screens

- Done: new menu, header and Operate readings; message inspector, live charts, link quality and event log; read-only Vehicle configuration pages. No command, subscription, permission or dependency was added. See [Phase 361](phase-361-operator-ui.md).
- Verification: 312 JVM tests, 0 failures; lint 0 errors, 30 warnings; debug and device-test APKs build. Device tests were not run.
- On the phone: `500a6dc` was installed in place on 2026-12-24 and viewed with the live rover, viewing only. No crash; about 5 messages per second; longest gap 0.7 s on that connection. The log does not explain an earlier connection that closed after 10 s without data.
- Display fixes: `b8a6aab` is on the phone and was checked with the live rover. A small wording follow-up ("Set by: Remote" for source `sbus`, plain words on Connect rover) is not on the phone yet. PR 2 merges this and Phases 358-360 into `main` at the owner's request.
- Broken or risky: the depth camera is unplugged on purpose for now, so do not use the Auto modes. GPS had no RTK because the rover was indoors without NTRIP. The 2026-12-24 11:38 arming in the event log was the owner arming from the R12. The R12 switch map is builder-reported and the remote was adjusted afterwards. Changing rover settings from the app needs a settings message from the rover builder.
- Next: install the wording follow-up with the next app change. The cleanup is now Phase 363.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-23 — Phase 360 E-stop button and new rover authority rules

- Done: Bench control has an E-STOP button that sends `cmd/estop` `estop:true`, under any owner, locked or not (token needed). It retries for 3 s until telemetry reports E-stop. The app never clears one. Hints now say to turn R12 Button A off instead of checking CH5.
- Verification: JVM tests (303) and lint pass; fake rover only.
- Rover (builder-reported): CH9 Button A sets the owner (`r12_only` on, `app_only` off); `set_source` is rejected, so "Take app control" no longer applies. Physical E-stop and A-off disarm checks are pending; motor power stays off.
- Next: owner's push and phone install. The cleanup is now Phase 361.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-23 — Phase 359 RTK corrections from the app to the rover

- Done: the NTRIP screen can, when the operator ticks the box and enters the rover token, send the rover's position to the caster every 5 s and pass CRC-checked RTCM3 frames to `rover/v1/cmd/rtcm`. The owner chose to send them in any armed state once the builder reported that `cmd/rtcm` no longer refreshes `app_ok`.
- Verification: 301 JVM tests, 0 failures; lint passes; device tests compile. Fake caster and rules only; not run against the real caster or rover.
- Broken or risky: the rtcm heartbeat fix is builder-reported only. On 2026-12-23 the rover stayed armed in a self-driving mode with CH5 in the middle; motor power was cut and this is unexplained. The GGA carries placeholder altitude, satellites and HDOP. With an `http://` caster the password and position are unencrypted.
- Next: owner's push, phone install, then confirm `gps.rtk` reaches 2 or 3. The cleanup is now Phase 360 and needs approval.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-23 — Phase 358 go to one point (wheels up only)

- Done: the owner chose this on a decision card. In Bench control, one target (latitude, longitude) can be sent with `cmd/goal`; guided mode is requested only after the rover accepts that target; `cmd/ping` is sent at 1 Hz while it runs; Disarm stops it. Targets over 50 m from the rover's reported position are refused; speed is held to 0.10–0.35 m/s.
- Verification: 298 JVM tests, 0 failures; lint passes; debug and device-test APKs build. Fake rover only. Not yet run on a phone or rover.
- In progress: phone install. Changes are uncommitted until the owner asks.
- Broken or risky: no route following; how a reached goal is reported is unknown; no obstacle avoidance without the depth camera; the rover needs RTK float or better, which it does not yet get. The builder reports the old goal stays cached on the rover.
- Next: wheels-up trial, then the builder's answers on arrival, cancel and RTK. The cleanup earlier numbered 358 is now 359 and needs approval.
- Do not touch: field Drive gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-23 — Phase 357 bench-only arm and drive

- Done: added a bench control to Drive that can arm, disarm, set Manual mode and drive while held, up to 0.35 m/s. It is locked at every launch and needs a wheels-off confirmation, the rover command token and a 2-second hold. The owner approved the build. See [Phase 357](phase-357-bench-control.md).
- Verification: 289 JVM tests, 0 failures; lint 0 errors, 28 warnings; debug and device-test APKs build. Tests used an in-memory fake rover. The panel has not been seen on a phone, and nothing was sent to a rover.
- Update, same day: the control-owner field is set, a **Take app control** button was approved and added, and the app shows why the rover refuses a request. The owner armed the rover from the app and reported Forward, Reverse, Left and Right working with the wheels off the ground. The owner asked for a commit and push.
- In progress: nothing.
- Broken or risky: stop on release and the R12 E-stop during app drive are **not confirmed**, and turning may be too weak at low speed. The builder items the owner reports done have no written results. A quick ESP32 replug can go unseen by the app, so the rover itself must latch that stop.
- Next: with the wheels off the ground, confirm stop on release and the R12 E-stop while driving, then the remaining checks in Phase 357. Driving on the ground needs the builder's agreement and separate approval. The cleanup planned as Phase 357 is now Phase 358 and needs approval.
- Do not touch: the 12 `DriveSafetyGate` checks for driving on the ground, the limits on `set_source`, rover credentials, TLS policy, motor power or `main`.

## 2026-12-23 — Phase 356 unreachable code removed

- Done: deleted the old UDP, TCP, BLE, Classic, VESC, MAVLink, parameter-review and health-history code and its tests, and added Robot health to the menu showing the current Zenoh report. The owner approved this and a push to the review branch. See [Phase 356](phase-356-remove-unreachable-code.md).
- Verification: 267 JVM tests, 0 failures; lint 0 errors, 30 warnings; debug and device-test APKs build. Device tests on the owner's phone (Nothing A059, Android 17, separate `.devicetest` copy): 272 run, 232 passed, 37 failed, 3 skipped, no app crash. Failures: 17 outdated checks, 9 route-file picker timeouts (cause unknown), 6 need large system font, 4 need a helper app, 1 screenshot timeout. The live T12 test was left out.
- In progress: nothing.
- Broken or risky: route file import is unproven on the phone, and the outdated device checks above need updating (one expects a single "Robot health" text and finds three). The manifest still declares what the removed connections needed. Earlier entries below that describe MAVLink, UDP, BLE, Classic or parameter screens are history.
- Next: owner installs the debug build and checks the menu, Robot health, settings and maps. Then Phase 357 (replace `VehicleState`, remove leftover wording, review unused permissions), which needs approval.
- Do not touch: Drive command gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-22 — Phase 354 offline manual-drive tests

- Done: added a test-source-only manual-drive sender model and fake rover with 17 tests. Commands stream only while the control is held and every condition is known good; any loss stops them until the operator releases and presses again. The owner approved the work and a push to the review branch. See [Phase 354](phase-354-offline-manual-drive.md).
- Verification: 702 JVM tests, 0 failures, 1 existing skip; lint 0 errors, 31 warnings. No device, emulator or rover was used.
- In progress: nothing.
- Broken or risky: telemetry does not report the control owner, so an app could not explain or detect an `r12_only` block. The owner reports the remaining bench tests are done, but supplied no results. The owner also says no command is needed after USB reconnect, read here as motion resuming by itself. See [hardware integration](hardware-integration.md#22-december-2026--owner-update-on-bench-tests).
- Next: builder adds the control owner to telemetry, latches the stop after USB loss, and blocks `arm` and `set_source` under `r12_only`. App-side, the MAVLink removal plan is available as the next phase.
- Do not touch: Drive command gate, rover credentials, TLS policy, motor power or `main`.

## 2026-12-22 — Builder bench safety report received

- Done: recorded the owner-supplied builder report in [hardware integration](hardware-integration.md#22-december-2026--builder-bench-safety-report). Reported passes: manual-command loss, R12 E-stop, R12 RF loss and Jetson-to-ESP32 USB loss. Documentation only.
- Broken or risky: live R12 takeover from `app_only` was not formally run; `r12_only` does not block `arm` or `set_source`; times are command-to-zero, not wheel stop; behavior after USB replug needs confirmation. The supplied report text is cut off.
- Next: builder closes those points. App work stays offline or receive-only until then.
- Do not touch: Drive command gate, rover credentials, TLS policy or motor power.

## 2026-12-22 — Phase 353 lint, screen text and README baseline

- Done: fixed the `MissingPermission` lint error at `T12ReadOnlySerial.kt` with a function-scoped, justified annotation; the runtime permission check is unchanged. Corrected outdated text in Systems, Capabilities & limits and Robot Health. The README now leads with the Zenoh system and keeps older features under a historical heading. The owner approved a commit and push to a review branch, with no merge. See [Phase 353](phase-353-truthful-baseline.md).
- Verification: lint reports 0 errors and 31 warnings (baseline: 1 error, 31 warnings). The full JVM run had 685 tests, 1 failure and 1 existing skip. The failed test, `UdpTransportTest` datagram receipt, passed in the baseline run and in three forced re-runs of its class. Both APKs built. No phone, emulator or rover check was run.
- In progress: nothing.
- Broken or risky: that UDP test has a timing race (the transport delivers a datagram before updating its counter) and can fail intermittently. The new wording has not been viewed on a device. The legacy source still compiles, and no menu path to the older TCP and Analyze screens was found, although the owner asked in Phase 334 to keep those features. Physical control tests remain open.
- Next: owner reviews this branch. Proposed Phase 354 inventories and removes the old MAVLink source and settles how TCP and Analyze should work without it.
- Do not touch: Drive command gate, rover credentials, TLS policy, RTCM delivery, motor power or `main`.

## 2026-12-22 — Owner authorized current branch commit and push

- Done: owner requested one commit for the pending Phase 352 receive-only Zenoh display work and the dated hardware-status notes, followed by a push to the already authorized GitHub repository on `phase333-zenoh-migration`. The branch baseline is `472154d`; no private configuration, certificate, key, token or environment file is part of the changed-file list. The Phase 352 focused build and phone checks are recorded below; the hardware updates are documentation of owner/builder reports, not new physical tests.
- Broken or risky: the existing lint permission error and the unverified physical control tests remain open. Pushing source does not authorize rover operation or customer release.
- Next: retain the locked Drive gate and obtain measured bench-test results for control handover and link/command loss before command integration.
- Do not touch: rover credentials, TLS policy, motor power, and unrelated Desktop-branch history.

## 2026-12-22 — Owner reports manual-control bench test progress

- Done: owner reports items 1, 4, 5 and 6 of the latest six-item bench checklist were run. No measured results or test record were provided, so pass status is unverified. See [hardware integration](hardware-integration.md#22-december-2026--owner-reported-manual-control-bench-test-progress).
- Broken or risky: item 2, R12/app control handover and rejection of app commands under R12 ownership, and item 3, phone-link loss plus command-stream silence, have not been tested. These directly gate manual phone control. Actual physical stop times for all claimed tests remain undocumented.
- Next: builder runs items 2 and 3 on a secured bench and supplies sanitized pass/fail plus measured motor-output and wheel-stop times; provide the same result summary for items 1, 4, 5 and 6. Keep Drive locked until those results and command-route integration are reviewed.
- Do not touch: propulsion power, Drive command gate, private credentials or TLS policy. No app code change was part of that hardware-status update.

## 2026-12-22 — Builder explains current DEGRADED rover telemetry

- Done: owner relayed the builder's read-only Jetson check. IMU and ESP32 interfaces opened; GPS is present over USB but has no fix; the SBUS USB adapter opened but receives no valid frames; depth camera is unplugged and its driver/topic integration is missing; battery measurement and telemetry are absent. These explain the app's recent `DEGRADED`, `NO_FIX`, `SBUS_UNAVAILABLE` and `DEPTH_UNHEALTHY` labels without implying an app connection fault. See [hardware integration](hardware-integration.md#22-december-2026--builder-reported-jetson-interface-check).
- Broken or risky: the checks are builder-reported, and opened ports do not establish valid sensor measurements, motor output, physical stop or safe command authority. The app remains receive-only for this rover. The GPS correction delivery path, R12 frames and physical safety tests are outstanding.
- Next: builder restores/verifies R12 SBUS frames and independent stop/takeover, obtains a clear-sky GPS fix and traces RTCM delivery, and integrates the depth driver/topics before depth-based autonomy. Add a measured battery path before claiming battery health. Only then revisit a separately reviewed phone command sender and supervised bench acceptance.
- Do not touch: Drive command gate, motor power, private rover credentials or TLS policy. No code change was part of that builder-status update.

## 2026-12-22 — Phase 352 reported Zenoh telemetry on Operate and Map

- Done: the bounded receive-only Zenoh report retains validated coordinates for a separate, labelled map marker. Operate and Map show fresh reported mode, arming, RTK and speed; battery stays unavailable. The point disappears on stale receipt, disconnect, no fix or a conflicting disconnected/no-fix GPS component report. Center/Follow can target the reported point without adding it to command or planning state. The detail-screen clock race is fixed. See [Phase 352](phase-352-zenoh-operate-map.md).
- Verification: full offline JVM suite before the final review correction had 685 tests, 0 failures/errors and 1 existing skip; debug APKs built. After the correction, the focused observation test and both APK builds passed. The debug app and test APK installed with `adb install -r` on the A059 USB phone; two final landscape synthetic map/status tests passed, and disconnected plus marker captures were visually inspected. Original phone rotation was restored. The Pixel 3a emulator could not start with available disk space. Lint has one unchanged baseline `MissingPermission` error at `T12ReadOnlySerial.kt:68`; no rule was suppressed.
- Broken or risky: live rover GPS source age and physical position are unverified. Centering online maps can expose approximate area to the existing provider. Google Maps marker code compiled but was not visually tested. Drive commands and RTCM delivery remain unavailable for this rover; physical stop and R12 handover acceptance are still pending.
- Next: owner-entered, stationary live Zenoh display check with propulsion isolated, then builder-supplied GPS source-age and battery schema before claiming those readings as current. Resolve the independent lint finding before release. Commit and push authorization arrived after this phase was implemented.
- Do not touch: rover credentials, TLS policy, NTRIP, motor power, Drive command gate, or main-branch history.

## 2026-12-22 — Receive-only telemetry commit checkpoint

- Done: owner requested commit and push of the accumulated, mutually dependent receive-only Zenoh/T12 work in phases 340–351 on the current `phase333-zenoh-migration` branch. The staged file list contains app code, synthetic tests, handover/security records and phase notes only; no certificate, private-key, environment or properties file is staged. The changed-file secret-pattern scan found only fixture password assignments and PEM marker checks, with no key or token value. `git diff --cached --check` passed.
- Verification: the full offline `:app:testDebugUnitTest` run completed with 684 tests, 0 failures, 0 errors and 1 existing skip across 117 suites. Earlier focused A059 synthetic and landscape checks are recorded under Phase 351. This is not live rover or physical safety acceptance.
- Next: commit and push the current branch without changing the disabled command path; then run the owner-started, read-only live background trial when rover access is available.
- Do not touch: private map configuration, rover credentials, certificates, NTRIP, motor power or main-branch history.

## 2026-12-22 — Phase 351 read-only Zenoh background monitoring and reported values

- Done: with owner approval, Zenoh now claims the existing notification foreground service from manual Connect and releases it on explicit Disconnect or any session end. It no longer closes merely because the Activity receives `ON_STOP`. Android 13+ asks for notification permission before UI Connect; Android 14's connected-device prerequisite is met with the normal network-state manifest permission. No network-state operation, automatic reconnect, command, RTCM writer or new endpoint was added. Drive, Robot Health and Rover summary display only fresh, labelled Zenoh observations; battery and map position remain unavailable. See [Phase 351](phase-351-zenoh-background-monitoring.md).
- Verification: debug app and Android-test APK built with the owner's existing private map configuration, without printing or copying values. Two focused JVM observation tests passed. A059 synthetic tests passed individually for a 13-second background period with continuing telemetry and an active notification (1/1), Drive report visibility with locked controls (1/1), manual disconnect/reconnect dropping old samples (1/1), and failed service start releasing the receive reservation (1/1). An earlier four-test phone run also passed background receipt, stale-value clearing, router close/silence and page navigation (4/4) before final display-only edits. A disconnected landscape Drive capture was inspected; the new report card showed `NO CURRENT TELEMETRY` and no retained values. Temporary captures were deleted. The phone's original denied notification-permission state was restored after each synthetic run.
- Broken or risky: no live rover background trial, prolonged network-outage trial or process-death recovery has been verified. Android can still terminate the process or user-stop its foreground service. The notification permission is currently denied on this phone; the app will request it on the next UI Connect. The in-flight permission-dialog form retention compiled but was not exercised with private rover credentials. A fresh Zenoh report is unverified as physical rover identity, health, stop or control authority. Historical legacy screens and tests still exist elsewhere in this WIP tree.
- Next: owner-started, read-only live Zenoh trial with propulsion isolated: confirm notification and fresh accepted samples for two minutes foreground, two minutes background, then return to the app and verify freshness or an explicit failure. Do not operate motors or share credentials. No commit or push requested.
- Do not touch: rover commands, TLS policy, private certificates, NTRIP or propulsion power.

## 2026-12-22 — USB observation of fixed Zenoh session

- Done: at the owner's request, used filtered ADB UI snapshots that emitted only Zenoh status/freshness/counters and deleted each temporary phone hierarchy file immediately. At 13:10:53 local PC time, the session was open with 819 accepted/0 rejected samples but UI freshness was temporarily lost. By 13:11:24 it had reached 845 accepted/0 rejected and showed Zenoh off. At 13:11:43 the fixed close reason was `Monitoring stopped while app is in background.` A subsequent device check showed the phone awake and Mama GCS foreground again.
- Interpretation: telemetry had continued after the Phase 350 fix and no repeat `uplink_IOException` or `downlink_eof` was observed in this check. The app intentionally closes the receive-only session on `ON_STOP`; the cause of that transient background event (operator action, system transition or observation tooling) is unverified. Do not label it a router/lease failure.
- Next: if the owner needs continuous monitoring while the app backgrounds, review that as a separate lifecycle and safety design decision. For the current foreground-only feature, keep the screen awake and note whether the app leaves foreground during a trial. Do not initiate rover commands.
- Do not touch: credentials, TLS policy, NTRIP or motor power. No commit or push was requested.

## 2026-12-22 — Zenoh idle uplink fix installed for read-only trial

- Done: owner approved the narrow Phase 350 transport fix. The app-private Unix uplink read is now blocking, so an idle 250 ms read can no longer terminate forwarding before Zenoh keepalives. TLS downlink timeout and trust, UID gate, account, command gate and Zenoh lease settings remain unchanged. See [Phase 350](phase-350-zenoh-uplink-idle-fix.md).
- Verification: debug APK and Android test APK built. On A059, four targeted synthetic tests passed in 15.029 s: >12-second authenticated idle session forwarded later outbound frames and explicit close stopped the tunnel; wrong CA, missing key and wrong IP SAN still rejected. The owner confirmed Zenoh/NTRIP stopped; both APKs installed with `adb install -r` and data preserved. Diff whitespace review exited 0; scoped secret scan found no matches.
- Verification update: owner started a private read-only rover session; two filtered USB UI checks over 30 seconds apart both showed `Zenoh session open` and `Recent telemetry · unverified source`. Address, credentials, coordinates and raw telemetry were not reported. Accepted count was offscreen; exact sample rate was not measured.
- Broken or risky: this supports a sustained receive-only session past the earlier cutoff, but does not prove the Jetson router's earlier exact lease-close reason or physical rover readiness.
- Next: keep the session receive-only; if it closes, capture bounded first/last codes and timing. Rover command integration and physical stop tests remain separate gates before driving.
- Do not touch: rover commands, NTRIP forwarding, motor power, private credentials or TLS policy. No commit or push was requested.

## 2026-12-22 — Phone confirms local-socket idle timeout bug

- Done: Phase 349 debug APK installed on A059. Filtered read-only UI status showed first `uplink_IOException` at secure-session time 0 s, last `downlink_eof`, 171 outbound bytes, last outbound write 248 ms before the first event, and 50 accepted/0 rejected samples. A focused offline A059 instrumentation test verified that an idle Android `LocalSocket` with 250 ms receive timeout throws generic `IOException`, not `SocketTimeoutException` (`OK (1 test)`). See [Phase 349](phase-349-zenoh-closure-order.md).
- Broken or risky: the production uplink pump treats that generic idle-read exception as terminal and stops forwarding Zenoh's future outbound frames. This is an app-side bug strongly supported by device evidence; the router's exact later close reason remains unverified. The approved scope was diagnostics, so production socket timeout behavior has not been changed. Existing credentials/TLS validation remain unchanged.
- Next: obtain owner review for a narrow transport fix: make the local uplink read blocking and use explicit close for shutdown, keep TLS downlink timeout, then run a >10-second synthetic authenticated router test plus shutdown/TLS-negative checks before a data-preserving phone install and owner-entered read-only retry.
- Do not touch: Zenoh lease values, TLS trust, NTRIP, rover commands or motor power. No commit or push was requested.

## 2026-12-22 — Approved closure-order diagnostic built

- Done: owner approved Phase 349 Zenoh diagnostics. The tunnel now records first/last end events and first-end monotonic time. The post-open status shows fixed codes, session duration and app-to-router byte/write timing without displaying payloads or credentials. It no longer says the rover necessarily closed the stream. See [Phase 349](phase-349-zenoh-closure-order.md).
- Verification: focused JVM test and debug APK build passed after the final timing correction; `git diff --check` exited 0 with existing line-ending warnings. Scoped secret scan found no matches. After the owner stopped Zenoh, `adb install -r` reported `Success` on A059, preserving app data. No live trial result yet.
- Broken or risky: the root cause of the roughly 49–50-sample closures is still unknown. The builder's exact router lease/close reason is pending. The diagnostics do not alter TLS, Zenoh keepalives, commands, RTCM or automatic reconnect.
- Next: the owner runs one stationary read-only trial and reports only first/last codes, duration, outbound bytes, last-write age and accepted/rejected counts if it closes.
- Do not touch: private credentials, motor power or rover commands. No commit or push was requested.

## 2026-12-22 — Repeated 49-sample Zenoh EOF

- Done: owner supplied two screenshots of one read-only session: open but silent at 49 accepted/0 rejected, then closed at the same count with `Code: downlink_eof`. Together with the earlier 50/0 EOF, this makes a roughly 10-second termination pattern plausible at the builder-reported 5 Hz, but the images do not measure elapsed time and a separate owner-reported session was open at 30 seconds.
- Diagnosis limit: code inspection found both the uplink and downlink pump threads overwrite one shared `diagnosticStage`. A local Zenoh-side EOF could therefore occur first and later be overwritten by `downlink_eof`. The UI's `Rover closed` hint is stronger than this evidence supports. The app's no-valid-telemetry 10-second timer uses a distinct message and cannot alone explain the shown EOF. Zenoh Kotlin 1.10.2, not the app tunnel, constructs Zenoh keepalives; the tunnel forwards bytes but does not expose the timing of app-to-router traffic.
- Next: measure actual connect-to-close duration and ask the builder for the sanitized router close/lease reason for that exact attempt. If implementation is authorized, improve diagnostics to retain first and last tunnel end events plus outbound-byte timing, then run synthetic tests and a read-only phone trial. Do not alter Zenoh lease or security settings yet.
- Do not touch: credentials, TLS trust, rover commands or motor power. No implementation, commit or push was requested by the screenshot-only message.

## 2026-12-22 — Builder checked the foreground EOF window

- Done: builder reports router, telemetry bridge and launcher kept the same processes through the pictured window; telemetry kept publishing at 5 Hz without sequence reset, and default WARN logs show no router warning there. Builder also reports a roughly six-second Jetson Wi-Fi disconnect/channel switch shortly before 12:30 IST. These are builder-reported observations, not independent Jetson checks.
- Broken or risky: the phone's `downlink_eof` root cause remains unverified. 50 accepted samples at a reported 5 Hz suggest about 10 seconds, but accepted count is not a measured session duration. The phone's exact connect/close times, negotiated lease and outbound Zenoh keepalive traffic were not measured. The screenshot time is not necessarily the disconnect time. Zenoh Kotlin 1.10.2 owns protocol keepalives; Mama GCS's private TLS tunnel forwards the SDK bytes without constructing Zenoh frames.
- Verification update: owner reported the next stationary, foreground read-only Zenoh session was still open at 30 seconds. A deterministic 10-second lease close did not reproduce; intermittent transport loss remains possible. This is owner-reported duration, not an independent packet or router trace.
- Next: treat read-only telemetry as connected for the current trial. If another EOF occurs, capture only elapsed open time, accepted count and code, then correlate the exact attempt with sanitized Wi-Fi/router events. Do not change lease settings based on the earlier 50-sample count alone.
- Do not touch: lease/keepalive settings, TLS validation, rover commands or motor power without evidence and review. No commit or push was requested.

## 2026-12-22 — Foreground Zenoh stream ended with downlink EOF

- Done: owner supplied a screenshot showing `Code: downlink_eof`, 50 accepted and 0 rejected samples after reporting the session stayed open earlier. Read-only code inspection confirms `downlink_eof` is assigned when the TLS socket's rover-to-phone `InputStream.read` returns end-of-stream. The app remained foreground and awake per the owner's earlier clarification.
- Verification: the screenshot is direct UI evidence that secure Zenoh telemetry was accepted before the close. It does not identify which rover process, router, network device or TLS peer action caused the EOF. The app's 10-second no-valid-telemetry close uses a different message.
- Broken or risky: a later remote-stream close is reproducible in the supplied screen, but the server-side cause and exact close time are unknown. The UI says `Rover closed` as a broad operator hint; treat it as remote TLS EOF, not proof of a rover software fault. Drive/control and physical acceptance remain untested.
- Next: ask the builder to correlate sanitized router and telemetry-bridge events around the pictured 12:30 IST attempt: session termination reason, process restart/uptime, and whether telemetry stopped before the socket closed. Do not send credentials, addresses, coordinates or raw logs.
- Do not touch: TLS verification, rover commands, motor power or private credentials. No commit or push was requested.

## 2026-12-22 — Post-open Zenoh closure code installed

- Done: owner clarified Mama GCS stayed open and awake when the secure tunnel closed after 50 accepted, 0 rejected samples. Added a bounded post-open closure code using the existing internal tunnel stage; no TLS, transport, account, command or retry behavior changed. See [Phase 348](phase-348-zenoh-stream-close-diagnostic.md). Installed the debug update on A059 with `adb install -r` and app data preserved.
- Verification: focused three-case JVM test and debug APK build passed. The previous live 50/0 result is owner-reported. On the next owner-entered read-only retry, the owner reported the Zenoh session was still open; no new closure code was produced.
- Broken or risky: the previous closure cause remains unverified and may have been intermittent. This receive-only telemetry result does not establish rover command or physical safety acceptance.
- Next: if a foreground session closes again, collect only its fixed `Code: …` and accepted/rejected counts; compare with the builder's sanitized per-attempt service status before deciding on a client or rover fix.
- Do not touch: private credentials, TLS verification, rover commands or motor power. No commit or push was requested.

## 2026-12-22 — Phone accepted live Zenoh telemetry

- Done: owner reported the newly installed A059 app showed `Secure Zenoh tunnel closed` after `Accepted samples: 50` and `Rejected samples: 0`. This confirms a successful app-side secure Zenoh session and valid telemetry parsing for that attempt; the earlier handshake EOF did not persist throughout this retry. This is owner-reported screen evidence, not an independent Jetson readback.
- Broken or risky: the reason for the later tunnel closure is unknown. Source review shows the message is emitted when the private tunnel worker has stopped during an open session. The app also intentionally closes monitoring when it backgrounds; whether that happened in this attempt is pending operator clarification. No command or physical control acceptance is implied.
- Next: determine whether the app stayed foreground and awake through closure. If yes, inspect the bounded tunnel end stage and the builder's sanitized per-attempt disconnect reason before changing connection or retry behavior. Keep credentials and raw logs private.
- Do not touch: TLS verification, rover commands, motor power, or private credentials. No commit or push was requested.

## 2026-12-22 — Builder saw phone TLS handshake EOF

- Done: recorded the builder's latest per-attempt report: port 7447 saw the phone, but mTLS did not complete and no Zenoh account or subscription was reached. The server classified the close as TLS handshake EOF. Source review confirms Mama GCS trusts the selected CA and does not pin the old rover-server certificate fingerprint. Added a bounded internal-stage code to the app's secure-open failure message; see [Phase 347](phase-347-zenoh-tls-stage-code.md).
- Verification: focused two-case JVM test and debug build passed. A059 returned to ADB and `adb install -r` reported `Success`, preserving app data. Builder log is a reported server observation, not an app-side TLS diagnosis. Earlier payload-free phone TCP port check succeeded.
- Broken or risky: the app-side TLS failure class remains unknown until the owner-entered retry. Do not infer wrong Zenoh password or account policy from a handshake that ended before authentication.
- Next: retry one owner-entered read-only session and capture only the fixed status/code. If it reports a TLS failure, use that code and the builder's sanitized client/server stage to isolate the cause; do not inspect or share keys.
- Do not touch: certificate trust/hostname verification, private files, rover commands, NTRIP forwarding or motor power. No commit or push was requested.

## 2026-12-22 — Phone can reach Zenoh port; app failure category pending

- Done: after the owner reported `Zenoh secure connection failed`, added fixed, non-secret hints for known tunnel stages. See [Phase 346](phase-346-zenoh-connection-diagnostics.md). Installed the debug update on A059 without clearing data.
- Verification: focused two-case JVM test and debug APK build passed. A payload-free phone TCP probe to the builder-reported port 7447 returned reachable. No rover command or private credential was sent by that probe. Port reachability does not establish TLS or Zenoh authentication.
- Broken or risky: the owner retried and reported the generic fallback, `Secure Zenoh connection failed. Check the rover network, certificate and Zenoh account.` The internal tunnel stage is still unclassified from the customer UI. The builder's successful mTLS client run is independent of Mama GCS on this phone.
- Next: ask the builder for the sanitized result of this specific phone attempt: whether it reached 7447, completed mTLS with the `mama_gcs` client certificate, and passed Zenoh account/access control. Alternatively expose a bounded, fixed internal-stage code in a separate diagnostic update. Keep private values and raw logs out of chat.
- Do not touch: cert verification, plain TCP 5765, rover commands, RTCM forwarding or motor power. No commit or push was requested.

## 2026-12-22 — Builder reports protected Zenoh ready for phone retry

- Done: recorded the builder's report that the protected Zenoh service is listening on 7447, the launcher is active on 5766, plain TCP 5765 remains closed, and an updated rover server certificate now includes the Jetson's current local IPv4 in its IP SAN list. The CA and `mama_gcs.crt` are unchanged; the matching `mama_gcs.key` is being transferred separately through a private channel.
- Verification: builder-reported mTLS/IP verification and an end-to-end `mama_gcs` Zenoh client received three fresh `rover/v1/telemetry` samples; builder reported disarmed rover state. These are not independent Mama GCS phone results. No private key, password, or token was received by Codex.
- Broken or risky: the phone's last app attempt failed at local certificate loading before network access. The key transfer and a successful app-side TLS/Zenoh/telemetry result are still unconfirmed. No physical actuator or control acceptance follows from the builder's telemetry check.
- Next: after the owner privately receives `mama_gcs.key`, select it with the unchanged CA/client cert on the phone, connect to the current rover IPv4 on the same LAN, and report only the app's sanitized status and accepted-sample count. Keep T12 disconnected because the app permits one receive path at a time.
- Do not touch: credential material, rover commands, motor power, disabled plaintext 5765, or certificate verification. No commit or push was requested.

## 2026-12-22 — Builder report on T12 and protected TCP blockers

- Done: recorded the builder's new report without reading or copying credential material. The current rover sends no Bluetooth SPP telemetry; the optional wired R12 UART bridge is disabled. The builder says `mama_gcs.key` exists, matches `mama_gcs.crt`, and will be transferred privately. The builder also reports only the launcher running, with the ROS 2/Zenoh stack stopped.
- Verification: these are builder-reported Jetson facts, not independent phone or Jetson readbacks. The A059's earlier T12 open socket with zero bytes is consistent with the reported disabled transmit path. The phone's earlier certificate-loading failure preceded any IP/TLS attempt.
- Broken or risky: the builder reports the Jetson's current Wi-Fi IPv4 is absent from the rover server certificate's IP SAN list. This app currently accepts a direct IPv4 and verifies the IP SAN, so copying the client key alone will not make the present direct-IP TLS connection succeed. The optional bridge's default format includes MAVLink; the owner has requested a non-MAVLink rover app path.
- Next: have the builder start the protected stack and establish a stable Jetson IPv4 covered by the rover certificate, or reissue only the rover server certificate with the current IP SAN under the same trusted CA. Receive `mama_gcs.key` privately and select it with the matching client certificate/CA on the phone. Then perform one read-only port 7447 trial and report only the sanitized status. T12 telemetry requires a separately enabled, documented JSON UART/radio bridge and app decoder; do not infer it from an open SPP socket.
- Do not touch: certificate verification, private key values, motor control, radio firmware/configuration or plain TCP 5765. No commit or push was requested.

## 2026-12-22 — Zenoh certificate-loading diagnosis

- Done: after the owner's A059 TCP attempt showed `Zenoh certificate loading failed`, added fixed, non-secret messages for known local TLS file errors. This stage precedes network and account authentication. See [Phase 345](phase-345-tls-file-diagnostics.md).
- Verification: focused two-case JVM test and debug APK build passed. Installed on A059 with `adb install -r`; app data was preserved. The rebuilt app still has both private map provider configurations. No private certificate, key, URI, account or rover address was read or logged; no live network attempt was initiated by this update.
- Broken or risky: the owner has not yet reported the new status after reselecting the three files. The actual cause may be an unreadable/incorrect file, certificate validity, key format or mismatch. Port 7447 and Zenoh auth were not reached in the observed failed attempt.
- Next: read only the new fixed status message after a local retry, then address that specific file category before checking network or account issues.
- Do not touch: TLS validation strength, credential material, Drive, NTRIP forwarding or rover commands. No commit or push was requested.

## 2026-12-22 — Live T12 socket with no incoming bytes

- Done: inspected the updated A059 phone through ADB while the owner had T12 connected. Mama GCS showed `T12 serial socket: OPEN`, `Received: 0 bytes · 0 chunks`, and rover telemetry unverified in two status captures. No serial data or rover command was sent.
- Verification: the second capture still showed zero received data; the phone did not report a socket error. This confirms only that no bytes reached the app during the observed interval. The synthetic T12 receive tests from Phase 344 passed earlier; they do not verify the current radio path.
- Broken or risky: the builder's last supplied stack description had `r12_uart` off and provided no deployed non-MAVLink Jetson-to-R12/T12 Bluetooth payload contract. An open phone-to-T12 SPP socket does not establish that the Jetson publishes data into that path. The cause of the silent socket is not yet proven.
- Next: ask the builder whether the current rover intentionally forwards telemetry from Jetson to T12 Bluetooth SPP, and if so obtain the exact serial endpoint, framing, output rate and a non-secret transmit-byte counter. For immediate read-only rover telemetry, disconnect T12 and use the separately configured secure TCP/Zenoh 7447 path with private materials entered locally.
- Do not touch: rover control, radio firmware/configuration, NTRIP forwarding or motor power based on this observation. No commit or push was requested.

## 2026-12-22 — Phone map build configuration

- Done: diagnosed the blank map after the Phase 344 phone install. This checkout had no `local.properties`, so the first APK had neither map key even though the owner's Desktop project held both. Rebuilt the debug APK with both existing private keys supplied as process environment variables and the installed Android SDK path, then installed it on A059 with `adb install -r` (app data preserved). No key was copied into the checkout or committed.
- Verification: `:app:assembleDebug` succeeded; generated app BuildConfig had a nonempty MapTiler key and `GOOGLE_MAPS_CONFIGURED=true` without printing either value. A059 install succeeded, and a local screen capture showed MapLibre satellite world imagery loading in landscape. Google Maps runtime behavior and local rover-area tiles were not tested.
- Broken or risky: private keys are embedded in the debug APK as required by the existing map providers; provider restrictions, network coverage and Google Maps billing/key authorization were not independently verified. Rover position remains unavailable until Zenoh telemetry is mapped into the app.
- Next: if a particular Google Maps layer still fails, read its in-app error on the phone and verify the Google Cloud Android key restrictions and enabled API without sharing the key. Keep map keys private and out of Git.
- Do not touch: rover command paths, NTRIP credentials or map key values. No commit or push was requested.

## 2026-12-21 — Phase 344 choose Bluetooth or secure TCP

- Done: with the owner's one-at-a-time choice, put T12 Bluetooth and secure TCP/Zenoh first in Systems. Added a process-local receive-link reservation so one opening/open method blocks the other, and an explicit paired-T12 selector for the two names already recorded in the hardware notes. See [Phase 344](phase-344-rover-connection-choice.md).
- Verification: debug and Android-test APKs built. JVM suite reported 677 tests, 0 failures/errors and 1 existing skip before a final layout-only reorder. Focused Pixel 3a Android tests passed 24/24 after the reorder, including full synthetic Zenoh telemetry, fake T12 reception and navigation. The screenshot fixture was then corrected to use the app's theme Surface; its focused rerun passed 1/1. The refreshed landscape chooser capture was inspected. No real endpoint or credentials were used.
- Broken or risky: the phone's last T12 pairing attempt was rejected by Android; an older successful SPP probe saw zero bytes. There is still no deployed non-MAVLink T12 payload/bridge contract. The current secure TCP method is mTLS Zenoh on 7447, and installed live connectivity is unverified. Plain TCP 5765 remains disabled by the builder's latest report.
- Next: restore T12 pairing with the remote's documented procedure, or enter the private Zenoh materials and current Jetson LAN address locally for an operator-supervised, propulsion-isolated read-only TCP trial. Get the builder's T12 serial bridge format before displaying rover telemetry or sending RTCM over Bluetooth.
- Do not touch: Drive, motor power, launcher start/stop, credential files, RTCM sender or production release. This implementation request did not authorize commit or push.

## 2026-12-21 — Phase 343 T12 receive-only panel and pairing blocker

- Done: added a separate customer T12 Bluetooth screen for an operator-opened paired Classic serial socket and receive byte/chunk counters. There is no writer, decoder, RTCM forwarder or rover-state promotion. See [Phase 343](phase-343-t12-receive-panel.md). Earlier [Phase 342](phase-342-t12-readonly-probe.md) successfully opened the phone's T12 SPP socket but saw zero bytes in a bounded window.
- Verification: debug/test build and JVM suite passed; three focused fake-socket tests passed on Pixel 3a. A data-preserving A059 update and one display-only landscape navigation test passed, and the T12 screenshot was visually inspected. The private map build configuration was removed from the checkout after the build.
- Broken or risky: the A059 no longer has a bonded Classic `T12_485`. The panel and independent read-only probe agree; Android pairing reports “Couldn't pair / connection rejected.” No current live T12 socket or rover payload was verified. The screen intentionally leaves rover telemetry, RTK delivery and Drive unavailable.
- Next: restore T12 Bluetooth pairing with the remote's documented procedure; then recheck the socket and counts. Obtain the deployed T12/R12/Jetson payload and receipt contract before implementing telemetry or corrections over this link.
- Do not touch: rover commands, RTCM forwarding, credentials, motor power or claims of live rover control. No commit or push is authorized by the panel implementation approval.

## 2026-12-21 — Phase 341 receive-only private Zenoh connector

- Done: with explicit owner approval, added an app-private, one-use Unix socket relay that applies selected-CA mTLS, client certificate/key and server IP SAN verification before forwarding Zenoh protocol bytes to port 7447. The customer receive-only form is enabled, requires all TLS files and account credentials, subscribes only to `rover/v1/telemetry`, and closes on disconnect/background or ten seconds without valid telemetry. Drive, launcher commands and rover correction delivery remain disabled. See [Phase 341](phase-341-private-zenoh-receiver.md).
- Verification: final debug/test APKs and JVM tests built (`674` tests, `0` failures/errors, `1` existing skip). Pixel 3a final synthetic suites passed `15/15` UI/lifecycle and `11/11` private-socket/TLS tests. A focused router-loss test passed. Disconnected landscape form was visually inspected; emulator booted with no ANR. No real rover, phone, private credentials or actuator commands were used.
- Broken or risky: process-death socket cleanup, operator-phone behavior and installed-rover telemetry remain unverified. A native Zenoh session can stay logically open after router closure, so the app closes after ten seconds without valid telemetry. This is receive-only monitoring; physical stop, R12 E-stop/takeover and command authority gates remain open.
- Next: review the diff and perform a separately authorized, operator-supervised, propulsion-isolated read-only connection on the phone using private credentials entered locally. Verify fresh telemetry, wrong-credential handling and loss display before considering any vehicle-state mapping. Do not infer safe motion from telemetry alone.
- Do not touch: Drive commands, launcher start/stop, RTCM sender, motor power or customer release based on these offline tests. No commit or push is authorized by this implementation approval.

## 2026-12-21 — Phase 340 same-socket offline isolation check

- Done: strengthened the test-only Android private-socket probe with a positive Zenoh/mTLS telemetry exchange on the **same bound socket** after a separate app UID's failed attempt. A distinct log marker fixed an initial false failure from matching the helper's own filesystem-socket control. See [Phase 340](phase-340-private-socket-isolation.md).
- Verification: corrected Pixel 3a API 34 focused run reported `OK (5 tests)`; build succeeded. Boot and window checks passed before/after; the temporary helper app was removed. The final test-method rename still needs a final-source build. No phone, rover endpoint or private credentials were used.
- Broken or risky: this is emulator-only evidence. The customer Zenoh form remains disabled; hostname, wrong/public CA, client-certificate, lifecycle and phone gates for a production local mTLS proxy remain. Drive stays locked. The builder's reported live stack is not app readback.
- Next: obtain review of the concrete receive-only proxy design in Phase 340, then implement and test it before any supervised, propulsion-isolated rover telemetry trial.
- Do not touch: production Connect guard, credentials, live endpoint, launcher/control/RTCM senders or motor power based on this test-only result.

## 2026-12-21 — Builder reports live protected Zenoh stack

- Done: recorded the owner's redacted builder report that the mTLS launcher on 5766 accepted `stack_start`, protected Zenoh 7447 is running, plaintext 5765 is disabled, authentication negative checks passed, and 13 `rover/v1/telemetry` samples advanced. See [dated Phase 320 intake](phase-320-builder-control-reply.md#2026-12-21-follow-up--builder-reports-protected-stack-running) and [hardware integration](hardware-integration.md).
- Verification: these are builder-reported live checks and SHA-256 prefixes, not Codex or Mama GCS readback. The reported mode 0 / `armed=false` does not independently measure motor power or stop behavior. No app network connection or hardware command was made in this intake.
- Broken or risky: Phase 339's Android caller-isolation test is still red, so the customer Zenoh receiver remains disabled. Physical driver/wheel stop, ESP32 loss, and live R12 E-stop/takeover tests remain outstanding; Drive remains locked.
- Next: resolve the Android secure receive-only transport gate, then perform an operator-supervised, propulsion-isolated app telemetry check against the installed stack. Keep physical fault/authority acceptance separate before any powered command trial.
- Do not touch: live command publisher, arming/modes, motor power or customer release based on builder status alone.

## 2026-12-21 — Phase 339 offline private-socket Zenoh probe

- Done: test-only Android proof showed the pinned Zenoh client can use a filesystem Unix socket inside the app's private cache, and a one-use Android mTLS proxy delivered timestamped synthetic telemetry while rejecting an unselected CA with zero forwarded bytes. No production transport, dependency, customer UI or command path changed. See [Phase 339](phase-339-private-socket-probe.md).
- Verification: test/helper APK build passed. Exact-final Pixel 3a five-test focused suite had 3 passes and 2 failures. The filesystem separate-UID test remained red because the helper reported `socket not found` rather than the strict required permission-denial result; the socket was bound and the helper's own filesystem socket worked. The new abstract-socket peer-UID test was also red: Android denied the helper connection before the server could read peer credentials. A transient test worker-leak finding was fixed and absent in the final run. No rover or outside endpoint was contacted.
- Broken or risky: cross-UID caller isolation is not accepted by the test gate. Automatic approval review rejected weakening the filesystem assertion to accept `socket not found` because it might mask a setup error. The abstract-socket test did not establish a peer-UID policy. Hostname/public-root, process-death, other-phone and installed-rover gates remain open. Customer Zenoh stays disabled and Drive locked.
- Next: resolve the exact cross-UID failure without weakening the gate, or independently prove caller isolation through another mechanism; only then consider a separately reviewed production transport design. The builder still must start and verify the secured installed Zenoh stack with propulsion isolated, and physical stop/RC trials remain outstanding before control.
- Do not touch: production connection, real rover, credentials, command publisher, motor power or customer release based on this partial synthetic result.

## 2026-12-21 — Phase 338 separate-app loopback probe

- Done: added a test-only Android helper with a different UID and a fixed synthetic localhost marker; no production source or network route changed. See [Phase 338](phase-338-other-app-loopback-probe.md).
- Verification: Pixel 3a API 34 focused suite passed 3/3 after the helper was moved temporarily from restricted standby bucket 50 to active bucket 10. The earlier timeout, including on closed port 1, was an emulator standby restriction, not proof of local isolation. The helper's bytes crossed the one-use listener into the GCS-owned mTLS socket. No real rover, credentials, or outside endpoint was used.
- Broken or risky: the test-only localhost listener has no caller authentication. The byte counter does not prove the marker was parsed as a valid Zenoh message. Customer Zenoh remains disabled and Drive locked; the tunnel must not become a production route.
- Next: design and independently test a caller-isolated local transport or a pinned Zenoh SDK with private-CA-only trust. Retest wrong/public CA, process death and timestamped telemetry before any read-only rover trial.
- Do not touch: production tunnel, real rover connection, command authority or customer release based on this experiment.

## 2026-12-21 — Phase 337 test-only Zenoh mTLS tunnel feasibility

- Done: added one Android instrumentation experiment for a one-use loopback TCP listener that performs selected-CA mTLS to a synthetic Zenoh router before forwarding bytes. Production networking, dependencies, customer Zenoh form, NTRIP and Drive were not changed. See [Phase 337](phase-337-loopback-tunnel-probe.md).
- Verification: final Android test APK built; Pixel 3a focused tunnel suite passed 2/2 with explicit router timestamps. The correct synthetic CA delivered telemetry; an unselected CA failed with zero forwarded bytes. No phone, real rover, private credentials or network service was used in this phase.
- Broken or risky: any app may reach a loopback TCP listener; this test does not authenticate its local peer. Real public-WebPKI rejection, different-UID hostile peer, process-death cleanup, phone behavior and installed-rover acceptance remain untested. A passing test-only tunnel is not a production transport or physical safety evidence.
- Next: separately design local-peer isolation and one-use authority before considering a production tunnel. Require an independently simulated other-app connection, wrong/public CA, expiry, background/process-death and timestamped receipt tests. Keep customer Zenoh disabled and Drive locked.
- Do not touch: live rover, Jetson services, credentials, production tunnel, command authority or customer release based on this synthetic result.

## 2026-12-21 — Phase 336 offline Zenoh private-trust investigation blocked

- Done: compared the pinned Android SDK's configuration with upstream Zenoh and reran the exact Android config probe on Pixel 3a. Recorded the decision and evidence in [Phase 336](phase-336-zenoh-private-trust-investigation.md). No production code or dependency changed.
- Verification: the fresh Pixel 3a probe and an owner-requested A059 USB phone probe each reported one test failure: pinned 1.10.2 rejects `use_public_pki:false` while the other probed inline TLS fields parse. The first phone attempt was invalid because its older app lacked the test's TLS class; with matching APKs it reproduced the result. The original phone APK was restored with a matching SHA-256 and its temporary backup deleted. The test companion APK remains updated. Instrument process exit 0 does not override the JUnit failure. No real certs, credentials, rover or private endpoint were used.
- Broken or risky: the private-CA-only, wrong/public-CA and timestamped Zenoh acceptance gates remain unmet; customer connection stays disabled. An app-local mTLS tunnel is only an unreviewed alternative because it would add a local listener and authority boundary.
- Next: identify a published pinned Android Zenoh artifact with private-roots-only control, or review a separately scoped local tunnel design. Prove all synthetic trust and telemetry gates before a supervised read-only rover trial.
- Do not touch: public-PKI fallback, customer Zenoh enablement, live rover services, propulsion or Drive controls on this evidence.

## 2026-12-21 — Phase 335 protected rover status, Zenoh blocked by SDK trust control

- Done: the obsolete plaintext rover JSON diagnostic route was removed. A session-only, CA-pinned mTLS launcher `stack_status` check now requires client certificate/key, token and echoed request ID; the UI clears inputs on exit/background and expires status after 10 seconds. The customer Zenoh connection form is disabled because its private-CA-only setting is unsupported by pinned Android SDK 1.10.2. See [Phase 335](phase-335-mtls-client.md).
- Verification: exact-final JVM suite and debug APKs built (674 tests, 1 skip); synthetic launcher suite, public Zenoh entry-point guard, and three disconnected UI tests passed together (13/13) on Pixel 3a. Zenoh session-open tests remain red because the required setting is rejected; the exact-final config probe isolates it. No real rover, phone, credential or private endpoint was used.
- Broken or risky: there is no working secure Zenoh telemetry receiver yet. The builder reported installed 5766 pre-mTLS until restart and protected 7447 stopped. Selected PEM and token are not persisted, but JVM/native copies are not zeroable. No physical stop, R12 or installed-stack acceptance evidence exists.
- Next: prove private-CA-only trust with a pinned Android Zenoh implementation, then rerun the real timestamped synthetic fixture and wrong-CA rejection before a supervised read-only installed-rover test. Keep NTRIP caster-only and Drive locked.
- Do not touch: public-PKI/unencrypted fallback, live Jetson services, propulsion, command authority or customer release. Source publication does not authorize physical operation.

## 2026-12-21 — Phase 334 caster-only NTRIP restored and phone-checked

- Done: with the owner's explicit scope approval, added a separate NTRIP caster monitor in Systems → Analyze → NTRIP. It accepts a session-only masked URL, requires HTTP opt-in, offers format checking and the existing alternate caster request profile, then shows caster bytes/rate, validated and rejected RTCM, first-byte timing, bounded fixed-text events, and an explicit unavailable rover-delivery state. The receiver loop uses the existing bounded client/framer and has no rover output. GGA remains visibly disabled because no trusted fresh rover GPS-to-GGA adapter exists. The prior receive-only TCP diagnostic route remains restored. See [Phase 334](phase-334-legacy-removal.md).
- Verification: synthetic loopback caster test passed with one valid and one corrupt RTCM frame and zero forwarded frames. Exact-final `:app:testDebugUnitTest` passed (674 tests across 112 suites; 1 existing skip, 0 failures/errors). Debug app and Android-test APKs built. Two focused disconnected UI tests passed on the A059 USB phone: NTRIP landscape (after an initial disabled-checkbox semantics failure was fixed) and TCP diagnostics; ignored visual evidence is `app/build/phase334-caster-landscape.png`. Phone install preserved app data. The previously approved private map build configuration was used only for the APK build and removed afterward; its values were not displayed or committed. `git diff --check` passed.
- Broken or risky: `:app:lintDebug` was interrupted after `lintAnalyzeDebug` stalled, so no lint result is claimed. No private caster, GGA, T12, TCP correction sender, Zenoh receiver, or live rover test was run. NEAR may still return zero bytes without GGA, and Android process termination can end this Activity-owned session. Legacy protocol source remains in the checkout; this is not the completed migration or a customer release.
- Next: get the builder's current Android-facing RTCM receiver format/acknowledgement and a trusted fresh rover GPS source, then separately implement and test GGA and correction delivery with explicit evidence. Keep Drive locked and rover values unavailable until their Zenoh mapping and physical stop gates are verified.
- Do not touch: live rover commands, propulsion, firmware, the private caster account, or customer release based on this disconnected phone check. This checkpoint is not a customer release.

## 2026-12-21 — Phase 334 scope corrected: keep connectivity and diagnostics

- Done: the owner clarified that T12 Bluetooth remote, TCP, app-managed NTRIP/RTCM and Analyze must remain while MAVLink/ArduPilot are removed. The Phase 334 decision draft now reflects this correction; no production source deletion was made. The existing receive-only TCP JSON diagnostic screen is visible again from Systems/Analyze, and its disconnected UI assertion compiles. Both debug APKs built; the UI test could not run because no Android device/emulator was attached. The supplied builder specification exposes raw RTCM on ROS 2 `/rtcm`, but does not specify a current Android-facing T12 payload, TCP 5765 RTCM command or native `rover/v1/*` RTCM key. See [Phase 334](phase-334-legacy-removal.md).
- In progress: preserve the working feature workflows while replacing protocol-bound adapters. The current customer shell still has unavailable rover values and Drive locked.
- Broken or risky: the existing Bluetooth NTRIP sender wraps corrections in MAVLink; it cannot become a non-MAVLink Jetson correction path by changing labels. Forwarded-byte counts cannot be claimed until the builder defines and verifies the receiver route. Existing old code still compiles in this checkout.
- Next: the owner will obtain the deployed rover's non-MAVLink T12/TCP/Zenoh telemetry and RTCM input contract, including accepted payload and receipt evidence. Then implement and test each adapter without touching rover commands. Do not clear app data or enable Drive.

## 2026-12-21 — Phase 333 USB phone display check

- Done: owner-approved data-preserving debug install on A059 USB phone using the existing private build configuration only during compilation. The temporary `local.properties` copy was removed after build. A phone screenshot exposed portrait operation, so `MainActivity` now requests landscape as the owner specified. The rebuilt app stayed 2392×1080 after the phone's original auto-rotation settings (1/0) were restored.
- Verification: `:app:assembleDebug` passed after the manifest edit. Direct disconnected-screen inspection showed Google map imagery, `Zenoh off · unverified`, unavailable rover position and measurements, unavailable telemetry/mode/battery in Systems, and locked Drive controls. Local screenshots are in ignored `app/build/phase333-phone-*.png`; `git diff --check` passed. No Android instrumentation, live rover, caster, or physical stop test was run.
- Broken or risky: this only checks the customer display and orientation on one phone. Legacy source removal, lint, full Android gates, Zenoh telemetry mapping, protected router acceptance and physical safety evidence remain open. This follow-up and the earlier checkpoint remain WIP, not a customer release.
- Next: finish the legacy source migration and full verification separately. Keep Drive locked and do not operate the rover from this phone build.

## 2026-12-21 — Zenoh-only customer-shell migration in progress

- Done: the owner chose removal of the legacy rover protocol/features and asked that map, health and RTK values remain unavailable until validated Zenoh integration. The Android entry point no longer starts legacy vehicle/Bluetooth/TCP view models. The shell connection shortcut now opens read-only Zenoh telemetry; the dashboard and Systems summary show unavailable measurements rather than old rover readings. Legacy setup categories were removed from the normal navigation. See [Phase 333](phase-333-zenoh-only-migration.md).
- In progress: the old protocol implementation, internal routes, tests and source references still exist and must be removed in subsequent migration edits. This is not yet a completed source removal or releasable build.
- Verification: current source compiled; 673 JVM tests in 111 suites passed with 1 existing skip; debug and Android-test APKs compiled. Lint was interrupted after several minutes without a result. No visual check or operator-phone install. `git diff --check` passed.
- Broken or risky: the latest builder report says the protected launcher is installed and rejects missing tokens, but the Zenoh/ROS 2 stack is stopped; port 7447 and wrong-account rejection remain untested live. The app has no Zenoh adapter for map, battery, GPS/RTK or health. Current Bluetooth NTRIP forwarding is unavailable from the normal app flow.
- Next: remove the remaining legacy routes and dependencies, replace required customer screens with truthful Zenoh-backed or unavailable states, and run full Android/JVM/UI gates on a healthy device. Keep Drive locked.
- Do not touch: live rover commands, services, firmware, motor power or customer release. The owner requested a commit and push of this in-progress checkpoint; it must stay separate from a release branch.

## 2026-12-19 — Phase 332 read-only Zenoh session authentication

- Done: added session-only Zenoh account/password entry to the fixed read-only telemetry screen, with bounded input, password masking/IME, generic failure, and form collapse while connected. The ViewModel refuses missing/oversized credentials before network open and uses the existing Zenoh `usrpwd` configuration. No command publisher, authority gate input, storage, dependency or permission changed. See [Phase 332](phase-332-zenoh-readonly-auth.md) and D-332-01.
- Verification: final exact-source Gradle JVM/APK/lint gate passed (673 JVM tests, 1 existing skip; lint 29 warnings). The final Pixel 3a synthetic suite passed 12 Android tests against disposable authenticated loopback routers. Pre/post 20-second emulator health checks passed. Disconnected landscape form inspected; original rotation restored and emulator stopped.
- Broken or risky: the builder reports the protected Jetson router and updated launcher are still not installed/running. No real credential, live rover, phone matrix, installed-router or physical-stop test occurred. Plain `tcp/` remains unencrypted and does not prove server identity; transient SDK/native credential handling is not independently audited. Drive stays locked.
- Next: after the builder's supervised propulsion-isolated installation, separately verify a read-only authenticated connection and rejection on the installed stack. Keep the physical stop/R12 tests and command authority work as separate gates.
- Do not touch: live launcher/service, real motor power, Drive enablement or customer release based on these synthetic checks. Phase 332 was committed and pushed as `41fda15`.

## 2026-12-19 — Phase 331 Android Zenoh timestamped receipt resolved in synthetic tests

- Done: pinned Eclipse Zenoh Android SDK and matching JNI artifacts to 1.10.2. Added synthetic normal-timestamped protected-router and actual read-only ViewModel receipt checks. Earlier 1.10.0/1.10.1 crash records remain intact. See [Phase 331](phase-331-zenoh-sdk-resolution.md).
- Verification: debug and Android-test APK builds passed. Pixel 3a focused timestamp tests passed; combined protected-router and read-only UI suite passed 11 tests. Pre/post 20-second emulator health observations passed. No live rover, phone or real credentials were used.
- Broken or risky: no installed-Jetson, other-phone or release-build acceptance; 1.10.2's native behavior beyond the synthetic fixture remains unverified. Protected deployed command revision and physical stop/RC evidence are still outstanding. Drive remains locked.
- Next: review this small dependency/test diff, then test receive-only status against the installed protected rover when available and physically isolated. Keep control integration separately gated.
- Do not touch: production command sender, launcher, real rover movement or customer release based on this synthetic result. The owner subsequently authorized a commit and push of this scoped change.

## 2026-12-19 — Phase 330 pinned Zenoh 1.10.1 trial failed

- Done: owner-approved isolated trial built with `zenoh-kotlin-android:1.10.1` and matching 1.10.1 JNI artifacts. The normal timestamped synthetic sample again crashed the Pixel 3a app process with the same JNI `Timestamp` class-loading error. Restored the source pin and runnable tests exactly to 1.10.0 baseline. See [Phase 330](phase-330-zenoh-sdk-trial.md).
- Verification: trial app/test APK builds passed and pre-test emulator health passed. Focused 1.10.1 timestamped instrumentation crashed. Source rollback was confirmed by empty diff for the version catalog and test file; restored 1.10.0 APKs rebuilt and 2 safe synthetic tests passed, followed by a 20-second health observation.
- Broken or risky: timestamped Zenoh receipt remains a process-crash risk in the read-only app screen. The post-rollback pass does not turn the failed 1.10.1 trial into a pass. No installed-rover or physical safety evidence changed.
- Next: review upstream JNI behavior or a later pinned SDK in a separate scoped trial; require a normal timestamped receive pass before retaining any dependency change.
- Do not touch: Drive enablement, launcher, real rover commands or production router timestamp settings based on this trial.

## 2026-12-19 — Phase 329 Zenoh timestamped-sample crash isolation

- Done: test-only comparison showed synthetic authenticated router command, forbidden-key, ack and telemetry routing pass when the fake router disables timestamps. Normal timestamped router delivery had crashed the pinned 1.10.0 JNI SDK in Phase 328. See [Phase 329](phase-329-zenoh-sample-crash.md).
- Verification: final Android test APK build passed; 2 focused Pixel 3a tests passed, with pre/post 20-second health checks. No production dependency, runtime transport, phone or rover changed.
- Broken or risky: timestamped sample delivery remains a process-crash risk for the read-only Zenoh screen. The fixture does not establish the exact JNI root cause or installed-router behavior.
- Next: separately review a pinned newer Zenoh Android dependency trial, then prove normal timestamped sample delivery and existing UI behavior before updating production. Keep Drive locked.
- Do not touch: live rover commands, launcher, motor power or production router timestamp settings based on this test-only result.

## 2026-12-19 — Builder Jetson deployed-state clarification

- Done: recorded the builder's reported deployed state in the [Phase 320 addendum](phase-320-builder-control-reply.md). Protected Zenoh and the updated launcher exist in the workspace but are not installed live; 7447 and 5765 are stopped. The active older 5766 launcher accepted an unauthenticated `stack_status` without `req_id`.
- In progress: controlled deployment planning and independent installed-state readback. No deployment or live command was executed here.
- Broken or risky: all three physical stop/USB/R12 trials remain untested. Software/PTY and safe-neutral ESP32 timings are not wheel or driver stop measurements. The app is receive-only and Drive locked.
- Next: plan a reversible, propulsion-isolated launcher/stack update with the builder, then verify protected access and measure the three physical fault responses before rover operation.
- Do not touch: live service restart, port 5766 stack commands, real motor power or Drive enablement on this evidence alone.

## 2026-12-19 — Phase 328 Android Zenoh loopback authentication

- Done: added a test-source-only Pixel 3a loopback router check with disposable synthetic credentials and default-deny ACL configuration. Native session open rejected anonymous and wrong-password clients and accepted the fixture account. See [Phase 328](phase-328-zenoh-loopback-auth.md).
- Verification: final Android test APK built; one focused native authentication test passed. Pre-test and final post-test 20-second emulator health observations passed. No rover or phone was contacted.
- Broken or risky: the attempted message-routing ACL test crashed the Android process in the pinned Zenoh JNI SDK while converting a received sample (`io.zenoh.jni.time.Timestamp` class-loading error). It was removed from the final runnable suite. ACL delivery, ack/state correlation through the router, installed rover security and physical stop remain unverified. The existing receive-only Zenoh screen may share this callback risk.
- Next: investigate the JNI callback crash in a separately scoped test, then prove allowed/denied routing before any production command integration. Inspect deployed router and physical stop/RC evidence when available.
- Do not touch: production Zenoh transport, Drive enablement, real rover commands, secrets or motor power under this test phase.

## 2026-12-19 — Phase 327 offline protected-Zenoh contract fixture

- Done: added test-source-only fake-peer/client review for the newer builder-reported token, `req_id`, ack/state, 400 ms manual, 3 s autonomous, ping and RC takeover rules. No production sender, endpoint, permission or Drive gate changed. See [Phase 327](phase-327-protected-zenoh-offline-contract.md).
- Verification: focused JVM test command passed on exact-final source (7 tests, 0 failures/errors/skips); no socket or native Zenoh session exists in the new fixture. `git diff --check` passed. No live rover or emulator was used.
- In progress: installed protected revision, boot/session replay rule, encrypted transport, and physical stop/RC proof remain open. The fixture represents reported behavior only.
- Broken or risky: the test peer implements its own reported rules; it cannot authenticate the installed rover or measure motors. The app remains receive-only and Drive locked.
- Next: review deployed readback and the three physical fault records when available; then separately design a fail-closed production command client with authenticated identity and negative tests.
- Do not touch: live rover commands, launcher, motor power or Drive enablement under this offline phase.

## 2026-12-19 — Builder evidence reconciliation

- Done: reconciled the newly pasted redacted protected-Zenoh note with earlier Phase 320 records and already supplied ESP32/ROS bridge material. The builder reports router access control, token/`req_id` correlation, AUTO/GUIDED app-loss policy, RC takeover rules and software/serial timing checks. These are reported revision claims, not independent installed readback. See the dated [Phase 320 addendum](phase-320-builder-control-reply.md).
- In progress: confirm the installed protected revision and physical stop/RC behavior; the app remains receive-only with Drive locked.
- Broken or risky: the note explicitly leaves motor-driver output decay, ESP32 USB disconnect, and live R12 RF behavior untested. Its request `mode:4`/ack `mode:1` example needs interpretation. Plain `tcp/` authentication does not establish encryption.
- Next: use the already supplied schema for offline negative tests; ask the builder only for installed-state evidence and the three physical test records when available. Do not re-request the existing bridge, PlatformIO, command-key or startup descriptions.
- Do not touch: live command publishing, launcher installation, motor power or field operation under this evidence review.

## 2026-12-19 — Phase 326 keyed satellite map check

- Done: owner-approved MapTiler-key debug APK built and installed on Pixel 3a with app data preserved. Satellite selected in landscape; original Streets preference and display settings restored. No production source changed. See [Phase 326](phase-326-keyed-satellite-map-check.md).
- Verification: Gradle assembleDebug passed; generated MapTiler key was nonempty without printing its value; pre/post emulator health checks passed. Redacted MapLibre logs showed DNS failure resolving `api.maptiler.com` for the satellite style. Ignored screenshot `app/build/phase326-satellite.png` shows the failure state.
- In progress: actual satellite tiles and attribution remain unverified until a test device resolves the provider host. No rover command readiness conclusion.
- Broken or risky: the map error card overlaps the disconnected-position card in Operate landscape. The ignored debug APK contains a client-side map key and must not be published as an artifact. The protected command writer and physical stop evidence remain outstanding.
- Next: perform a networked satellite acceptance check and separately scope the card-overlap fix.
- Do not touch: live rover commands, caster credentials, production command boundary or motor power under this map phase.

## 2026-12-19 — Phase 325 wide landscape Drive check

- Done: visually inspected the existing Drive side-column layout on the Pixel 3a emulator at a temporary 2800×2000 landscape viewport. The map, Zenoh status, unavailable stop, disabled actions and 12-item locked gate stayed readable. No production code changed. See [Phase 325](phase-325-wide-drive-layout-check.md).
- Verification: pre/post 20-second emulator health checks passed. The 2400×1600 override selected the compact branch; 2800×2000 exercised the wide branch. Ignored screenshots are in `app/build/`; original display and rotation settings were verified after restoration.
- In progress: no authenticated command-session provider or verified physical stop. No customer release or physical-operation conclusion.
- Broken or risky: this isolated checkout's debug APK omitted both map keys although the owner's Desktop checkout has them in its ignored `local.properties`; map tiles were therefore outside the check. Disconnected synthetic data does not prove live layout. Rover status still includes legacy aircraft-oriented telemetry labels.
- Next: scope rover-specific status copy cleanup separately, or review the builder's protected deployed command revision and propulsion-isolated stop measurements before an app sender design.
- Do not touch: live rover commands, production command boundary, port 5766 or motor power under this visual-only check.

## 2026-12-19 — Phase 324 read-only Zenoh status on Drive

- Done: Drive now shows the same unverified Zenoh receive-age chip as Operate and opens the existing Zenoh telemetry details on tap. The chip reuses the Activity-owned receive session; the MAVLink badge stays separate. `ControlScreen` still requests default-false `DriveSafetyGate` evidence and renders all drive actions disabled. See [Phase 324](phase-324-drive-zenoh-status.md) and D-324-01.
- Verification: focused label JVM tests (2), debug and androidTest APK builds, and one synthetic Pixel 3a Drive UI test passed. Pixel 3a passed pre/post 20-second health checks. Landscape inspection showed the chip readable and the details page disconnected after tap; exact commands and ignored screenshots are in the phase report. Original rotation was restored and the test emulator stopped.
- In progress: no authenticated command-session provider or verified physical stop. No customer release or physical-operation conclusion.
- Broken or risky: the Zenoh status reports unverified receipt only; it cannot establish identity, authority or motor safety. The protected deployed writer and measured stop/RC handover evidence remain outstanding.
- Next: review the builder's protected, correlated deployed command revision and propulsion-isolated stop measurements before a separately approved sender design.
- Do not touch: live rover commands, the production command boundary, port 5766 or motor power under this display-only phase.

## 2026-12-19 — Phase 323 Drive gate evidence terminology

- Done: renamed two MAVLink-specific categories in the pure Drive gate to authenticated command peer and fresh pinned-vehicle state for the planned Zenoh control path. All 12 evidence facts still default to false. `ControlScreen` still passes no evidence, and commands remain disabled. See [Phase 323](phase-323-drive-gate-terminology.md), [hardware integration](hardware-integration.md) and D-323-01.
- Verification: focused `DriveSafetyGateTest` (3 JVM tests) and `:app:assembleDebug` passed; the Pixel 3a `FoundationUiTest#primaryScreensRemainNonOperational` passed (1 Android UI test) with the rebuilt app. A landscape visual check showed both renamed checklist rows readable and still `REQUIRED`. Both Pixel 3a cold boots had unrelated initial Google/launcher/System UI ANRs; their events were preserved, then pre/post 20-second health observations passed after Android's Wait action. Exact commands and ignored evidence paths are in the phase report. No physical hardware or live network peer was contacted.
- In progress: protected deployed command-session contract, independent evidence providers and measured physical-stop behavior are still absent. No customer release conclusion.
- Broken or risky: a pure synthetic gate cannot authenticate Zenoh, establish exclusive authority or prove a stop. Builder reports current command listeners are unauthenticated, while R12 E-stop and motor-output stop timing remain untested. The shell still has a legacy MAVLink connection badge and Pixel 3a's cold boot was not clean.
- Next: obtain the protected, correlated deployed revision and propulsion-isolated measurements before designing any production command sender.
- Do not touch: production command transport, process-control port 5766 or real rover motion under this offline gate phase.

## 2026-12-19 — Phase 322 locked Drive wording

- Done: the compact Drive header now says commands are locked, and both the lock panel and persistent footer require verification of an independent physical stop before operation instead of assuming one is available. Disabled controls, `DriveSafetyGate`, map, telemetry and transports are unchanged. See [Phase 322](phase-322-drive-stop-wording.md) and D-322-01.
- Verification: the final `:app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` build passed (79 tasks: 14 executed, 65 up-to-date), and the focused `FoundationUiTest#primaryScreensRemainNonOperational` passed (1 test) on the existing Pixel 3a emulator. Pixel 3a passed 20-second Android health gates before and after. Landscape screenshots at 2220×1080 show the warning, disabled controls and persistent footer readable; paths and exact command are in [Phase 322](phase-322-drive-stop-wording.md). The earlier `Swastik_phone` health failure remains recorded there. Pixel 3a's original rotation settings were restored and it was stopped.
- In progress: no customer release conclusion; physical stop and control-path evidence remain outstanding.
- Broken or risky: the builder reports the R12 E-stop remains untested, so the wording is a requirement, not proof that a stop exists. The underlying future `DriveSafetyGate` still has MAVLink-specific evidence names; any Zenoh control design needs separate review.
- Next: obtain the protected command and measured physical-stop evidence before scoping any production control integration.
- Do not touch: production command sender, live rover, motor power or process-control service under this copy-only phase.

## 2026-12-19 — Phase 321 offline control-loss review

- Done: added a pure JVM test-source assessment of the builder-reported MANUAL and AUTO/GUIDED app-link loss, `app_only` RC stick behavior, and the distinction between an ack/software neutral output and a synthetic measured motor output. No production source, command sender, rover endpoint or stored data changed. See [Phase 321](phase-321-offline-control-loss-review.md) and D-321-01.
- Verification: the focused `SyntheticControlLossReviewTest` JVM run passed (5 cases; 35 Gradle tasks, 7 executed and 28 up-to-date). No emulator, phone, rover, caster or network peer was contacted.
- In progress: review against the builder's eventual protected, correlated deployed protocol and propulsion-isolated measurements. This model is a proposed interpretation, not installed-rover evidence.
- Broken or risky: current deployed command access remains builder-reported as unauthenticated; autonomous modes can continue after app-link loss; physical stop and R12 E-stop remain untested.
- Next: obtain the builder-side protected protocol and measured bench results. Keep the production command path disabled until a separate reviewed integration phase.
- Do not touch: production control transport, process-control port 5766 or real rover motion under this offline phase.

## 2026-12-19 — Phase 320 builder control reply intake

- Done: reconciled the builder's new redacted command and safety reply with Phase 317; the command formats are already known and need not be requested again. See [Phase 320](phase-320-builder-control-reply.md), [hardware integration](hardware-integration.md) and D-320-01. No app runtime code changed.
- In progress: builder-side protected command access and correlated request/state protocol, deployed firmware readback, and propulsion-isolated physical stop/authority tests.
- Broken or risky: builder reports plain unauthenticated listeners on 5765, 7447 and 5766; manual has no ack; `app_only` ignores RC sticks/mode (only the physical E-stop can override); AUTO/GUIDED continue after app-link loss. The PTY neutral-output test is software-only, the described ESP32 350 ms cutoff is not yet flashed, and Jetson/ESP32 disconnect and physical E-stop are untested on hardware. These are control blockers, not app UI defects.
- Next: ask the builder for a protected, request-correlated deployed revision and a propulsion-isolated bench record with measured motor-driver/wheel response for the specific failure cases. Do not request the already supplied key names or JSON fields again.
- Do not touch: production command publisher, port 5766 start/stop/restart, real rover motion or motor power based on this builder reply.

## 2026-12-19 — Phase 319 Operate source labels

- Done: the existing `VehicleState` connection chip and disconnected map overlay now explicitly say MAVLink, while the separate Zenoh chip still says unverified. Only UI copy and matching UI assertions changed; no transport, command, map data or source-authority logic changed. See [Phase 319](phase-319-operate-source-labels.md) and D-319-01.
- Verification: `:app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed, and `git diff --check` passed. Lint was stopped after a prolonged analysis step without a result. The test-started `Swastik_phone` emulator booted but failed the health gate because Android showed an error dialog; no instrumentation or landscape screenshot was taken. It was stopped.
- In progress: synthetic landscape check of the longer labels on a healthy emulator or disposable phone before customer release. Owner diff review remains open.
- Broken or risky: the new labels clarify source only. Zenoh telemetry remains unauthenticated and cannot establish rover identity or control authority; the MAVLink map feed remains separate.
- Next: when a healthy test device is available, run the changed UI assertions and inspect the landscape Operate layout; rerun lint on a machine with enough resources. Builder-provided protected command and physical-stop evidence is still required before live control integration.
- Do not touch: live rover/router, motor power, operator phone/data or caster credentials for this copy-only phase.

## 2026-12-19 — Phase 318 Operate Zenoh monitor

- Done: the manually connected receive-only Zenoh session now survives foreground navigation, and a compact unverified freshness chip on Operate opens its detail screen. Activity background/exit still closes the session; no auto reconnect, command publisher, global `VehicleState` merge, map position change or persisted host was added. See [Phase 318](phase-318-operate-zenoh-monitor.md) and D-318-01.
- Verification: JVM XML reports 659 tests (0 failures/errors, 1 existing SITL skip), including stale/lost age boundaries; debug app build passed. After a test-only Compose state-access correction, Android test APK and lint passed (0 errors, 30 warnings). A healthy `Swastik_phone` emulator returned `OK (6 tests)` for the focused Zenoh class, including foreground retention, recent/silent chip states, background closure and receive-only behavior. Direct landscape screenshot review found the chip readable without resizing the map; imagery was unavailable in this isolated build. The emulator's original rotation settings were restored and it was stopped.
- In progress: owner diff review and real-map imagery check on an appropriately configured disposable build; no real rover was contacted.
- Broken or risky: unauthenticated LAN telemetry can be spoofed; foreground navigation now keeps that receive socket open. The chip labels all reports unverified and cannot establish rover identity, component freshness, motor safety or control authority. Phase 317 builder evidence remains pending.
- Next: review the builder's protected, correlated command and physical-stop evidence when supplied. Keep live command integration separately gated; no repeated request for the already supplied Zenoh keys.
- Do not touch: live rover/router, process-control port 5766, motor power, operator phone/data or caster credentials under this synthetic UI phase.

## 2026-12-18 — Phase 317 rover command-authority handoff

- Done: after the owner's approval, drafted a versioned **proposed** builder/app command-authority contract, acceptance matrix and short builder request. It uses the already recorded Zenoh schema and Phase 316 result; no app sender, endpoint, permission, dependency, credential or rover action was added. See [Phase 317](phase-317-control-readiness.md) and D-317-01.
- In progress: builder review of the proposed contract and independent readback of the installed router, bridge, arbiter, ESP32 and stop path.
- Broken or risky: current command/ack path is reported unauthenticated and uncorrelated; RC/app priority descriptions conflict; no propulsion-isolated stop timing is measured. Passing fake-peer tests do not qualify physical movement.
- Next: obtain the specific builder acceptance packet in Phase 317, then scope a separately reviewed protected app sender and negative tests. Keep field movement behind its own hardware procedure and authorization.
- Do not touch: live Zenoh command keys, port 5766 process control, motor power, rover configuration, phone data or caster credentials under this documentation phase.

## 2026-12-18 — Phase 316 offline Zenoh command contract

- Done: added Android test-source-only fake Zenoh peers for the builder-supplied mode, ack, telemetry and manual command keys. The initial fixture passed three focused tests; the full JVM/build/lint gate passed. After a timestamp-progression fixture correction, both exact-final APKs installed successfully and the focused `Swastik_phone` instrumentation returned `OK (3 tests)` with clear pre/post emulator health checks. See [Phase 316](phase-316-zenoh-command-contract.md) and D-316-01.
- In progress: owner review; no production command sender exists.
- Broken or risky: both existing AVDs had Google Play services ANRs on earlier attempts; a later healthy boot permitted the final run. The supplied ack has no request ID and is broadcast; router authentication, exclusive RC/app authority and physical stop remain unverified.
- Next: establish protected, correlated command authority and independently verify the installed Jetson-to-ESP32/stop path before scoping a live app sender. The passing fake-peer test is not a physical-operation gate.
- Do not touch: the real rover/router, port 5766 process control, Zenoh command keys on a real network, motor power, operator phone/data or caster credentials under this test-only phase.

## 2026-12-18 — Rover control answers reconciled

- Done: consolidated the already supplied Zenoh/TCP command, acknowledgement, watchdog, startup, RC/app and stop descriptions at the top of [hardware integration](hardware-integration.md). The prior request for these same command keys and formats was mistaken. No app code, network connection or rover command changed.
- In progress: use the supplied Zenoh JSON bridge listing for an offline fake-peer command contract and identify the actual installed safety path before any live integration.
- Broken or risky: the supplied router/bridges are unauthenticated; `manual` has no acknowledgement; early and later RC-priority descriptions conflict; source text and claimed hashes do not establish installed behavior or physical motor stop.
- Next: scope an offline-only Zenoh manual-control contract test from the recorded schema, then review its command boundary and failure behavior. Installed bridge identity, protected transport, exclusive RC/app authority and propulsion-isolated stop evidence remain later real-rover gates.
- Do not touch: real rover/router, ports 5765/5766/7447, motor power, arm/manual/goal/stack commands, caster credentials or operator phone data under this record-only correction.

## 2026-12-18 — Phone map-key build correction

- Done: rebuilt the current debug APK from this isolated checkout with both existing `MAPTILER_API_KEY` and `GOOGLE_MAPS_API_KEY` supplied as process-local build variables from the ignored desktop `local.properties`; installed with `adb install -r` on the A059 phone without clearing data. No key values were printed or committed, and no production source changed.
- Verification: `:app:assembleDebug` passed; generated `BuildConfig` reported Google Maps configured; on the phone, Google map tiles loaded on Operate after the update. The earlier MapTiler satellite tiles had also loaded. The rover remained disconnected; no hardware path was tested.
- Cause/risk: the previous isolated-checkout APK was built with only the MapTiler key, leaving Google Maps unconfigured even though its key existed in the desktop checkout. Future isolated builds need both build-time keys when both providers are expected. Google Maps loading on this debug phone does not establish release-key restrictions or customer build readiness.
- Next: for a release build, verify the intended Google key restrictions against the release signing certificate and test both selected basemaps on the release artifact.

## 2026-12-18 — Phase 315 offline Zenoh receive-path resilience

- Done: added fake-loopback Android tests for invalid/oversized samples, silence and recovery, 160-message burst, disconnect/reconnect, activity background and screen exit. No production source, dependency, permission, build setting or destination changed. See [Phase 315](phase-315-zenoh-resilience.md) and D-315-01.
- Verification: app/test APK build passed. Pixel 3a failed its pre-install health check with a System UI ANR and was stopped without dismissing it. On the healthy `Swastik_phone` disposable AVD, an initial combined lifecycle fixture had one timeout; after splitting the checks, focused instrumentation returned `OK (6 tests)`. Post-test window and event-log health checks were clear. The final offline gate passed with 659 JVM tests (1 existing SITL skip), both APKs and lint (0 errors, 30 warnings); 18 of its 97 tasks executed and 79 were up-to-date. No live rover or phone was used.
- In progress: owner review and secured-router/customer release prerequisites.
- Broken or risky: router remains unauthenticated; cached component reports lack individual age; native opening timeout and pre-bound sample-copy memory are uncharacterized. The test fixture's initial combined background/re-entry timeout is retained in the report.
- Next: obtain protected router configuration and component-health source age before separately authorized real-router observation.
- Do not touch: live rover/router, port 5766 process control, Zenoh command keys, arm/manual/goal, motor power, caster credentials, operator phone/data or the older dirty Phase 311–312 checkout.

## 2026-12-18 — Phase 314 receive-only native Zenoh telemetry

- Done: owner-approved pinned Zenoh 1.10.0 production dependency, manual Systems screen, exact `rover/v1/telemetry` subscription, bounded JSON parser, local receipt-age display and session cleanup. Component states are labelled unverified reports; no command publisher, RTCM path, global vehicle-state update or saved endpoint was added. See [Phase 314](phase-314-zenoh-receive.md) and D-314-01.
- Verification: full offline gate passed with 659 JVM tests (1 existing SITL skip), both debug APKs and lint (0 errors, 30 warnings); final exact-test-code lint rerun also passed. Initial emulator parser test failed because its fixture regex was invalid on Android; after correcting the fixture, focused Pixel 3a instrumentation returned `OK (2 tests)` for parsing and a fake loopback Zenoh feed. Landscape review found the controls readable and the footer accessible after one scroll; pre/post emulator health checks were clear. The emulator's rotation was restored and the test-started instance stopped. Final scope/secret review found no production command path or credential; `git diff --check` passed. No commit or push was requested.
- In progress: owner diff/dependency review, secured-router integration and customer release gate. The supplied deployed hashes/source and live router behavior have not been independently verified.
- Broken or risky: current router has no authentication/TLS and listens on all interfaces; LAN data can be spoofed. The bridge can keep cached component values while refreshing its top-level timestamp, so component freshness cannot be established. The all-ABI debug APK is 158.4 MB; release size impact and native connection timeout remain open.
- Next: obtain authenticated router configuration and component-health source age/invalidation, then perform a separately authorized read-only rover observation. Keep control integration separate.
- Do not touch: live rover/router, port 5766 Start/Stop/Restart, Zenoh command keys, arm/manual/goal, motor power, caster credentials, operator phone/data or the older dirty Phase 311–312 checkout.

## 2026-12-18 — Phase 313 offline startup acceptance proposal

- Done: added a test-source-only startup gate and fake loopback client in an isolated checkout. A matching STARTING acknowledgement is intermediate; only a later correlated READY report with disarmed/inhibited/core-ready fields succeeds. Bad preflight, malformed/stale/unsafe replies, EOF and silence fail closed. The client refuses port 5766 and its fake labels cannot operate the deployed JSON watchdog. See [Phase 313](phase-313-offline-startup-contract.md) and D-313-01.
- Verification: 7 focused tests passed; the full offline JVM run reports 658 tests across 107 suites, 0 failures/errors and 1 skipped existing SITL case. Source compilation used cached tasks on the full run. Final `git diff --check` passed; changed-file, source-reference and credential-assignment scans found only the scoped test/docs files and no production reference or apparent secret. No Android or physical test occurred. No commit or push was requested.
- In progress: builder confirmation of the deployed watchdog request/reply, identity, authenticated transport, independent disarmed/inhibited evidence and physical stop. Owner review and customer release gates remain open.
- Broken or risky: the fake booleans and READY report cannot prove rover identity or motor state. The supplied real listener remains unauthenticated; process RUNNING is not ready to drive. This proposal must not be wired into the app.
- Next: obtain the versioned installed service and a builder-reviewed protected startup contract, then scope any production integration separately.
- Do not touch: real port 5766/rover, stack start/stop/restart, arm/manual/goal, motor power, caster credentials, phone data or the older dirty Phase 311–312 checkout.

## 2026-12-18 — Phase 310 synthetic watchdog check on phone

- Done: the owner-approved data-preserving debug install and focused test ran on an authorized USB phone. Six fake-loopback watchdog protocol tests and one landscape UI test passed. Direct visual review found the status, warning, address entry, Check button and safety footer readable without an ANR. The generated phone screenshot was removed after a local QA copy was retained. See [Phase 310](phase-310-watchdog-phone-acceptance.md).
- In progress: no app code change in this phase. Owner diff review and customer release gates remain open.
- Broken or risky: live watchdog identity, authentication, ROS 2 readiness and physical motor-stop behavior remain unverified. The status screen must not be treated as permission to start or move the rover.
- Next: obtain the installed port 5766 service revision and a builder-approved authenticated startup and physical-stop design before planning any app Start integration.
- Do not touch: real port 5766/rover, stack start/stop/restart, arm/manual/goal, motor power, caster credentials or unrelated work without a separate scoped authorization.

## 2026-12-18 — Phase 309 manual rover software status

- Done: added Systems → Rover software status for one explicit, fixed `stack_status` request to operator-entered local IPv4 port 5766. The reply is bounded, typed, short-lived and labelled unverified. No start/stop/restart, rover command, saved host, global connection state or safety authority was added. See [Phase 309](phase-309-watchdog-status-screen.md) and D-309-01.
- In progress: visual acceptance on a healthy Android device. Final lint/test-APK compilation passed; 651 JVM tests and five synthetic protocol tests passed. One semantic landscape UI test passed, but its raw screenshot showed a System UI ANR. The later cancellation case compiled but did not run.
- Broken or risky: the installed watchdog, authentication, ROS 2 readiness and physical stop remain unverified. Its builder-supplied source describes an unauthenticated cleartext listener. A spoofed LAN status can look valid. The existing Pixel 3a emulator was stopped after its ANR.
- Next: perform visual review on a healthy device without connecting to the real watchdog; rerun the added cancellation case there. Obtain authenticated service and physical safety evidence before considering any Start path. Owner diff review and release gate remain open.
- Do not touch: real port 5766/rover, owner phone or data, `stack_start`/stop/restart, arm/manual/goal, motor power or unrelated work. No commit or push authorized for this phase.

## 2026-12-18 — Phase 308 offline watchdog status probe

- Done: added an Android instrumentation-only localhost probe for the builder-described `stack_status` exchange on the boot watchdog protocol. It sends exactly one status request to a fake ephemeral loopback peer and has no production port 5766 route or start/stop/restart command. See [Phase 308](phase-308-watchdog-status-probe.md) and D-308-01.
- Verification: the offline Android test APK built; focused instrumentation returned `OK (3 tests)` for valid, malformed, silent, closed and oversized synthetic replies. Pretest emulator health was clear, but posttest System UI and Google service ANRs mean healthy-emulator acceptance failed. The AVD was stopped without dismissal or wipe. No live rover or phone was contacted.
- In progress: no further implementation in this bounded phase. The owner subsequently requested a commit and push; see Git history for the resulting revision.
- Broken or risky: port 5766's deployed service/source and reply behavior are unverified. The builder-described plain TCP watchdog has no authenticated app authority. Its presence at boot does not prove the ROS 2 stack or physical stop is running.
- Next: obtain the running watchdog implementation, safe startup defaults, authenticated transport plan and disarmed/physical-stop evidence. Do not add a production Start action or claim emulator acceptance from this run. Recheck the final diff and owner review before any release.
- Do not touch: live rover, operator phone/data, port 5766 on a real network, `stack_start`/stop/restart, arm/manual/goal commands, motor power or unrelated checkout work.

## 2026-12-18 — Phase 307 receive-only rover JSON bridge

- Done: drafted D-307-01 and added a separate Systems → Rover JSON bridge screen for the owner-supplied port 5765 JSON telemetry contract. Local IPv4 only; it is receive-only, bounded, session-only, and never updates the MAVLink vehicle state or sends commands/RTCM. Navigation away closes its socket. See [Phase 307](phase-307-rover-json-telemetry.md).
- Verification: full offline JVM/build/lint gate succeeded before the final small screen-disposal edit; final JVM/build gate succeeded afterward. The final debug APK passed 3 focused synthetic parser/loopback tests on the existing Pixel 3a. Landscape inspection showed the address field and Connect action together. Final exact-code lint, deployed rover interoperability and physical behavior remain untested. The test AVD's rotation was restored and it was stopped.
- In progress: no further implementation in this bounded phase. The owner subsequently requested a commit and push; see Git history for the resulting revision.
- Broken or risky: plain TCP does not authenticate the source or encrypt the feed. The supplied bridge description is not installed-source/runtime evidence. Mode/arming/ESTOP display is an unverified report, not proof of physical state or permission to operate. Existing MAVLink/NTRIP paths remain the app's live telemetry routes.
- Next: obtain deployed bridge/source identity and an authenticated transport design before merging JSON data into customer vehicle status or adding any send path. Owner diff review and lint on the exact final code remain before any customer release.
- Do not touch: live rover, operator phone/data, caster credentials, commands, existing MAVLink correction path or unrelated checkout work.

## 2026-12-18 — Phase 306 two-session Zenoh lifecycle probe

- Done: owner-approved test-only extension of the standalone Zenoh Android probe. A second session connects to a loopback listener, delivers a synthetic sample, rejects a put after close, and delivers again after a new sender session opens. The existing single-session test also passed. See [Phase 306](phase-306-zenoh-two-peer.md) and D-306-01. Production app source, build, permissions and rover endpoint are unchanged.
- Verification: offline probe instrumentation APK build succeeded (4 executed, 43 up-to-date tasks). Existing Pixel 3a API 34 passed pre/post boot and ANR checks, and Android instrumentation returned `OK (2 tests)`. Probe packages were removed and the test-started Pixel 3a instance shut down. The already-running Swastik_phone AVD had a System UI ANR; no test was run on it, and it was shut down without data reset. No physical rover or phone test occurred.
- In progress: none for this bounded phase.
- Broken or risky: distinct sessions in one emulator process and a configured loopback address do not prove packets traversed TCP or establish rover interoperability, security or automatic reconnection. The Pehelwan bridge contract remains unavailable.
- Next: obtain the running rover Zenoh bridge source or versioned key/payload/security contract, then review a receive-only app adapter and production dependency decision separately.
- Do not touch: deployed rover, operator phone/data, caster credentials, live command gate or unrelated main checkout.

## 2026-12-18 — Phase 305 isolated Zenoh Android SDK probe

- Done: with owner approval, added a standalone sample at `tools/zenoh_sdk_probe` pinning `zenoh-kotlin-android:1.10.0`; production Mama GCS dependencies, permissions and source remain unchanged. Its min SDK 30 test APK compiles, and one synthetic loopback pub/sub instrumentation test passed on the existing Pixel 3a API 34 emulator. See [Phase 305](phase-305-zenoh-sdk-probe.md) and D-305-01 for resolved native ABIs, artifact hashes, permission/size review and exact commands.
- In progress: none for the isolated probe.
- Broken or risky: this does not verify the running rover's Zenoh keys/payloads, endpoint security or physical behavior. The 73.9 MB all-ABI probe APK is not a production size estimate. Native binary provenance and transport confidentiality still need production review.
- Next: obtain the running Pehelwan Zenoh bridge source or versioned contract; then design a receive-only adapter with synthetic source/version/freshness/failure tests and a separate production dependency review.
- Do not touch: live rover, phone data, caster credentials, command gate or unrelated main checkout.

## 2026-12-18 — Phase 304 Android minimum API 30

- Done: on explicit owner request, changed `defaultConfig.minSdk` from 26 to 30, removed newly obsolete lower-API branches in foreground-service and cutout handling, and updated the current README compatibility note. See [Phase 304](phase-304-android-min-sdk.md) and D-304-01. The Phase 303 Zenoh migration contract remains pending; no Zenoh SDK or adapter was added.
- Verification: the final offline Gradle build, fresh 648-test/105-suite JVM run and lint succeeded. The APK and both processed debug manifests declare min SDK 30; lint has 0 errors and 13 pre-existing warning categories. The first run lacked `ANDROID_HOME`; a process-only SDK path resolved it. See the [phase report](phase-304-android-min-sdk.md) for exact commands and cached-task distinctions. No phone install or rover test occurred.
- In progress: none for this scoped SDK-floor change.
- Broken or risky: Android 8–10 devices cannot install the updated APK. The selected Zenoh artifact's actual Android/ABI compatibility and the running rover schema are unknown.
- Next: inventory customer Android versions and obtain the Zenoh bridge contract before choosing a dependency or integrating telemetry.
- Do not touch: operator phone data, deployed rover, live command gate, credentials or unrelated main-checkout work.

## 2026-12-18 — Pehelwan Zenoh target architecture recorded

- Done: recorded the owner's intended CAN Bus / ROS 2 DDS / Zenoh over IP layering and the Android migration boundary in [Phase 303](phase-303-zenoh-migration-boundary.md). MAVLink is an optional compatibility adapter in the target design; current app and supplied source still contain MAVLink paths. This is a documentation-only correction, not a verified deployed topology.
- In progress: obtain the running Zenoh bridge source or versioned key/payload contract, including port 5765's role. The owner will share it later.
- Broken or risky: the app has no Zenoh adapter. Removing MAVLink or adding an SDK now would break existing telemetry/RTCM or guess the rover schema. Android min SDK 26 versus the upstream Zenoh Kotlin README's stated min SDK 30 needs artifact-specific review. Live command authority, physical stop and actual rover routes remain unverified.
- Next: review the bridge contract, then scope a receive-only Zenoh adapter with fake-endpoint tests and a separately reviewed dependency/build decision. Keep movement and app stop unavailable.
- Do not touch: deployed Jetson/ESP32, motor power, private endpoints/credentials, current phone data, or unrelated main-checkout work.

## 2026-12-17 — Phase 302 ESP32 target-build input inventory

- Done: added a bounded, path-free [local inventory](../firmware/esp32_motor_bridge/phase302_build_inventory.py) and [build-input report](phase-302-esp32-build-inputs.md). It checks allowlisted profile/package versions, source and selected generated-header hashes, and visible physical-output flags. Phase 301 was committed/pushed as `16f435f` before this work.
- Verification: five synthetic privacy/size/flag tests passed; the initial Windows include-path parsing failure was corrected and rerun. Windows staged/original and local Ubuntu staged inventories exited 0. The local platform remains unpinned and PlatformIO plus generated MAVLink headers are unavailable. No target build, artifact, network access, hardware, app or data change. Final diff/secret/link checks are in the phase report. Changes are uncommitted/unpushed; no commit request was made.
- In progress: obtain the flashing workstation's historical PlatformIO Core/platform/framework/toolchain versions and generated-header provenance, plus reviewed inventory JSON. Installed package manifests alone do not prove what was flashed.
- Broken or risky: a target compile and output artifact remain blocked; Phase 301 fake-pin success does not prove a deployed stop. The physical motor-channel contract, Jetson route and RC/app arbitration remain unverified.
- Next: compare builder evidence with the staged source hash, review and pin exact build dependencies in a separate scoped change, then perform a compile-only target build with output disabled. Physical stop requires a separately authorized propulsion-isolated procedure.
- Do not touch: installed ESP32/Jetson, motor power, live app commands, upload ports, rover parameters, private paths/credentials, phone data or main checkout's unrelated edits.

## 2026-12-17 — Phase 301 staged ESP32 invalid-servo gate

- Done: owner-approved repository-only gate rejects an expected-source SERVO_OUTPUT_RAW as one two-motor command if SERVO1 or SERVO3 falls outside 900–2100 us, immediately zeros fake PWM, invalidates servo freshness, and waits for a fresh valid frame. See [Phase 301](phase-301-esp32-invalid-servo.md) and D-301-01. Phase 300 was committed/pushed as `d061967` before this work.
- Verification: promoted Phase 300 simulated-output assertion failed before the fix and passed after. Four C++11 fake-pin host variants pass with warnings as errors; staged tests cover stop during motion, no stale servo-time refresh, inclusive bounds, invalid bounds and fresh-frame recovery. Final diff/link/secret review is in the phase report. No target build, hardware, serial, phone, network or Android test occurred. Changes are uncommitted/unpushed; no commit request was made.
- In progress: confirm actual motor channel contract, installed ESP32 source/binary and pinned target dependencies; the Phase 299 Jetson runtime inventory is still outstanding.
- Broken or risky: real MAVLink frame handling, electrical stop, independent emergency stop and RC/app arbitration remain unverified. A missing value on either assumed required channel now stops both outputs by design. The flashed firmware is unchanged and retains its owner-reported stale-servo risk.
- Next: obtain reviewed PlatformIO/core/MAVLink versions and a compile-only target build, then use a separately authorized propulsion-isolated hardware procedure to verify channel mapping and physical stop. Keep the production app command gate closed.
- Do not touch: installed ESP32/Jetson, motor power, rover parameters, live app commands, caster/phone data or main checkout's unrelated edits.

## 2026-12-17 — Phase 300 offline ESP32 stop-path verification

- Done: extended the staged PlatformIO source's fake-pin harness for rejected serial bytes, the 300 ms freshness boundary and a decoded servo frame with one invalid assumed motor field. Documented the input-to-PWM path and [results](phase-300-esp32-stop-path.md). Firmware, build configuration and app source are unchanged. Phase 299 was committed/pushed as `a510891` before this work.
- Verification: staged and legacy default-off/simulated-output C++11 host variants passed. The staged opt-in fail-closed assertion **failed**, exit 1: left 1900/right 0 yielded left fake PWM duty 25, right 0. The first observation sampled before the ramp tick and was corrected/retested. Diff, link, whitespace and scoped secret checks passed. PlatformIO and configured Jetson MAVLink headers are unavailable, so no target build was run. No hardware, serial, phone or network endpoint was contacted. Changes are uncommitted/unpushed; no commit request was made.
- In progress: a firmware design review must define the validity contract for both assumed motor channels and fail-closed behavior before a separate source fix. The Phase 299 Jetson runtime inventory remains unrun.
- Broken or risky: the staged source permits partial output from a decoded frame with an invalid required field. The installed binary is unverified and owner-reported deployed code has a separate stale-servo risk. Fake PWM and source IDs do not prove electrical stop or authenticate a sender.
- Next: review a bounded, source-only whole-frame invalid-pulse gate and rerun the opt-in red assertion, then obtain pinned target dependencies and a compile-only ESP32 build. Physical stop and RC/app arbitration require a separate secured hardware procedure.
- Do not touch: deployed ESP32/Jetson, motor power, rover parameters, live app commands, phone/caster data or main checkout's unrelated edits.

## 2026-12-17 — Phase 299 read-only Jetson authority-route inventory pack

- Done: prepared a bounded [Jetson command pack](../jetson/phase299_read_only_inventory.sh) and [source-to-runtime route map](phase-299-route-inventory.md). Static source inspection highlights the bridge `/cmd_vel` MAVLink send path, the router's unconditional teleop publish, and the mismatch between router ROS 2 `Twist` output and staged ESP32 serial MAVLink input. No active Jetson route is claimed.
- Verification: offline WSL Bash syntax check passed; prohibited command scan found no publish, control-service call, parameter write, download, raw process-argument or secret-source read. `ros2 param get` is a read-only parameter request. No Jetson, ROS 2 domain, phone, ESP32 or rover was contacted. Final diff/link/secret review is recorded in the phase report. Changes are uncommitted/unpushed; no commit request was made.
- In progress: the builder can run the reviewed pack in the correct ROS 2 shell with the rover secured and propulsion isolated, then share redacted node/topic metadata. Installed bridge/router and ESP32 binary/source identity still need independent confirmation.
- Broken or risky: source archives and graph metadata cannot establish actual motor routing, exclusive RC/app authority or a physical stop. ROS 2 graph discovery may omit other domains/containers; the pack's metadata names can still identify a site and must be reviewed before sharing.
- Next: compare the redacted Jetson graph and running file hashes with this source map, then design a separate ESP32 target-build and propulsion-isolated stop/arbitration acceptance plan before any production app sender.
- Do not touch: live Jetson nodes, ESP32 firmware, motor power, rover parameters, RC routing, caster credentials, phone data or main checkout's unrelated edits.

## 2026-12-17 — Phase 298 simulator-only RC/app authority handover

- Done: a test-only gate now models RC monitoring, explicit one-use APP handover, one lease, GUIDED request gating and revocation on RC/unknown conflict, stale authority, background, command timeout or link loss. It does not alter the Android app or a live transport. See [Phase 298](phase-298-simulator-authority.md) and D-298-01. Phase 297 was committed and pushed as `0562299` before this work.
- Verification: 13 focused synthetic tests passed. The final full offline JVM suite passed 648 tests in 105 suites, 0 failures/errors, with 1 expected opt-in SITL skip. Main compilation was up to date; test compilation and the final full test task ran. No phone, Jetson, ESP32, RC receiver, caster or rover hardware was used. The owner subsequently requested a scoped commit and push.
- In progress: none for this bounded synthetic phase.
- Broken or risky: the expected authority source and token are test fixtures, not authenticated deployed signals. The active Jetson launch/authority route, ESP32 firmware/build and physical stale-output stop remain unverified. HOLD/ACK/heartbeat is not physical stop feedback; a lost link cannot deliver HOLD.
- Next: obtain read-only current Jetson launch/message-route evidence and a separately reviewed ESP32 target build plus propulsion-isolated stop/arbitration plan before any production app sender. Keep RC display independent of command ownership.
- Do not touch: main checkout's unrelated edits, deployed Jetson/ESP32, motor power, rover parameters, caster credentials, phone data or customer routes.

## 2026-12-17 — Phase 297 Kotlin-to-local-SITL control handshake

- Done: test-source-only MAVLink 2 heartbeat/ACK decoder and fixed `127.0.0.1:6130` socket test exercised the Phase 296 Kotlin controller against Rover SITL. Disarmed HOLD → GUIDED → HOLD was confirmed by ACK and later heartbeat. No production command route or physical hardware was touched. See [Phase 297](phase-297-kotlin-sitl.md) and D-297-01.
- Verification: focused synthetic tests passed; opt-in local SITL XML reported 1 executed test, 0 failures/errors/skips; listener closed afterward. Full offline JVM suite passed 635 tests in 104 suites, 0 failures/errors, 1 expected SITL skip with the opt-in flag absent. Production compilation was up to date in the final run. The owner subsequently requested a scoped commit and push; no phone install was requested.
- In progress: none for this bounded phase.
- Broken or risky: ACK and heartbeat do not prove motor output, sender IDs are not authentication, and a lost socket cannot carry HOLD. Stale same-command ACK remains ambiguous. Deployed ESP32 stop and Jetson/ROS 2 arbitration remain unverified.
- Next: review a separate production control plan and authority handover before wiring any Android sender; independently test ESP32 stale-output stop and physical stop with propulsion isolated. Keep live command gates closed.
- Do not touch: main checkout's unrelated edits, deployed Jetson/ESP32, motor power, caster credentials, phone data or customer routes.

## 2026-12-17 — Phase 296 simulator-only rover control foundation

- Done: test-source-only single-owner Rover mode/arm handshake with MAVLink 2 framing, ACK plus later heartbeat confirmation, and HOLD request/lost/unconfirmed states. No live app or firmware command path changed. See [Phase 296](phase-296-simulator-control.md) and D-296-01.
- Verification: full offline JVM suite passed, 628 tests in 102 suites, zero failures/errors/skips; ten focused simulator cases included, with an independent PyMAVLink frame vector. Independent WSL Rover SITL loopback accepted HOLD/GUIDED/HOLD with matching heartbeats; port closed after cleanup. The Kotlin harness has not exchanged bytes with SITL.
- In progress: none in this bounded phase. Changes are uncommitted in the isolated `sim_control_foundation` worktree; no push or phone install was requested.
- Broken or risky: harness cannot operate the app or prove a physical stop. Kotlin wire receive, stale same-command ACK ambiguity, Kotlin-to-SITL integration and deployed ESP32 stop/control arbitration remain open.
- Next: add a CRC-validated Kotlin loopback receive adapter and run this harness against Rover SITL, then separately review app control UX and propulsion-isolated bench checks. Keep live command gates closed.
- Do not touch: main checkout's unrelated edits, Jetson/ESP32 config, motor power, caster credentials, phone data or customer routes.

## 2026-12-16 — Source-only Jetson heartbeat selector candidate

- Done: copied the owner-supplied ROS 2 bridge into a repository candidate and required configured system/component plus ArduPilot Rover heartbeat fields before connection or later arm/mode updates. One five-second deadline covers rejected heartbeats; no match leaves the target unchanged and closes the candidate link before retry. Seven synthetic tests and Python syntax compilation passed. See [Phase 295](phase-295-report.md) and D-295-01.
- In progress: verify actual Jetson launch graph, installed PyMAVLink/ROS 2 versions and source IDs read-only; then test package compatibility in isolation.
- Broken or risky: the running Jetson file and route are unknown. The candidate's other telemetry and command paths were not source-authenticated or physically accepted. Current installed ESP32 firmware remains unchanged with its earlier watchdog risk; simulated tests cannot prove motor stopping or command arbitration.
- Next: obtain read-only Jetson process/launch and heartbeat-source evidence, then decide a separate integration and deployment plan with the hardware owner.
- Do not touch: running Jetson, motor power, ESP32 firmware, vehicle parameters, app command gates, customer data or unrelated dirty work. The owner subsequently requested a scoped commit and push for Phase 295.

## 2026-12-16 — Source-only ESP32 heartbeat identity correction

- Done: owner-approved repository PlatformIO copy now reports system 1/component 200 as an onboard controller with INVALID autopilot type. Four fake-pin C++11 variants passed heartbeat-identity and six existing motor-gate scenarios; the focused Mama GCS session suite passed 27 JVM tests, including ESP32-first/ArduPilot-second selection. See [Phase 294](phase-294-report.md) and D-294-01.
- In progress: obtain actual PlatformIO/MAVLink versions for a compile-only target build and read-only Jetson route evidence. Offline debug assemble/lint completed: 0 lint errors/13 warnings, with the APK packaging task up to date.
- Broken or risky: the installed ESP32 was not flashed; its older autopilot-like heartbeat and unsafe motor watchdog remain. The supplied Jetson bridge uses unfiltered `wait_heartbeat()` and may choose ESP32 if it shares that stream. No physical route, motor stop or packet ordering is accepted.
- Next: confirm target build dependencies and read-only Jetson launch/heartbeat source before a separate reviewed router or hardware step.
- Do not touch: deployed firmware, motor power, rover parameters, app command gates, customer data or unrelated dirty UI work. The owner subsequently requested commit and push of this scoped source/test/documentation change.

## 2026-12-16 — Static ESP32 heartbeat and control-path audit

- Done: compared the confirmed flashed ESP32 source with Mama GCS `MavlinkSession` and the supplied Jetson ROS 2 archive. The ESP32 reports system 1/component 200 with a ground-rover/generic-autopilot heartbeat; Mama GCS pins the first non-INVALID autopilot heartbeat and rejects later messages from other components. If the ESP32 heartbeat reaches the phone first, the app can select it instead of ArduPilot component 1. This is a static conditional finding, not a live reproduction. See [Phase 291 audit](phase-291-report.md).
- In progress: determine the live MAVLink route and ordering, and whether the supplied Jetson router nodes run. Target-build package versions remain requested.
- Broken or risky: the source archive's ROS 2 router publishes teleop Twist irrespective of `control_mode`, while the confirmed ESP32 firmware consumes serial MAVLink, not that ROS 2 topic. Active dual-control routing is unverified. The staged safety file deliberately preserved the current heartbeat identity; it must not be treated as identity-safe.
- Next: review a narrow ESP32 heartbeat-identity correction and synthetic mixed-source app test before editing telemetry selection or running hardware. Separately obtain read-only Jetson launch/topic evidence for the one-control-source requirement.
- Do not touch: current firmware, motor power, app source filtering, ROS 2 commands, parameters, credentials or unrelated dirty work. The owner later requested commit/push of the scoped ESP32 work.

## 2026-12-16 — Confirmed ESP32 PlatformIO source staged with safety gate

- Done: the owner confirmed `esp32_ardupilot_bridge` is the source currently flashed on the small rover. Its active `main.cpp` differs materially from the earlier standalone file. A repository-only PlatformIO copy now preserves the active motor tuning, pins, 50 Hz request, MAVLink identity and LED behavior while adding independently fresh arm/servo gates, strict source filtering, immediate zero PWM and physical-output-off default. The Downloads original and ESP32 remain unchanged. Four fake-pin host builds passed six scenarios each after a test-stub enum correction; see [Phase 291 follow-up](phase-291-report.md) and D-293-01.
- In progress: target-board `pio run` with the real Arduino ESP32 and MAVLink headers. This PC has no PlatformIO installation, and the project points to a Jetson-only include path. The original platform version is unpinned; the deployed Core/platform/framework and header versions are requested before pinning.
- Broken or risky: the confirmed deployed `main.cpp` enables physical outputs and can retain a stale servo target while other MAVLink traffic continues. The staged safety file is not flashed or physically accepted. The preserved `sysid=1`/generic-autopilot heartbeat identity and SERVO1/SERVO3 wiring assumptions require separate integration review.
- Next: obtain exact build versions, run compile-only target build, compare the staged binary/source against the intended motor authority path, then plan a separately approved isolated hardware stop check. No movement or app command enablement follows from host tests.
- Do not touch: active firmware, motor power, upload targets, Rover parameters, app command gates, unrelated dirty work or customer data. The owner later requested commit/push of the scoped ESP32 work.

## 2026-12-14 — Phase 290 Robot Health support export acceptance

- Done: owner approved a synthetic phone test of the existing History CSV export. A test-only registry covered privacy-dialog cancellation, picker cancellation and exact CSV writing to app cache. A second test covered cancellation and save through Android's real local Downloads picker using a unique synthetic file. No production behavior or destination changed. See [Phase 290](phase-290-report.md) and D-290-01.
- In progress: none for this scoped local-provider test. The final A059 real-picker run passed `OK (1 test)` after an initial test-start failure during a portrait-to-landscape transition; both attempts are documented. The generated file was absent afterward, app data and auto rotation were preserved, and no app service or Android error window was found. The test APK and lint passed (0 errors, 13 existing warnings); the JVM task was up-to-date, not a fresh full run. The installed landscape History screen was visually inspected.
- Broken or risky: local Downloads is covered; cloud/third-party providers, real-session incident content and customer support handling of a plaintext CSV remain unverified. A phone-only monitor cannot observe an unpowered/disconnected rover.
- Next: review the scoped test/document changes, then separately accept real-session health evidence and the support workflow before customer release.
- Do not touch: unrelated dirty worktree files/output, operator history/routes/accounts, Cube/radio settings, caster credentials or vehicle command gates. The owner requested a scoped Phase 290 commit and push after verification.

## 2026-12-14 — Phase 289 phone-local Robot Health incident history

- Done: owner approved bounded encrypted history and explicit sanitized CSV export. Implementation adds fixed-category state observations, a separate app-private Keystore-backed DataStore slot, 30-day/2,000-row pruning, a History pane, confirmed clear and export warnings. Final offline run passed 617 JVM tests across 101 suites, both debug APK builds and lint (0 errors, 13 existing warnings). See [Phase 289](phase-289-report.md) and D-289-01.
- In progress: USB A059 phone follow-up passed the synthetic History UI test and an isolated Android Keystore reopen/wrong-key/clear test (`OK (1 test)` each). The installed app's landscape empty-history screen was visually inspected; header action spacing was corrected. Debug app data was preserved and original auto rotation restored. The fresh JVM inventory has 617 tests with no failures; lint passed with 0 errors and 13 existing warnings. No live Cube/caster test was used.
- Broken or risky: history only records while the phone app observes a selected-source session. It is not 24/7 onboard/fleet monitoring, a complete crash recorder, or a trusted safety verdict. Keystore loss/corruption blocks reads while preserving bytes; exported CSV is plaintext and may leave device storage.
- Next: review the scoped phone follow-up diff and support export before customer release. A real observed Cube session and explicit CSV destination check remain separate acceptance steps.
- Do not touch: unrelated worktree edits/output, saved app/route/account data, Cube/radio parameters, credentials, live caster and vehicle command gates.

## 2026-12-14 — Phase 288 Robot Health dashboard

- Done: implemented phone-connected health overview and bounded session timeline; Systems → Robot health. Detailed evidence remains available. See [Phase 288](phase-288-report.md), D-288-01.
- Verification: 7 focused JVM tests, app/test APK builds and initial lint passed. The corrected synthetic landscape fixture passed on USB A059 (1 test); screenshot visually inspected, launcher restored, no keepalive service found. See phase report for evidence and retained first-fixture limitation.
- In progress: none for this scoped implementation. Final test APK rebuild/lint passed (0 errors, 13 existing warnings); owner requested commit and push.
- Broken or risky: phone-only collection stops with lost connection/process; display recency is not physical health. No hardware thresholds, motor-temperature route, crash history or persistent fleet storage added.
- Next: review the scoped change; future persistent customer-support history needs a separate retention/privacy design.
- Do not touch: unrelated worktree changes, saved app data, Cube/radio parameters, vehicle controls, credentials or live caster connections.

## 2026-12-14 — Phase 287 synthetic BLE lifecycle test seam

- Done: added a per-ViewModel BLE backend abstraction. Production Hilt wiring delegates to the existing scanner/GATT receiver; the instrumented test supplies an in-memory backend and history so it uses no radio and cannot modify saved BLE stability records. Preserved the expired scan-result check before service startup. See [Phase 287](phase-287-report.md) and D-287-01.
- Verification: `:app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` passed (69 tasks; 20 executed, 49 up-to-date). The focused BLE instrumentation was not run because `adb devices -l` showed no attached phone or emulator. No Cube, BLE radio or saved app history was used.
- In progress: run `BleBackgroundContinuityTest#bleSessionSurvivesBackgroundAndManualDisconnectStopsIt` on the USB phone.
- Broken or risky: until that phone instrumentation runs, the background BLE lifecycle test seam is compile/lint verified only. The fake does not establish GATT interoperability or physical radio continuity; Android process death, force-stop and OS policy can still end sessions.
- Next: reconnect/unlock the phone with USB debugging enabled, run the focused test, then check that Android returns to the launcher and no keepalive service remains.
- Do not touch: saved BLE history, unrelated dirty files/output, Cube/radio settings, caster credentials or motor outputs.

## 2026-12-12 — Phase 286 background continuity for remaining links

- Done: extended the connected-device foreground-service policy to UDP, TCP/Wi-Fi and BLE MAVLink sessions. Backgrounding stops BLE discovery scans but preserves an already connected GATT link; manual Disconnect and failed setup stop the relevant link and service. Per-ViewModel owner tokens prevent idle or completed screens from stopping another active session's service. No auto-reconnect, new vehicle command or persistent connection credential was added. See [Phase 286](phase-286-report.md) and D-286-01.
- Verification: offline compile/lint and app/test APK assembly passed. The USB A059 phone passed synthetic Classic/NTRIP, TCP and UDP background/resume/manual-disconnect tests (`OK (1 test)` each), using fake radio and localhost endpoints. After the UDP test, Android boot was complete, the launcher returned, no app error/ANR was found, and the service was no longer running. Evidence: `app/build/phase286-phone/`. No Cube/caster/rover hardware was contacted.
- In progress: BLE transport-specific phone lifecycle check remains outstanding.
- Broken or risky: the service keeps the Activity-scoped ViewModel alive best-effort during normal backgrounding; process death/force-stop, OS policy, BLE/network/radio loss and connection failure can still end a link. Scanning is foreground-only and sessions are not recreated after process death. Synthetic phone tests cover Classic, TCP and UDP; BLE and physical rover continuity remain unverified.
- Next: verify background/resume and manual Disconnect for BLE using the same synthetic phone test pattern.
- Do not touch: unrelated dirty files/output, saved phone data, caster credentials, Cube/radio settings or motor outputs.

## 2026-12-12 — Phase 285 background Classic Cube/NTRIP continuity

- Done: added a user-started connected-device foreground service and removed Classic Bluetooth/NTRIP disconnect-on-background behavior. An ongoing notification directs the operator back to Mama GCS for manual Disconnect. No credentials or coordinates are persisted; no automatic reconnect or vehicle command was added. See [Phase 285](phase-285-report.md) and D-285-01.
- Verification: final offline Kotlin and Android-test compilation plus lint passed; lint reported 0 errors and 13 warnings. JVM suite passed 600 tests with no failures/errors/skips before the final no-behavior SDK guard cleanup. Updated background-continuity instrumentation compiles but was not run. No APK was installed on the phone; no Cube or caster was contacted.
- In progress: run the focused synthetic Android lifecycle test and a secured manual phone background/resume/Disconnect check after the owner stops any active session and authorizes a data-preserving install.
- Broken or risky: Android force-stop/process death, OS policy, Bluetooth/radio/socket/network loss can still end the session. Service does not restart or reconnect. Scope is Bluetooth Classic/NTRIP; UDP/TCP/BLE retain their prior background behavior.
- Next: run synthetic lifecycle instrumentation on a healthy existing device, then observe only the Classic link on the secured bench. No movement commands.
- Do not touch: unrelated dirty files/output, saved phone data, caster credentials, Cube/radio settings or motor outputs.

## 2026-12-11 — Phase 283 pinned RTK summary

- Done: NTRIP and receiver/session summary rows remain above bounded internal scroll regions for their detailed timings, RTCM messages, events and trends. Added synthetic assertions that scrolling the detail does not hide primary readings. See [Phase 283](phase-283-report.md) and D-283-01.
- Verification: app and Android test APKs built successfully offline. Existing Pixel 3a booted, but the 30-second health gate detected one new ANR; tests and visual captures were not run. Read-only evidence is in ignored `app/build/phase283-rtk-pinned-summary-pixel3a/`. No data was wiped; no connected ADB devices remained after shutdown was requested.
- In progress: runtime and visual acceptance at normal and 2× text on a healthy existing Pixel 3a.
- Broken or risky: nested vertical scrolling may need touch usability adjustment; emulator ANR unresolved. Compilation does not prove the scrolling interaction.
- Next: when the AVD passes its health gate, run focused synthetic tests at both text scales and inspect captures. No commit or push requested.
- Do not touch: routes, credentials, app data, Cube/radio settings, motors, preserved ANR evidence or unrelated dirty work/assets.
## 2026-12-11 — Phase 282 RTK enlarged-text layout

- Done: both RTK summary flows now use two columns at system font scale 1.5× or larger and retain the prior adaptive flow at normal text. Added synthetic assertions and landscape screenshots for the correction-flow and RTK session summaries. See [Phase 282](phase-282-report.md) and D-282-01.
- Verification: final app/test APK build passed (`:app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain`; 79 tasks, 15 executed). The same two synthetic Android tests passed at 2× and 1× (`OK (2 tests)` each), with the repository post-run health gate passing. All four screenshots were visually inspected. Evidence is under ignored `app/build/acceptance-20261211-160301-ae5d7b92/`, `app/build/acceptance-20261211-160508-6be9a3ff/`, and `app/build/phase282-rtk-large-text-pixel3a/{1x,2x}/`. `git diff --check` passed for the Phase 282 tracked files; only existing LF-to-CRLF warnings appeared. The new report has no trailing whitespace.
- In progress: none. Final review passed, and the AVD is stopped with no connected ADB devices or emulator process.
- Broken or risky: the initial emulator boot preflight failed before boot completed; a fresh boot later passed. Failed test/screenshot iterations remain documented in the Phase 282 report. At 2× the summaries are readable but details need scroll. No physical Cube/caster/receiver check was performed.
- Next: leave the change uncommitted unless the owner asks to commit/push.
- Do not touch: saved routes, API/caster credentials, app user data, Cube/radio settings, motor outputs, failed emulator evidence, or unrelated dirty files and customer assets.
## 2026-12-11 — Phase 281 Pixel 3a RTK visual check

- Done: the first `Swastik_phone` attempt hit a System UI ANR before Mama GCS opened; that failed health-gated attempt and its evidence remain recorded. At the owner's direction, the existing Pixel 3a API 34 AVD then passed a fresh health preflight. Two synthetic RTK panels passed at 1× and 2× font scale. The screenshot fixture was aligned with the product's forest dark theme and background surface; no product RTK behavior changed. See [Phase 281](phase-281-report.md) and D-281-01/02.
- Verification: updated `:app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed after a missing-import correction. Each scale passed `OK (2 tests)` and Android post-test health checks. Inspected captures are under ignored `app/build/phase281-rtk-visual-20261211-pixel3a/normal-product-theme/` and `large-product-theme/`; acceptance logs are under `app/build/acceptance-20261211-143120-c7eb4cb6/` and `app/build/acceptance-20261211-143245-f227170b/`. Pixel 3a display settings were restored and the AVD stopped. No Cube, caster, rover or physical phone was used.
- In progress: physical phone and live Cube/RTK acceptance remain separate. At 2×, summary values are readable but supporting detail needs vertical scrolling.
- Broken or risky: this synthetic focused composable does not exercise full navigation or receiver hardware. The earlier `Swastik_phone` ANR remains an unresolved emulator issue, not erased by the Pixel result.
- Next: review the Phase 281 fixture/docs diff; keep physical RTK validation separate and do not infer live receiver health from synthetic UI.
- Do not touch: saved routes, API/caster credentials, app user data, Cube/radio settings, motor outputs, failed AVD evidence, or unrelated dirty files and output assets. No commit or push requested.

## 2026-12-11 — Phase 280 landscape RTK status hierarchy

- Done: grouped caster input, app-forwarded RTCM rate, correction counts, Cube-reported GPS fix, and GPS quality into responsive summary tiles on the existing RTK panels. Detailed caster timing, RTCM groups/types, and timestamped session events/trends remain below. Data flow and all send/network behavior remain unchanged. See [Phase 280](phase-280-report.md) and D-280-01.
- Verification: `:app:compileDebugKotlin --offline --no-daemon --max-workers=1 --console=plain` passed with existing kapt and deprecation warnings. `git diff --check` passed. No UI test, visual capture, live caster, Cube or phone check has been run in this phase.
- In progress: synthetic landscape UI tests and visual inspection remain open; no operator data was changed.
- Broken or risky: long labels can grow vertically at enlarged font scale; the panels rely on their existing vertical scroll. No physical acceptance is implied.
- Next: perform a synthetic 1×/2× landscape display check when requested/available, then review and commit separately if requested.
- Do not touch: caster URL/credentials, route data, Bluetooth/TCP state, Cube settings, correction/command gates, or unrelated dirty reports and output assets. No commit or push requested.

## 2026-12-11 — Phase 279 landscape Material and typography refinement

- Done: refined the forest/lime rover UI typography, made shell/navigation/instrument controls consistent with Material 3, balanced Plan tabs in the fixed landscape panel, centered Plan's unconfigured-map guidance and hid unusable Plan map controls until a map style loads. Removed a clipped duplicate Direction instrument from the compact strip and tightened navigation rail padding so Systems remains readable. Exact status meaning, system font scaling and the physical-stop safety footer remain.
- Verification: Material 3 1.4.0 / Compose UI-test 1.9.0 passed the current API 36 / AGP 8.13.2 build. A 1.5.0 / 1.13.1 attempt was rejected by AAR metadata (needs API 37 / AGP 9.1); validation was not bypassed. Full offline gate: 600 JVM tests / 98 suites, zero failures/skips, both APKs, lint zero errors/13 warnings. Final build/lint after the last rail tweak passed. Synthetic Plan passed 1× dark/light and 2× dark (4 tests). Actual full-app landscape plus Plan navigation and enlarged 2× landscape instrument geometry passed 4 selected emulator tests total with Android healthy. Evidence and inspected captures are in `app/build/phase279-emulator-20261210/` and the listed Phase 279 acceptance directories. `git diff --check` passed.
- In progress: physical-phone and outdoors checks remain. Pixel 3a failed Android health preflight before Mama GCS opened; no wipe or dialog dismissal. No Cube, NTRIP, caster or motors were used. The owner's USB phone was unavailable.
- Broken or risky: newer stable Material 3 1.5.0 needs a separate AGP/API 37 migration. The final small rail-padding adjustment was build/lint checked but not captured separately. Previous Pixel 3a 2× map-detail layout concern remains unverified on that exact device. Lint reports 13 warnings, including 2 existing AuthLeak warnings in the Bluetooth/NTRIP source files.
- Next: review the Phase 279 diff, then test on the owner's phone when available. Keep AGP/API migration and real rover validation separate.
- Do not touch: saved routes, caster credentials, Cube/radio settings, motor outputs, pre-existing Phase 276–278 work or customer output assets. No commit or push was requested.

## 2026-12-10 — Phase 278 forest/lime rover theme

- Done: adapted the owner's dark automotive color references into a forest/near-black and lime landscape rover theme, with teal observed-health, amber caution and red error roles. Light mode uses off-white and deep olive. New installations default to Dark; saved Light/System choices remain. The unconfigured map canvas now uses a theme surface. The installed Android sans-serif type hierarchy from the preceding blue draft remains. See [Phase 278](phase-278-report.md) and D-278-01.
- Verification: 26 selected dark/light foreground pairs calculated at 5.47:1–16.99:1. The final offline gate passed in 9m 43s: 600 JVM tests/98 suites, zero failures/errors/skips, both APKs and lint (0 errors, 9 warnings). Existing Pixel 3a synthetic normal-size dark/light landscape UI tests passed `OK (2 tests)` after switching screenshot capture to Compose; screenshots were inspected under ignored `app/build/phase278-emulator-20261210/`. Map missing-configuration/recovery and theme checks passed in a separate focused run. Final data-preserving APK installs and a focused saved-theme recreation plus dark Plan run passed `OK (2 tests)` with Android healthy. Evidence is in the Phase 278 report. The owner said the A059 USB phone is unavailable.
- In progress: confirm the new-install default and secondary pages on a physical phone when available; saved theme selection/recreation is covered on the emulator. Review outdoors separately. No Cube, NTRIP or real rover check occurred in this color pass.
- Broken or risky: the same focused Pixel 3a run failed the 2× dark Plan map-detail bounds assertion on its short landscape viewport, despite five other methods passing. This remains open and cannot be counted as large-text acceptance. The Phase 277 A059 phone passed that assertion on the earlier blue draft; this forest build has not been checked on the phone. UI images are synthetic, not customer-data or physical-hardware evidence.
- Next: review the scoped theme/default/map diff and normal-size captures, then fix the short-device 2× map explanation in a bounded layout pass and rerun visual acceptance. Physical Cube/RTK and the customer-release gates remain separate.
- Do not touch: saved operator routes/app data, caster credentials, radio/Cube settings, commands, Phase 276/277 dirty work or unrelated output assets. No commit or push was requested.

## 2026-12-09 — Phase 277 customer-facing rover UI

- Done: refined the shared Android sans-serif type scale and rounded rectangular shapes, used tabular numeric readings, shortened repeated shell/Plan copy, clarified GPS/RTK and system-battery labels, and added optional Planning help. Terrain/obstacle, local-plan/upload and physical-stop limitations remain visible. The owner emphasized ground rover operation. The later USB phone check also fixed the map status card's overlap with full Plan controls while keeping its detail fully visible at 2×. See [Phase 277](phase-277-report.md) and D-277-01.
- Verification: final offline gate passed in 14m with 600 JVM tests/98 suites, zero failures/errors/skips, both APKs and lint at 0 errors/9 warnings. On the data-preserved A059 phone, final focused synthetic landscape and map recovery methods passed `OK (3 tests)` and `OK (2 tests)`. Final normal/light and 2×/dark screenshots show the map status explanation clear of controls and fully visible. Earlier actual-app landscape Operate/Plan captures showed the loaded map, all four Plan tabs, truthful disconnected/safety status and zero route points. Final phone crash/ANR check was clear; original 1×/rotation settings were restored. See report for retained failed intermediate visual attempts and the stale APK diagnosis.
- In progress: secondary-page large-text review, broader Android acceptance and real Cube/RTK/field use remain open. The phone tests use synthetic data and no vehicle link. Three earlier existing-emulator cold starts failed Android health preflight and remain recorded as failures, not acceptance.
- Broken or risky: global typography can change wrapping on secondary screens; this bounded pass focused on the shell, Operate and Plan. The test fixture's edge-to-edge status bar overlaps its header at 2×, although the actual app's header did not show that artifact in inspected captures. A healthy emulator and a wider device would broaden confidence.
- Next: review the scoped UI diff and one-phone evidence, then address any secondary-screen issue found in a separate bounded pass. Physical Cube/RTK acceptance and the customer-release gate remain separate.
- Do not touch: operator plans, credentials, Cube/radio settings, commands, Phase 276 fixes, older recovery/report edits and output assets. No commit or push requested.

## 2026-12-09 — Phase 276 landscape clipping fix

- Done: separated the enlarged Operate compass `N` and `?` inside a taller box without widening the dial; wrapped the four wide Plan editor tabs so Coverage and Review are visible at 2× text. The narrow Plan row and underlying tab actions remain. See [Phase 276](phase-276-report.md) and D-276-01.
- Verification: the final focused synthetic class passed `OK (2 tests)` on the existing `Swastik_phone` AVD after a first compass attempt failed `1/2`. The actual app's 2× landscape Operate and Plan, plus normal-text Plan, were visually inspected under ignored `app/build/phase276-emulator-20261209/`. The post-test 30-second Android health check passed and the AVD was stopped. The final offline gate passed in 8m 16s, with 600 JVM tests across 98 suites, zero failures/errors/skips, both APKs and lint at 0 errors/9 warnings. See the phase report for the first failure and the unrelated Google Play services boot ANR.
- In progress: physical-phone confirmation remains open. The revised build has not been installed on the USB phone because the owner chose existing-emulator-only verification.
- Broken or risky: the wide editor uses more vertical space; the existing list scrolls. The Plan map was blank/loading in the inspected captures, so those images verify tab layout only. A physical phone or shorter landscape device and Cube/RTK acceptance remain separate.
- Next: if requested and available, perform a data-preserving phone check at normal and 2× text; keep Cube/RTK acceptance separate. The scoped UI/test/docs diff passed `git diff --check` and review for new command, credential, permission and network behavior.
- Do not touch: operator plans, Cube/radio/caster settings, motor outputs, credentials, older Phase 250/253/recovery or output work. No commit or push was requested for this fix.

## 2026-12-09 — Phase 275 USB phone follow-up

- Done: installed the committed Phase 275 debug APK on the USB A059 phone with `adb install -r`, preserving saved data. Actual landscape Operate showed the map, speed/GPS evidence and safety footer; at 2.0 text, all four Actions entries were visible and Plan opened with no draft edits. See the dated follow-up in [Phase 275](phase-275-report.md) and ignored `app/build/phase275-phone-20261209/` screenshots.
- Verification: the phone returned to Operate with original font scale `1.0`, accelerometer rotation `1` and user rotation `0`; boot and foreground checks were clear. A USB drop and notification-shade capture interrupted two earlier attempts; the final navigation attempt succeeded. This was a physical-phone display check, not a full Android software suite or Cube/RTK acceptance.
- In progress: check the remaining enlarged-text destinations and populated-plan layout when appropriate; Cube/RTK field checks remain separate.
- Broken or risky: the `N` and `?` overlap in the compass at 2.0 text, and the Plan tabs run beyond the right edge. No code fix was authorized in this testing request.
- Next: scope a small landscape accessibility fix for those two observed issues, then repeat the phone visual check.
- Do not touch: operator plans, Cube/radio/caster settings, motor outputs, credentials, and unrelated dirty files. The phone test follow-up is uncommitted.

## 2026-12-09 — Phase 275 landscape Operate refinement

- Done: at 1.8× or larger text on a wide landscape screen, the map now has a named Actions menu for Plan, Drive, Systems and Browse planned areas; the mode card leaves room for right-side zoom controls; the speed card keeps its status and value while using a shorter repeated note. The enlarged instrument strip keeps speed and GPS with heading on the fixed compass, and More retains battery and all readings. Normal-text navigation and the station safety footer remain. See [Phase 275](phase-275-report.md) and D-275-01.
- Verification: final offline gate passed in 22m 40s with 600 JVM tests in 98 suites, zero failures/errors/skips, both APKs and lint at 0 errors/9 warnings. `Swastik_phone` passed pre/post 30-second Android health checks, data-preserving installs and the focused synthetic `OK (2 tests)`. Final full-app 2× and normal landscape screenshots and the open Actions menu were inspected under ignored `app/build/phase275-emulator-20261209/`. An earlier full-shell capture exposed zoom overlap and a later geometry test exposed GPS clipping; those failures and fixes remain in the phase report. Emulator display settings were restored.
- In progress: a physical phone/tablet, populated route and Cube/RTK field checks remain separate; the owner chose existing-emulator verification only for this phase.
- Broken or risky: the Actions menu adds one tap at large text, and battery moves into More on that layout. The synthetic fixture omits the map provider and hardware. Do not count the failed intermediate geometry test as acceptance; the final `OK (2 tests)` and full-app capture are the accepted software result.
- Next: review the final landscape evidence and scoped diff, then address the separate Plan tab and RTK status hierarchy findings from Phase 274 in later bounded UI work.
- Do not touch: operator plans, Cube/radio/caster settings, motor outputs, credentials, older Phase 250/253/recovery edits or untracked output assets. Phase 275 delivery is tracked in Git history.

## 2026-12-08 — Phase 274 landscape operator UX audit and link chooser

- Done: audited the core field workflow on the A059 phone in landscape, including Operate, Drive, Systems, a Phase 273 Plan capture, and the code path into RTK setup. The header `Connect` shortcut now offers the four existing Bluetooth Classic, TCP, UDP and BLE setup pages, with Bluetooth Classic first; choosing a page does not initiate a link. See [Phase 274](phase-274-report.md) and D-274-01.
- Verification: offline JVM/APK/lint gate passed in 6m 50s with 28 executed/69 up-to-date tasks; retained XML has 600 tests in 98 suites, zero failures/errors/skips; lint has 0 errors/9 warnings. A test-only follow-up rebuilt the test APK. The USB A059 data-preserving installs succeeded, the final synthetic landscape chooser class passed `OK (2 tests)`, and three affected legacy UI methods passed. A fourth initially failed its 1.8× system-font precondition at 1.0, then passed `OK (1 test)` at 2.0. Actual app screenshots at normal and 2× landscape text show all four choices visible; font scale was restored to 1.0. Boot, focused window and sampled crash/ANR checks were clear. Evidence is under ignored `app/build/ui-audit-20261208/`.
- In progress: the actual 2× landscape Operate screen leaves a shallow map and initially shows only Plan and part of Drive in its scrollable rail. Plan's Review tab is partly clipped in the existing landscape capture; Classic/TCP RTK status placement needs a field-focused review. Tablet width, nonempty operator plan, and physical Cube/RTK acceptance remain open.
- Broken or risky: the chooser adds one tap. Synthetic navigation and a disconnected phone cannot prove Bluetooth/Cube operation or physical safety. This phase does not change Android orientation policy. The initial large-font fixture failure is retained in the report rather than counted as app acceptance.
- Next: propose and verify a compact 2× landscape operator layout that keeps Plan, Drive, Systems and safety status discoverable. Owner review of the audit and physical checks remain separate from the requested scoped commit/push.
- Do not touch: operator routes/app data, Cube/radio/caster settings, motor outputs, unrelated Phase 250/253/recovery edits or untracked output assets.

## 2026-12-08 — Phase 273 full Plan shell check

- Done: inspected the actual Mama GCS Plan screen on the connected A059 phone with the loaded map in portrait, landscape and 2x text. The installed APK SHA-256 matched the Phase 272 debug APK. Route and Field outline first actions were visible above the portrait map; both existing side-panel actions were reachable in landscape. Both first actions opened their coordinate editors and were cancelled without entering points. See [Phase 273](phase-273-report.md).
- Verification: ignored `app/build/phase273-phone-20261208/` holds the full-shell screenshots and accessibility dumps. The UI reported 0 points and no unsaved changes after the cancel-only checks. Original font scale and rotation settings were restored/read back; app focus, boot and final window health were clear. No source changed or Gradle gate reran in this visual-only follow-up.
- In progress: tablet-width layout, independent saved-route byte preservation, real field accuracy and physical Cube/RTK acceptance remain separate.
- Broken or risky: a trailing landscape tab is partly visible because the tab row scrolls horizontally; the checked Route and Field outline actions were not hidden. A single phone and UI status cannot establish all devices or physical planning accuracy.
- Next: review a real tablet layout when available. If a specific clipped control is reproduced, make a narrow UI correction and rerun its software and visual checks. The owner subsequently requested a scoped commit and push.
- Do not touch: operator routes/app data, Cube/radio/caster settings, motor outputs, unrelated Phase 250/253/recovery edits or untracked output assets.

## 2026-12-08 — Phase 272 Field outline first action

- Done: on a mobile Plan → Field outline tab with an editable empty outline, a `Start a field outline` card now puts `Add first outline point` before the map. It opens the existing local coordinate editor and disappears after a vertex appears; the established add action and wide side panel remain. See [Phase 272](phase-272-report.md) and D-272-01.
- Verification: the offline gate passed with 600 JVM tests in 98 suites, zero failures/errors/skips, both APKs and lint at 0 errors/9 warnings. A final test-only addition passed APK rebuild/lint. On the data-preserved USB phone, the first two focused synthetic methods passed. One later class-wide run failed on missing Compose hierarchy/orientation timeout despite shell exit 0; each method then passed individually and the final class-wide retry passed `OK (3 tests)`. Portrait route/outline, wide landscape and 2× text screenshots were inspected under ignored `app/build/phase272-phone-20261208/`. The fixture omits map provider and full product shell/insets; post-test app error checks were clear.
- In progress: real field outline accuracy, physical Cube/RTK acceptance and full product-shell visual review remain separate. The Phase 271 action itself now has a synthetic phone screenshot, but no operator draft was edited.
- Broken or risky: the mobile empty-outline card duplicates the established add action until a vertex exists and uses vertical space. The failed class-wide run's transient cause is unproven; it remains recorded in Phase 272.
- Next: review the scoped UI diff and optional normal-app screen on a healthy device, then check a real field outline only when coordinates and a safe setup are available. The owner subsequently requested a scoped commit and push.
- Do not touch: operator routes/app data, Cube/radio/caster settings, motor outputs, unrelated Phase 250/253/recovery edits or untracked output assets.

## 2026-12-08 — Phase 271 Plan empty state usability

- Done: added a compact `Start a local route` card before the mobile Plan map for an editable empty Route tab. Its first-waypoint button opens the existing coordinate editor; the established route action remains after the map. The empty route copy below the map is shorter. See [Phase 271](phase-271-report.md) and D-271-01.
- Verification: the final offline gate passed in 12m 59s with 25 executed/72 up-to-date tasks; retained XML has 600 JVM tests in 98 suites with zero failures/errors/skips, both APKs assembled, and lint had 0 errors/9 warnings. A later test-only assertion recompiled in a passing `assembleDebugAndroidTest` run. The focused Android UI method did not run: ADB listed no USB phone and the PC had about 0.2 GB free RAM, so visual acceptance on a healthy device remains open. The initial test-import compile failure and correction are recorded in Phase 271.
- In progress: inspect portrait, landscape and large text on a connected phone or healthy existing emulator without changing saved operator routes. Physical planning accuracy and Cube/RTK acceptance remain separate.
- Broken or risky: the new card temporarily duplicates the existing add action on an empty mobile route; it consumes some vertical space. Build success alone cannot establish layout quality.
- Next: run the focused in-memory Android UI test and inspect portrait, landscape and large text on a healthy device; review the scoped source diff before considering delivery.
- Do not touch: operator routes/app data, Cube/radio/caster settings, motor outputs, unrelated Phase 250/253/recovery edits or untracked output assets.

## 2026-12-07 — Phase 270 fixed demo sample marker

- Done: placed a compact `DEMO · SAMPLE DATA` label outside the guided demo's scroll area while retaining its full warning and four in-memory panels inside. Added a focused Android UI regression for lower details in each tab. See [Phase 270](phase-270-report.md) and D-270-01.
- Verification: after two recorded compile corrections, the final offline Gradle gate passed in 6m 24s, with 13 executed/84 up-to-date tasks. Retained XML shows 600 JVM tests in 98 suites with zero failures/errors/skips; both APKs assembled and lint reported 0 errors/9 warnings. The final focused USB-phone UI run passed `OK (1 test)` after correcting an offscreen test gesture. Bounds-based portrait and landscape captures show the marker at lower details in all four steps, with the full warning at the top. Ignored evidence is under `app/build/phase270-phone-20261207/`; original phone rotation `1,0` was restored. Final read-only boot/focus and sampled crash/ANR checks were clear.
- In progress: real tablet and physical Cube/RTK acceptance remain separate. The owner-approved data-preserving app update used `adb install -r`; no live link was opened.
- Broken or risky: the fixed marker reduces the short landscape viewport but the checked step details remain scrollable and readable. Earlier test/navigation attempts failed for the reasons in Phase 270 and are not acceptance evidence. Existing unrelated local edits and `output/` remain untouched.
- Next: review the scoped demo diff and phone captures; a real tablet check remains open. The owner subsequently requested a scoped commit and push.
- Do not touch: operator saved routes/app data, Cube/radio/caster settings, motor outputs, unrelated Phase 250/253/recovery changes or untracked output artifacts.

## 2026-12-07 — Phase 247 landscape phone follow-up

- Done: inspected all four guided-demo steps on the owner-approved USB phone at 2392×1080 landscape and a separate top-of-page warning view. Diagrams, captions and lower values fit horizontally; scrolling exposes lower details. The app stayed disconnected. See [Phase 247](phase-247-report.md).
- Verification: ignored `app/build/phase247-landscape-20261207/` holds nine screenshots and the orientation record. Android auto-rotate and manual rotation were restored to their original `1,0` settings and confirmed by a final ADB read; boot completed and Mama GCS remained in focus. No source was changed or build rerun for this follow-up.
- In progress: a real tablet layout, independent saved-route byte preservation, and physical Cube/RTK acceptance remain unverified. Unrelated dirty work remains local; demo delivery status is tracked in Git history.
- Broken or risky: the fixed header/footer reduce landscape phone vertical space; headings can be partly hidden at intermediate scroll positions, though the content is scrollable. The first Plan screenshot had an unrelated notification overlay.
- Next: retain the scoped demo diff and phone captures for owner review. Continue tablet and physical checks only when those setups are available and separately authorized.
- Do not touch: operator app data/routes, Cube/radio/RTK settings, motor outputs, caster credentials, older Phase 250/253/recovery edits or untracked `output/` artifacts.

## 2026-12-07 — Phase 247 guided demo USB-phone verification follow-up

- Done: inspected the existing uncommitted guided demo source/navigation path and all four sample tabs on the owner-approved USB phone. The phone already had the matching debug APK, so no reinstall, data clear, route edit, map download or vehicle command was needed. See [Phase 247](phase-247-report.md).
- Verification: dirty-tree offline gate succeeded with 3 executed/94 up-to-date tasks; retained XML had 600 JVM tests in 98 suites, zero failures/errors/skips; lint reported 0 errors/9 warnings. The 1080×2392 phone screenshots show Plan, Coverage, Offline map and Telemetry top/lower content, sample labels, and no horizontal clipping. Corrected post-check showed no Android error window or sampled app/System UI crash/ANR.
- In progress: tablet-width visual acceptance and independent saved-route byte preservation remain unverified. The demo and unrelated source/docs/output changes remain uncommitted/unpushed.
- Broken or risky: JVM/APK tasks were up-to-date, not freshly executed for this follow-up; phone browsing does not validate live telemetry or hardware. The sample banner scrolls with the content and is not sticky. The phone's notification shade became focused after the demo check, so no further navigation was attempted.
- Next: review the scoped Phase 247 source diff and phone screenshots. If the demo is accepted for delivery, request a focused commit/push separately; keep physical RTK acceptance open until the Cube is available.
- Do not touch: operator app data/routes, Cube/radio/RTK settings, motor outputs, caster credentials, older Phase 250/253/recovery edits or untracked `output/` artifacts.

## 2026-12-07 — Phase 269 clean committed-source software gate

- Done: owner-approved Cube-free verification of committed `a937985` in an attached detached worktree outside the dirty main checkout, followed by an owner-requested USB-phone synthetic run. The phone app and test APKs were temporarily updated with `adb install -r` and the previous configured pair restored with `adb install -r`; no app data was cleared. No app code, local keys, real radio, Cube or caster was changed. See [Phase 269](phase-269-report.md).
- Verification: offline Gradle gate passed in 11m 22s with 97/97 actionable tasks executed; fresh JUnit XML had 600 tests in 98 suites, zero failures/errors/skips; both debug APKs built; lint reported 0 errors/9 warnings. The isolated Git checkout remained clean. The focused localhost/fake-radio phone method passed `OK (1 test)` in 3.773 seconds; post-test boot/window and sampled crash/ANR checks were clear, and both restoration installs succeeded.
- In progress: physical T12/R12 reverse delivery and Cube/GPS receiver acceptance still require a separately authorized secured bench check when hardware is available.
- Broken or risky: the isolated APKs were built without local map keys and are not configured release artifacts. The synthetic phone method and sampled post-test logs do not prove physical RTK behavior or long-duration stability. The original working tree still contains unrelated local edits.
- Next: retain the clean-gate and phone-test evidence. When the Cube is available, separately authorize passive Stage A of the RTK bench checklist.
- Do not touch: private caster credentials, phone/operator data, Cube/radio settings, motor outputs, saved routes, unrelated demo/recovery/output work or the detached worktree's ignored evidence. Phase 269 delivery status is tracked in Git history.

## 2026-12-07 — Phase 268 integrated synthetic NTRIP shutdown test

- Done: added a narrow Classic device-source interface and production Hilt binding so an Android test can use a fake serial socket with the real ViewModel, MAVLink session, localhost caster and lifecycle callback. No production send gate, GGA option, destination or command type changed. See [Phase 268](phase-268-report.md).
- Verification: the full offline dirty-tree gate passed 600 JVM tests in 98 suites, both APK builds and lint with 0 errors/9 warnings. Both existing AVDs later failed health checks before installation; those failures remain in the phase report. In an owner-approved USB-phone follow-up, both APKs installed with `-r`, the focused localhost/fake-radio Android method passed `OK (1 test)`, and read-only post-test boot/window/event/crash checks were clear.
- In progress: physical T12/R12 reverse delivery and Cube/GPS receiver acceptance remain open; the synthetic phone test closes only the app lifecycle/worker integration gap.
- Broken or risky: the phone test used fake radio and localhost caster, so it cannot prove physical correction delivery or RTK accuracy. A later import-only rebuild failed when Gradle found a OneDrive reparse point in generated test classes; that edit was reverted to the source of the passing full gate. The earlier emulator ANRs are environment failures, not accepted app runs.
- Next: when the Cube is available, separately authorize passive Stage A of the RTK bench checklist, with NTRIP stopped and hardware secured. Do not treat this synthetic test as physical RTK acceptance.
- Do not touch: private caster credentials, phone data, Cube/radio settings, motor outputs, saved routes, Phase 247/demo/recovery/output or unrelated dirty work. Phase 268 delivery status is tracked in Git history.

## 2026-12-05 — Phase 267 synthetic Classic NTRIP shutdown path

- Done: added a localhost/fake-radio regression that closes the selected Classic controller after the first correction; the production worker forwarded only one MAVLink 233 packet and recorded link loss/session end. No production or UI code changed. See [Phase 267](phase-267-report.md).
- Verification: focused JVM class passed 7/7. Full offline dirty-tree gate passed 600 tests in 98 suites before the Android-test-only addition. The final Android-test APK assembled, final-source lint passed with 0 errors/9 warnings, and the existing Pixel 3a passed no-wipe health preflights. The final synthetic lifecycle method passed `OK (1 test)` with post-test Android health. Earlier harness attempts failed and remain in the Phase 267 record.
- In progress: physical phone background behavior, T12/R12 reverse delivery and selected-Cube receiver acceptance remain unverified.
- Broken or risky: the Android method injects synthetic private state by reflection and creates no real socket; the host fixture proves only app-side controller/worker shutdown. Neither proves physical correction delivery or RTK accuracy.
- Next: when the Cube returns, separately authorize passive Stage A in the RTK bench checklist. A physical phone lifecycle check needs its own secured plan and private caster handling.
- Do not touch: private caster credentials, phone data, Cube/radio settings, motor outputs, saved routes, Phase 247/demo/recovery/output or other dirty work. Phase 267 delivery status is tracked in Git history.

## 2026-12-05 — Phase 266 RTK bench observation checklist

- Done: drafted a staged, privacy-safe [RTK bench checklist](rtk-bench-checklist.md) and [Phase 266 decision](phase-266-report.md) using the app's existing caster, GGA, RTCM, GPS fix and passive GPS_RTK/GPS2_RTK readings. No app code or hardware was changed.
- In progress: the selected physical Cube's receiver-report availability, T12/R12 reverse delivery, correction acceptance and RTK FLOAT cause remain unverified.
- Broken or risky: a connected caster or app-side forwarded count does not prove Cube/GPS acceptance; absent receiver reports and uninterpreted health codes cannot establish a receiver fault. Session-only logs vanish on process death.
- Next: when hardware is available, separately authorize the secured passive Stage A with NTRIP stopped. Review its evidence before any separately authorized active Stage B.
- Do not touch: private caster credentials, phone data, Cube/radio settings, motor outputs, saved routes, Phase 265 or unrelated dirty work. Check Git history for Phase 266 delivery status.

## 2026-12-05 — Phase 265 Bluetooth NTRIP failure-path regression

- Done: with owner approval, extended the production Classic worker's localhost/fake-radio JVM fixture to test ten-second repeated GGA, per-frame stale GGA stop, 256 KiB/min caster input limit, and coroutine cancellation/cleanup. Production code and UI were unchanged. See phase-265-report.md.
- Verification: focused class passed 6/6. Full offline gate passed 599 JVM tests in 98 suites with 0 failures/errors/skips, both APK assemblies and lint with 0 errors/9 warnings. The Android test APK was up-to-date but was not run. Saved focused XML under ignored app/build/phase265-evidence-20261205.
- In progress: physical selected-Cube GPS_RTK/GPS2_RTK availability and receiver correction acceptance remain unverified.
- Broken or risky: fake clock/caster/radio tests cannot prove phone background behavior, T12/R12 reverse delivery, RTK FIX, FLOAT cause or accuracy. Unrelated demo/recovery/output edits remain local and dirty.
- Next: when the Cube is available, separately authorize a secured, read-only observation of receiver-report presence and age with NTRIP stopped. Keep physical RTK acceptance open until independently measured.
- Do not touch: private caster credentials, phone data, Cube/radio settings, motor outputs, saved routes or unrelated dirty work. Check Git history for Phase 265 delivery status.

## 2026-12-05 — Phase 264 production Classic NTRIP worker regression

- Done: extracted the existing Bluetooth Classic NTRIP loop into an internal JVM-callable worker; the ViewModel retains operator, selected-link and lifecycle controls. The Phase 263 fixture now exercises the production worker for GGA-triggered valid/corrupt RTCM, caster close, heartbeat loss and cleanup order. No intended protocol or vehicle-command change. See phase-264-report.md.
- Verification: final focused suite passed 2/2. Full dirty-tree offline gate passed 595 JVM tests in 98 suites, both APK assemblies and lint with 0 errors/9 warnings. Isolated baseline with only the three Phase 264 code/test files passed focused tests and both APK builds with 88/88 tasks executed. Saved JUnit evidence under ignored app/build/phase264-evidence-20261205; disposable checkout removed.
- In progress: no physical Cube acceptance check was possible while the Cube was unavailable.
- Broken or risky: synthetic MAVLink 233 writes do not prove T12/R12 reverse delivery, receiver acceptance, RTK FIX or field accuracy. Existing unrelated demo/recovery/output edits remain local and dirty.
- Next: when the Cube is available, separately authorize a secured, read-only observation of GPS_RTK/GPS2_RTK report presence and age with NTRIP stopped. Do not infer a receiver fault from absent messages.
- Do not touch: private caster credentials, phone data, Cube/radio settings, motor outputs, saved routes or unrelated dirty work. Git revision and push status are tracked in repository history.

## 2026-12-03 — Phase 263 Cube-free RTK loopback regression

- Done: a localhost fake caster withheld RTCM until synthetic GGA, then sent two valid frames, one corrupt frame and closed. The existing fake Classic socket received four MAVLink 233 packets for only the valid frames; stream counters and the bounded session log recorded the rejection and caster close. See phase-263-report.md. No production code, app install, private caster, Cube or radio was used.
- Verification: the focused JVM method passed. The full offline gate passed 594 JVM tests in 98 suites with 0 failures/errors/skips, both APK assemblies up-to-date and lint 0 errors/19 warnings. This was a dirty-tree source gate; the new test does not run the Android ViewModel loop.
- In progress: the selected physical Cube's GPS_RTK/GPS2_RTK message availability remains unverified.
- Broken or risky: synthetic correction writes do not prove the reverse T12/R12 path, receiver acceptance, RTK FIX or accuracy. Existing unrelated demo/recovery/output edits remain local.
- Next: when the Cube is available, separately observe receiver report presence and age with NTRIP stopped on a secured link. Do not infer a receiver fault from absent messages.
- Do not touch: private caster credentials, phone data, Cube/radio settings, motor outputs, saved routes or unrelated dirty work. The Phase 263 test is superseded by the production-worker regression in Phase 264.

## 2026-12-03 — Phase 262 USB phone acceptance and clean-build correction

- Done: an isolated build of RTK commit 73af0b3 exposed a three-versus-four-argument Classic NTRIP callback mismatch hidden by unrelated local edits. The one-line correction was committed and pushed as a7c342d. The isolated source passed 593 JVM tests in 97 suites, both APK builds and lint with 0 errors/9 warnings. On USB phone A059, both APKs installed with adb install -r, two synthetic RTK panel methods passed and the screenshot was visually inspected. No Android error dialog followed. See phase-262-report.md and ignored app/build/phase262-phone-acceptance-20261203.
- In progress: determine whether the actual selected Cube emits GPS_RTK or GPS2_RTK in a separately secured, operator-started read-only session.
- Broken or risky: a synthetic fresh/stale panel does not prove physical message availability, correction acceptance, why FLOAT persists or field accuracy. The existing AVDs still have historical System UI ANR preflight failures. Unrelated demo, recovery and output edits remain local.
- Next: when hardware is available and separately approved, observe only report presence and age on the selected Cube link; keep credentials, raw packets and coordinates private. No NTRIP or Cube parameter change is needed for that observation.
- Do not touch: private caster credentials, current phone data, Cube/radio settings, motor outputs, saved routes or unrelated dirty work.

## 2026-12-03 — Phase 262 receiver RTK telemetry

- Done: owner-approved passive GPS_RTK/GPS2_RTK decoding now shows selected-Cube receiver ID, raw health code, baseline rate, satellites, report count and monotonic age on Classic Bluetooth and TCP. The state is session-only; it excludes baseline coordinates and clears on disconnect. No NTRIP, GGA, correction sender, message request, Cube configuration or command changed. See D-262-01 and phase-262-report.md.
- Verification: full offline gate passed 593 JVM tests in 97 suites, both APK assemblies and lint with 0 errors/19 warnings. Both existing AVDs booted but failed the required Android preflight on System UI ANRs before app install; synthetic Android UI tests compiled but did not run. Evidence under app/build/phase262-*-preflight-20261203.
- In progress: final-source visual UI acceptance on a healthy approved device and later physical selected-Cube message-availability assessment.
- Broken or risky: the actual Cube may not emit either RTK message; missing data is not receiver failure. Raw health is not an accuracy verdict. Emulator ANRs block current visual acceptance. Older demo, recovery and output edits remain outside the RTK commit.
- Next: run the two synthetic Android panel methods and inspect the screenshot once an existing emulator is healthy, or arrange a separately approved data-preserving device check. Do not treat this phase as physical RTK validation.
- Do not touch: private caster URL/credentials, current phone session, Cube/radio settings, motor outputs, saved routes or unrelated dirty work.

## 2026-12-03 — Phase 261 synthetic UI acceptance

- Done: the owner chose the existing Swastik_phone AVD. It passed a no-wipe 30-second Android health preflight; final APKs were installed with adb install -r. Two focused final-source synthetic RTK UI methods passed, and Android stayed healthy afterward. Final summary and event/trend screenshots were visually inspected. Evidence: app/build/acceptance-20261203-104253-23adf7cd and app/build/phase261-final-rtk-*-synthetic.png. The AVD was stopped.
- In progress: no implementation work remains for the approved session-only log organization. A later operator-started real-session review may evaluate whether the layout helps diagnose FLOAT.
- Broken or risky: the app shows Cube-reported fix and app-side correction writes, not receiver-side RTK health or surveyed accuracy. A real Cube/caster session was not run for this phase.
- Next: review the scoped Phase 261 diff and, if desired, request a separate receiver-message availability assessment. Do not add GPS_RTK parsing or change correction gates under this phase.
- Do not touch: private caster credentials, active phone session, Cube/radio settings, motor outputs, saved routes, and unrelated dirty work. Phase 261 is uncommitted and unpushed.

## 2026-12-03 — Phase 261 final-source Android retry

- Done: tried the existing Pixel 3a without wipe or snapshot restore. Android completed boot, but the required preflight found a System UI ANR dialog and multiple Android/Google service ANRs before APK installation. The host had about 0.8 GB free RAM during boot. Saved window, ANR and crash evidence under ignored app/build/phase261-final-pixel-retry-20261203, then stopped the AVD. No source changed or test gate was bypassed.
- In progress: final-source synthetic Android UI acceptance after the Phase 261 model refinement. The prior healthy 2/2 AVD UI run and inspected screenshots predate that refinement.
- Broken or risky: both existing AVDs have failed recent final-source health checks. A clean preflight is required before installing or running the Android tests. No real Cube or caster test was performed for this phase.
- Next: free host memory or use an approved synthetic USB-phone check, then run the same focused UI methods and inspect final-source screenshots. Preserve unrelated dirty work; Phase 261 remains uncommitted and unpushed.
- Do not touch: active phone NTRIP or radio session, private credentials, Cube settings, motor outputs, saved routes, or unrelated work.

## 2026-12-02 — Phase 261 RTK log organization

- Done: organized the current-session-only RTK log into a live summary, separate 60-event history and 120-sample trend. Ten-second sampling continues during frequent GGA writes; routine GGA is a count after its first event. The UI shows dropped-entry counts and neutral 15-second caster/app-output idle-resume events. Both Bluetooth Classic and TCP use the same model and panel. See D-261-01 and phase-261-report.md.
- Verification: the full offline gate passed 588 JVM tests in 95 suites, both APK builds, and lint with 0 errors/19 warnings. The first existing Pixel 3a AVD failed Android health with a System UI ANR before testing. The existing Swastik_phone AVD passed health, and two focused synthetic UI methods passed twice with healthy Android; summary and event/trend screenshots were inspected. A later internal cache/accepted-flag refinement passed focused JVM and both APK builds but had no additional emulator rerun. No live caster or phone test in this phase.
- Final model follow-up: a concurrent 15-second idle threshold could obscure a caster-close event; terminal events now stay last. A sixth focused JVM regression test and both APK builds passed on final source. No Android UI run followed this final model-only adjustment.
- Final-source UI retry: the same existing Swastik_phone AVD did not reach completed boot after an offline/online ADB transition, with about 2.2 GB host RAM free. It was stopped without an install or test; final-source emulator acceptance remains open.
- 2026-12-03 retry: the final-source existing Swastik_phone AVD reached completed boot, but the required 30-second health preflight recorded a new Google Play services ANR before app installation. Evidence is in app/build/phase261-final-avd-retry-20261203; the AVD was stopped. Final-source emulator acceptance is still open, and no source changed in this retry.
- In progress: assess whether the selected Cube emits GPS_RTK or GPS2_RTK before proposing receiver-side read-only diagnostics. The current parser uses GPS_RAW_INT and does not decode those RTK messages.
- Broken or risky: app-side forwarding does not prove receiver acceptance or the cause of FLOAT. The fixed 15-second idle marker is an observation, not a fault diagnosis. Rings drop older entries and process death ends the log; counters disclose the dropped entries. A real-session visual check of this layout remains open.
- Next: review the scoped diff and, if needed, run an operator-started secured session later with the app's live panel visible. Keep caster credentials and coordinates private. Do not add receiver parsing or change correction gates without a separate review.
- Do not touch: active operator NTRIP session, Cube/radio settings, motor outputs, saved routes, credentials or unrelated dirty work. Phase 260 was committed and pushed as f2975f4; Phase 261 is uncommitted and unpushed.

## 2026-12-02 — Phase 260 session-only RTK diagnostic timeline

- Done: the owner selected a **current-session-only** timestamped RTK/GPS log. A bounded 120-entry in-memory timeline now appears on Bluetooth Classic and TCP NTRIP panels, with fixed event labels, ten-second samples, caster/RTCM rates and totals, successful app-side GGA write count, and fresh Cube-reported GPS fix/satellites/HDOP. No URL, credentials, raw packets or coordinates enter the log; no new destination, permission, dependency, persistence or vehicle command path was added. See [D-260-01](DECISIONS.md#d-260-01-keep-rtk-diagnosis-in-a-bounded-session-timeline) and [Phase 260](phase-260-report.md).
- Live evidence before this code change: in an operator-started secured `NEAR` session on physical USB phone `A059`, read-only UI inspection confirmed **VRS GGA on** and the default Mama GCS request profile. Caster bytes increased from 1,873 to 78,918, validated RTCM sent from 6 to 285, rejected frames stayed 0, and the Cube-reported fix changed from DGPS to RTK FLOAT. The caster remained active. This independently observed app/Cube panel evidence supports working correction delivery in that run; it does not prove RTK FIXED or field accuracy. The previous GGA-off zero-byte outcome remains historical evidence, and GGA dependency is supported for these NEAR trials rather than proven as a universal provider rule.
- Verification: offline gate passed 586 JVM tests in 95 suites with zero failures/errors/skips, debug and Android-test APK assemblies, and lint with zero errors/19 warnings. The 19 warnings include existing auth-format examples and dependency/manifest advisories; none points at the new log files. An existing no-wipe Pixel 3a emulator passed the 30-second health preflight. A first focused Android run was 1/2 from a test-only full-text assertion; after correcting it and rebuilding both APKs, the same two synthetic methods passed 2/2 with Android healthy. The screenshot at `app/build/phase260-rtk-log-synthetic.png` was visually inspected. No new live caster or Cube session was started for Phase 260.
- In progress: optional data-preserving phone update after the owner stops NTRIP, and a later operator-started log comparison if FLOAT persists. The current live phone session must not be interrupted without approval.
- Broken or risky: the log records correlation, not a receiver-side ambiguity explanation or surveyed accuracy. App-side forwarded counts are not receiver acknowledgments. Entries disappear on process death/new NTRIP attempt; the oldest are dropped after 120. Phone wall time can shift, so each entry also carries monotonic session elapsed time. HTTP still exposes credentials and GGA location on the network path.
- Next: after owner approval for a data-preserving phone update, install the new debug APK without clearing app data; any later live log trial is operator-started and secured. Compare fix transitions against caster/RTCM rates, GGA writes, satellites and HDOP while keeping coordinates and credentials private.
- Do not touch: active operator NTRIP session, private URL/password, Cube/radio settings, motor outputs, mission commands, saved route data or unrelated dirty work. Phase 260 is uncommitted and unpushed.
- Phone follow-up, 2026-12-02: after the owner stopped NTRIP and approved a data-preserving update, `adb install -r` succeeded for the debug and test APKs on physical `A059`. One focused synthetic log UI method passed (`OK (1 test)`), the post-test phone window had no Android error dialog, and `app/build/phase260-rtk-log-phone.png` was visually inspected. The owner then confirmed a secured rover with motor/ESC outputs physically disconnected and started the private `NEAR`/GGA-on Bluetooth session. Read-only USB UI inspection of the new log showed +200 s: 360,250 caster bytes, 1,361 validated/forwarded RTCM, 0 rejected, 19 GGA writes, Cube RTK FLOAT, 31 satellites, HDOP 0.61; later +346 s: 623,897 bytes, 2,300 validated/forwarded, 0 rejected, 33 GGA writes, Cube RTK FLOAT, 31 satellites, HDOP 0.52. No URL, credentials, raw packets or coordinates were collected. This verifies the new timeline updates during a real session; it does not identify the receiver-side reason for remaining FLOAT or prove field accuracy. The owner retains control of when to stop the live session.

## 2026-12-02 — Phase 259 NTRIP request-profile trial

- Done: owner approved [D-259-01](DECISIONS.md#d-259-01-offer-an-explicit-mission-planner-ntrip-request-profile). Implemented the default-off, session-only Mission Planner 1.3.83 NTRIP request profile with active-profile status and identity explanation above its checkbox. Only the NTRIP v2 User-Agent value/order with Ntrip-Version differs from the existing default. Dummy-caster tests passed. The full offline gate passed 583 JVM tests/94 suites with no failures/errors/skips, both APKs and lint (zero errors/nine warnings), before the UI-only order fix. A later final APK rebuild passed. Final debug/test APKs were installed with `adb install -r` on physical phone `A059` without clearing data. Four focused synthetic UI methods passed, then two reran and passed after the layout fix; the final prompt screenshot was visually checked. See [Phase 259](phase-259-report.md) for exact commands, counts and evidence.
- Live follow-up, 2026-12-02: owner started a secured Bluetooth/Cube `NEAR` session on physical `A059` with GGA off and the Mission Planner 1.3.83 profile selected. Read-only ADB UI confirmed caster acceptance; initial/later samples showed zero cumulative post-header body bytes, no first byte, zero validated/forwarded/rejected RTCM and Cube-reported DGPS. Final UI showed caster-closed status, zero bytes, no first byte and session end 82.5 s after acceptance. No URL, credentials or location were recorded. See [Phase 259](phase-259-report.md).
- In progress: root-cause diagnosis, a near-contemporaneous non-overlapping Mission Planner comparison, working correction delivery and Cube acceptance. The full JVM/lint gate preceded the UI-only layout change; final APK assemblies and two focused synthetic phone methods passed afterward.
- Broken or risky: both the earlier default-profile Phase 258 final session and this alternate-profile final session delivered zero post-header body bytes after caster acceptance. The alternate profile was not a sufficient fix in this run. The caster's reason, current network/provider behavior and exact client difference remain unproven; no RTK fix or Cube correction acceptance was observed.
- Owner clarification, 2026-12-02: the earlier Mission Planner success and Mama GCS failure were tested one after the other, not simultaneously. This weighs against simultaneous-account-session contention in that earlier comparison. It is a user report about an earlier app version, not a paired Phase 259 profile capture.
- Further owner report: a different laptop received corrections with Mission Planner's GGA option checked using the same physical Cube/GPS; the owner's Mission Planner screenshot at 12:32 IST showed zero input/messages and its GGA option appears checked. App trials had GGA off by owner choice. Actual GGA transmission, fix freshness and provider-side session reasons on both laptops are unverified.
- Two owner photos of the other laptop show Mission Planner 1.3.83 at approximately 1.8 kbps input with increasing RTCM message counts and GGA checked. This proves that laptop received corrections in the photographed session; Cube acceptance remains unverified. A GGA-off run on the same working laptop would isolate the GGA hypothesis without disclosing rover position to the caster.
- Owner follow-up: unchecking GGA on that same working laptop stopped RTCM reception. For the current NEAR service this makes GGA dependency the leading explanation for app sessions with GGA off. Earlier reported GGA-off Mission Planner success remains in the record and is not reconciled. No GGA-on app test has run. The owner previously declined app GGA; a fresh explicit opt-in is required before a live app trial because HTTP would expose rover position on the network.
- Network follow-up: a read-only phone check showed routing via `wlan0` with no Android global HTTP proxy configured. This does not prove identical laptop/phone caster paths or explain the empty stream.
- Next: obtain provider-side session status without credentials or raw payloads; compare a near-contemporaneous Mission Planner run if available. Do not infer correction delivery or RTK fix from caster acceptance alone or change GGA/gates without new evidence.
- Do not touch: private URL/password, GGA/location sharing without explicit selection, Cube/radio parameters, motor outputs, mission commands or unrelated dirty work. No Phase 259 commit/push is authorized.

## 2026-12-02 — Phase 258 caster body diagnostics

- Done: owner confirmed matched mountpoint `NEAR` and Mama GCS 0 bps caster input at sampled moments with zero rejected RTCM candidates while Mission Planner receives corrections. Recorded [D-258-01](DECISIONS.md#d-258-01-observe-caster-body-timing-without-exposing-ntrip-secrets) before code. Added session-only cumulative post-header caster bytes, first-data delay/none and accepted-to-end elapsed time to the shared Bluetooth/TCP RTK panel. The focused status test and dummy loopback body/EOF test passed; the final offline gate passed 582 JVM tests in 94 suites with zero failures/errors/skips, both APK builds and lint (zero errors/nine warnings). The debug app was installed on physical USB phone `A059` with `adb install -r` without clearing data; the test APK was installed; two focused Classic synthetic UI methods passed. The diagnostic screenshot at `C:\Users\swastik\AppData\Local\Temp\mama-gcs-phase254-local-build\phase258-rtk-diagnostics-phone.png` was visually checked for byte total and timing fields. See [Phase 258](phase-258-report.md) for commands and evidence.
- Live follow-up, 2026-12-02: the owner confirmed a secured rover with motor/ESC outputs physically disconnected, connected Cube/Bluetooth and started `NEAR` NTRIP with GGA off on physical phone `A059`. Read-only ADB UI samples showed caster acceptance, cumulative post-header body bytes 0, no first byte, validated/forwarded/rejected RTCM 0 and Cube-reported DGPS. The final screen after owner stop showed `NTRIP caster closed the stream` and ended 107.8 s after acceptance. Earlier samples are not proven to be one uninterrupted attempt. The final captured session had no post-header bytes; why the stream ended is unknown. Mission Planner was unavailable for a near-contemporaneous run. No URL, credentials or location was collected.
- In progress: near-contemporaneous non-overlapping Mission Planner comparison, correction delivery/Cube acceptance, and healthy-emulator runtime acceptance. Both existing emulators failed health preflight before APK installation: Pixel 3a on a Google services ANR, then `Swastik_phone` on a System UI ANR. Filtered events were retained and both emulators stopped without dismissing dialogs. The earlier phone UI test used synthetic state only.
- Broken or risky: Phase 257's matched-header experiment showed sampled 0 bps and zero validated RTCM before EOF; its **cumulative body-byte total was not measured**. The Phase 258 final phone session did measure zero body bytes after HTTP acceptance, but the caster's reason and any exact client incompatibility remain unproven. No validated RTCM reached the Cube in that session; RTK fix and Cube acceptance remain unverified.
- Next: compare near-contemporaneous non-overlapping Mission Planner and phone sessions under a separately secured, operator-started live scope; the new total distinguishes a truly empty response body from a quiet five-second rate sample. Do not collect the URL, password, GGA position or raw RTCM.
- Do not touch: private URL/password, Cube/radio parameters, motor outputs, mission commands, saved operator data or unrelated demo/recovery/output work. Phase 258 is uncommitted and unpushed.

## 2026-12-01 — Phase 257 matched NTRIP request follow-up

- Done: owner photos and replies confirm Mission Planner 1.3.83 received RTCM on mountpoint `NEAR` with GGA and NTRIP v1 off, using the same internet connection as the Mama GCS phone. This weighs against a GGA-required explanation for the matched test. Aligned Mama GCS's NTRIP v2 request by dropping `Accept` and sending `Connection: close`; kept its own User-Agent and all credential, HTTP opt-in, heartbeat, CRC and correction-send gates. Focused mock-caster tests passed; final offline gate passed 577 JVM tests in 94 suites, both debug APK builds and lint with zero errors/nine warnings. Installed the changed debug app on the USB phone with `adb install -r` without clearing data. See [Phase 257](phase-257-report.md) and [D-257-01](DECISIONS.md#d-257-01-align-ntrip-v2-request-headers-with-the-matched-mission-planner-client).
- In progress: real caster compatibility. The owner-started phone session reproduced HTTP success followed by 0 caster input and stream EOF, with Bluetooth still Connected. The header difference was not sufficient. Mission Planner was disconnected during that run; its host, port, account and mountpoint match, but a contemporaneous retry was unavailable.
- Broken or risky: no RTCM was forwarded, so Cube acceptance and RTK fix remain unverified. A current caster/account issue and remaining phone/client differences are unresolved. HTTP exposes the password and optional position on the network after explicit opt-in. The previously disclosed password needs rotation.
- Next: compare non-overlapping Mission Planner and phone sessions close together in time, or obtain provider-side credential-free session status. If Mission Planner streams while the phone gets zero/EOF, inspect sanitized protocol metadata and remaining client differences before another edit. Do not treat the header change as a proven fix.
- Do not touch: private caster credentials, Cube/radio parameters, motor outputs, mission commands, saved phone routes/settings, or unrelated dirty work. Phase 257 is uncommitted and unpushed.
- Evidence correction, 2026-12-02: the Phase 257 panel showed a five-second rate of 0 bps at sampled moments, not a cumulative caster byte total. No validated/forwarded RTCM was observed before EOF; total body bytes were unmeasured. See [Phase 258](phase-258-report.md).

## 2026-12-01 — Live Phase 256 phone follow-up

- Done: on the USB phone, read-only inspection of the actual Bluetooth Classic RTK screen showed the panel title, rates and empty states readable. The operator started NTRIP; four observations over about four minutes showed Bluetooth Connected and displayed Cube-reported DGPS, but 0 caster input at the sampled moments, 0 accumulated validated RTCM and 0 forwarded. GPS fix freshness was not independently checked. The app then displayed `NTRIP caster closed the stream` while Bluetooth remained Connected. The Classic read path maps stream EOF to that message. See [Phase 256](phase-256-report.md).
- In progress: identify why the caster path yielded no RTCM and ended. The owner chose to keep VRS GGA off; whether the mountpoint requires GGA is unverified. The previous selected-heartbeat gap remains separate.
- Broken or risky: no live RTCM reached the app, so forwarding, Cube acceptance and RTK fix remain untested. The end-of-stream message does not identify which network component ended the connection. No persistent RTK title-overlap defect was established in the actual app.
- Next: compare the same mountpoint's behavior in an independent client with GGA off, or run a separately approved GGA-on test if the owner accepts sharing rover position. Preserve the 5-second correction heartbeat gate. Do not treat caster Connected as RTK functioning.
- Do not touch: private caster credentials, Cube/radio parameters, motor outputs, mission commands, saved phone routes/settings or unrelated dirty work.
- Evidence correction, 2026-12-02: Phase 256's phrase “no live RTCM reached the app” was stronger than the available counter evidence. It showed sampled 0 bps rates, zero validated RTCM and EOF; cumulative body bytes were not measured.

## 2026-12-01 — Phase 256 USB phone verification

- Done: installed the current debug app and test APK on the USB phone with data-preserving `adb install -r`. The two isolated synthetic RTK panel methods each passed `OK (1 test)`: populated Classic status and empty TCP status. Pulled and visually inspected the synthetic RTK screenshot. See [Phase 256](phase-256-report.md).
- In progress: live caster-to-app-to-Cube correction and RTK-fix verification remains open; the reference-station map still needs a validated coordinate decoder.
- Broken or risky: earlier existing-AVD boots logged Android System UI ANRs before installation. The phone checks do not establish live Cube acceptance or resolve the earlier selected-heartbeat gap. No phone route/settings were intentionally changed; the synthetic test wrote only a QA screenshot.
- Next: with a secured live setup, compare panel rates, RTCM type counts and Cube GPS fix against independent caster and Cube evidence. Keep correction-send gates intact.
- Do not touch: private caster credentials, Cube/radio parameters, motor outputs, mission commands, operator saved data, existing AVD data or unrelated dirty work.

## 2026-12-01 — Phase 256 RTK stream status panel

- Done: added a read-only NTRIP stream panel to Bluetooth Classic and TCP. It shows caster input and validated RTCM forwarded rates, bounded CRC-checked RTCM type counts, observed Base/GPS/GLONASS/Galileo/BeiDou groups, a validated base station ID when present, and the existing separate Cube-reported GPS fix. No new dependency, destination, persistence, credential display, vehicle command or correction gate. See [Phase 256](phase-256-report.md) and [D-256-01](DECISIONS.md#d-256-01-show-bounded-ntrip-stream-evidence-in-the-rtk-screen).
- In progress: Android visual acceptance. The final-source offline gate passed 577 JVM tests in 94 suites with no failures/errors/skips; both debug APKs assembled and lint reported zero errors/nine warnings. `git diff --check` exited zero. The targeted Android UI tests compiled but were not run after both existing AVDs failed health preflight. Older demo, recovery and output work remains separate from this NTRIP change.
- Broken or risky: both existing AVDs logged Android System UI ANRs during startup, before APK installation. The focused synthetic UI tests and screenshot inspection are still open. No live Cube acceptance or RTK fix follows from the new stream counters. A base-position map is not implemented because reference coordinates are not yet decoded/validated.
- Next: run the two focused UI tests on a healthy existing emulator. With a secured live setup, compare the panel against independent caster and Cube evidence. Do not widen the 5-second heartbeat correction gate because of the earlier observed gap.
- Do not touch: private caster credentials, Cube/radio parameters, motor outputs, mission commands, operator saved data, existing AVD data or unrelated dirty work.

## 2026-12-01 — Live Bluetooth NTRIP drop observation

- Done: on the USB-connected phone, the owner-started Classic NTRIP session showed the caster connected but zero validated RTCM sent, with VRS GGA off. During a read-only watch, the top bar changed to `Link lost` and NTRIP reported `Cube heartbeat or Bluetooth link lost.` In the same Classic session the heartbeat timing card later recorded one completed 12,097 ms gap; other input and selected-position messages were observed after the 5-second threshold before heartbeat recovery. The Classic socket subsequently showed OPEN and a fresh heartbeat. No caster request, GGA, correction, parameter write or vehicle command was initiated by Codex. See the dated live follow-up in [Phase 255](phase-255-report.md).
- In progress: determine why accepted Cube heartbeats pause while other selected messages continue. The app's current correction gate intentionally stops NTRIP after 5 seconds without a fresh selected heartbeat; it does not auto-resume.
- Broken or risky: the observation does not locate the missing heartbeats between Cube, radio, Bluetooth and decoder. The caster supplied no validated RTCM while GGA was off; whether this mount requires GGA remains unverified. Do not extend the correction-send freshness gate or assume RTK is working from a connected caster.
- Next: compare heartbeat timing and decoder/radio counters during another read-only session, ideally against an independent ground station on the same telemetry path. Once the heartbeat path is stable, the operator can separately test the provider-required GGA option with awareness that it shares rover position. Keep the rover secured and rotate the previously disclosed caster password before live use.
- Do not touch: live credentials, Cube/radio parameters, motor outputs, mission commands, operator saved data, or unrelated dirty work.

## 2026-12-01 — Phase 255 NTRIP format check follow-up

- Done: the owner reports Mission Planner accepts the caster while Mama GCS shows a local host error on the connected Bluetooth screen. A synthetic URL with the same dotted-user/IP/port/mountpoint shape parses, while extra `@` and malformed IPv4 examples reproduce a null URI host. Added a local **Check format only** action to both NTRIP prompts and credential-free authority guidance without changing URL acceptance or network/send gates. Final-source gate passed 573 JVM tests and lint with zero errors/nine warnings; a final eight-test NTRIP unit rerun also passed. The existing emulator passed 10/10 targeted prompt tests with clean Android health, and the USB phone received a data-preserving update followed by 2/2 dummy-data UI tests. The synthetic dialog screenshot was visually inspected. See [Phase 255](phase-255-report.md) and [D-255-01](DECISIONS.md#d-255-01-check-ntrip-url-syntax-without-opening-a-caster-session).
- In progress: owner correction of the private URL and a later live caster check. The Phase 255 format check is grouped with the related NTRIP stream status change; older demo/recovery/output work remains separate.
- Broken or risky: the updated phone's local check reports more than one `@` before the caster host, but the exact character source remains private and unknown. A corrected format will not by itself prove caster authentication, RTCM delivery or RTK fix. The earlier phone screenshot showed DGPS and zero corrections sent. The previously shared credential needs rotation before live use.
- Next: on the phone, use exactly one `@` as the credential/host separator. Encode any `@` inside the password as `%40`, or remove an accidental extra sign. Run **Check format only** again and report only the result. A later live caster check requires a secured Cube setup and fresh selected-link heartbeat.
- Do not touch: live caster credentials, Cube/radio parameters, motor/ESC outputs, mission commands, operator route data, old AVD data, and unrelated Phase 247/demo, Phase 250, Phase 253 or `output/` work.

## 2026-12-01 — Phase 254 Bluetooth NTRIP URL diagnosis

- Done: the owner reported a manually typed NTRIP URL rejected as invalid on the Bluetooth path. A dummy URL matching the stated structural form parsed, so the exact live input fault remains unknown. Added credential-free, part-specific URL errors in the shared parser, showed the plain-text format in the Classic prompt, and made both Bluetooth/TCP dialogs hide the keyboard before showing errors. Local syntax and HTTP opt-in now run before the unchanged fresh-heartbeat gate, so invalid input is diagnosed without a Cube link. Final app/test APKs built in a temporary local build directory after OneDrive reparse points blocked only the repository's generated Android-test output. The USB phone received data-preserving APK updates. The focused synthetic error/keyboard test passed with a visually clear screenshot; the real disconnected Bluetooth screen showed the missing-port error for a dummy input; two existing Bluetooth/TCP opt-in tests passed. Final-source host gate passed 572 JVM tests and lint with zero errors/19 warnings. See [Phase 254](phase-254-report.md) and [D-254-01](DECISIONS.md#d-254-01-explain-ntrip-url-syntax-failures-without-changing-acceptance-rules).
- In progress: owner retry of the private URL locally in the updated app; a later live Cube/caster check remains open. Phase 254 remains separate from earlier Phase 247/demo, Phase 250, Phase 253 and `output/` work.
- Broken or risky: the Cube link is currently unavailable, so no real caster connection, reverse radio forwarding, GPS correction acceptance or RTK fix was tested. The reported invalid URL may be a typo or unsupported character; the updated app now identifies the rejected part without echoing credentials. HTTP credentials and optional GGA remain exposed on the network unless the provider offers HTTPS. The previously shared caster credential should be rotated.
- Next: enter the private URL locally in the updated app and report only the resulting status/error text. The Cube can remain disconnected for this syntax check. If syntax and HTTP opt-in pass, a later live test requires the identified Bluetooth session and a fresh Cube heartbeat. Do not paste the URL/password into chat. Investigate any HTTP status, timeout or stream failure separately from local syntax validation.
- Do not touch: live caster credentials, Cube/radio parameters, motor/ESC outputs, vehicle commands, operator route data, old AVD data, unrelated Phase 247/demo and Phase 250 work or `output/` artifacts.

## 2026-11-30 — Phase 253 existing-emulator recovery retry

- Done: owner approved a no-wipe existing-AVD retry. `Swastik_phone` completed boot once with `-gpu swiftshader` and once with `-gpu host`; both attempts failed the required health preflight on an Android System UI ANR. Captured window/event logs and stopped each AVD without a wipe, snapshot save or ANR dismissal. No app source changed. See [Phase 253](phase-253-report.md) and [D-253-01](DECISIONS.md#d-253-01-compare-reversible-emulator-renderers-for-recovery-acceptance).
- In progress: final-source Android recovery tests and screenshot inspection remain open. Phase 247/demo, Phase 250 and `output/` changes remain separate. Phase 253 is documentation only and uncommitted/unpushed.
- Broken or risky: both renderers failed before APK installation, so Phase 253 has no Android test or visual result. About 1.9 GB host RAM was free during the second failure; this suggests, but does not establish, memory pressure. The owner could not close Chrome. Do not claim the Phase 252 warning-first layout is visually accepted.
- Next: when a genuine host resource change is available, retry a no-wipe boot of an existing AVD and require the 30-second health gate before installing the final APKs and running the five focused synthetic recovery checks. Inspect the warning screenshot. Do not repeat identical unhealthy boots or count preflight failures as app failures.
- Do not touch: existing AVD data, phone/operator route data or real Keystore alias, Phase 247/demo and Phase 250 work, `output/`, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-30 — Phase 252 recovery warning and existing-emulator acceptance

- Done: owner approved a bounded existing-emulator recovery check. A no-wipe cold boot of `Swastik_phone` passed two Android health preflights. The focused run passed three isolated Keystore/storage methods and one ViewModel workflow method; the Compose test failed because the local-data-loss warning was below the visible part of the backup preview. Moved that warning before route details and added a screenshot capture to the focused UI test. The final offline Gradle gate passed 571 JVM tests, both debug APK builds and lint with zero errors/17 warnings. See [Phase 252](phase-252-report.md) and [D-252-01](DECISIONS.md#d-252-01-put-key-loss-restore-warning-first-in-the-backup-preview).
- In progress: final-source Android UI/runtime acceptance and visual inspection. Older Phase 247/demo, Phase 250 and `output/` work remains separate; Phase 252 commit/push status is recorded in Git.
- Broken or risky: the first focused Android run was **4/5**, not acceptance. After the layout fix, two no-wipe `Swastik_phone` and one Pixel 3a boots failed the required health preflight on Android System UI ANRs before updated APK installation. A 2048 MB guest-RAM override did not help. No final-source screenshot or Android test result exists. Do not certify backup recovery or a production release from the build/JVM results.
- Next: when an existing AVD passes preflight, install the final APKs without clearing data, run the five focused methods and inspect the saved recovery-warning screenshot. Then perform a separately authorized independent target-device backup restore before release. Preserve failed logs; do not dismiss ANRs or wipe an AVD to obtain a green result.
- Do not touch: actual app Keystore alias, normal emulator/phone route data, existing AVD data, Phase 247/demo and Phase 250 work, `output/`, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-30 — Phase 251 key-loss recovery follow-up

- Done: owner approved the narrow Plan recovery exception. When local route loading fails, Restore encrypted backup remains available for file selection, decrypt-preview and explicit replacement; editing, ordinary import/export and backup creation stay blocked. The preview warns about replacement of unreadable stored routes. Added synthetic host, Android workflow, Compose UI and isolated temporary-key-loss tests. The final offline Gradle gate passed: 571 JVM tests with zero failures/errors/skips, both debug APK builds, and lint with zero errors/17 warnings. See [Phase 251](phase-251-report.md), [D-251-01](DECISIONS.md#d-251-01-verify-keystore-backed-route-persistence-in-an-isolated-android-store) and [security boundaries](security.md).
- In progress: final-source Android runtime and visual acceptance, plus owner diff review. Pre-existing Phase 247/demo, Phase 250 and `output/` changes are separate work and remain preserved.
- Broken or risky: two no-wipe `Swastik_phone` boots and one existing Pixel 3a boot failed the required Android health preflight with System UI/Bluetooth ANRs before final-source tests could run. The earlier 2/2 Keystore instrumentation pass applies to the preceding test-only source. A confirmed restore replaces all local route slots; a route absent from the backup may be unrecoverable after key loss. This has not been accepted as a production recovery procedure.
- Next: run the three focused new Android tests only after an existing emulator passes the health preflight; keep its saved app data and key intact. Then review the full diff and perform an independent target-device backup restore before release. Do not downgrade encrypted route data without a proven compatible recovery path.
- Do not touch: normal emulator/phone route data, actual app Keystore alias, existing AVD data, Phase 247/demo work, `output/`, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-30 — Phase 251 initial Android Keystore route-storage verification

- Done: added an isolated Android instrumentation test for the real Keystore-backed repository. Synthetic draft, recovery and library values were encrypted, persisted across a DataStore reopen, and remained unchanged after a wrong-key read failed; the original key still read all three. On the existing offline `Swastik_phone` AVD, `MissionStorageKeystoreTest` passed 2/2 with a clean post-run Android health gate. Focused migration JVM tests passed 6/6; Android-test compile/assembly and lint passed. See [Phase 251](phase-251-report.md) and [D-251-01](DECISIONS.md#d-251-01-verify-keystore-backed-route-persistence-in-an-isolated-android-store).
- In progress: owner review of the focused test, decision and report. Phase 251 is uncommitted and unpushed; earlier Phase 247/demo and Phase 250 work plus `output/` remain preserved.
- Broken or risky: the first online AVD preflight failed with a new Google Play services ANR; the separate offline preflight and test passed. The test does not remove the app's real key, prove process restart on its temporary file, or validate key-loss recovery/downgrade. Phase 250's manual synthetic app restart and backup roundtrip are separate evidence; target-phone performance/restore remain open.
- Next: review the Phase 251 diff. Before release, verify an export and independent restore on a target phone and a compatible recovery artifact without clearing operator data; do not treat emulator success as hardware or production readiness.
- Do not touch: normal emulator/phone route data, actual app Keystore alias, existing AVD data, Phase 247/demo work, `output/`, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-30 — Phase 250 existing-emulator backup acceptance

- Done: added labelled, timed backup stages to the focused Android test without dropping route assertions. On the existing `Swastik_phone` AVD, after a clean offline health preflight, the revised test passed `OK (1 test)` with zero new ANRs/crashes. Manual Android document-picker export, preview, cancel, confirmed restore and app-restart persistence passed using a synthetic one-waypoint route. Airplane mode was restored to its original off state. The final offline Gradle gate succeeded (6 executed, 91 up-to-date): 570 cached JVM results with zero failures/errors/skips, both APK builds up-to-date, fresh lint zero errors/17 warnings. See [Phase 250](phase-250-report.md) and ignored `app/build/acceptance-20261130-133309-aacf8945/` plus `app/build/phase250-manual-saf/`.
- In progress: owner review of the focused test/documentation diff. Phase 250 is uncommitted and unpushed; synthetic route and backup remain on the disposable emulator as evidence.
- Broken or risky: earlier no-wipe AVD boots and the first five-second test failed with Android/Google services ANRs; the failed evidence is retained. Encode took 8.9 seconds and preview 7.3 seconds on this emulator, so target-phone latency needs measurement. This is synthetic emulator acceptance only, not a full regression, phone/cloud-provider check or hardware proof.
- Next: review the diff and timing; before release, restore a fresh export on a target phone and retain another recovery copy until that succeeds. The owner declined a new AVD.
- Do not touch: existing AVD data, Phase 247/demo work, `output/`, operator phone/app data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-28 — Phase 249 portable encrypted route backup

- Done: added a versioned AES-GCM backup codec, bounded route snapshot, atomic repository restore, create/restore controls using the Storage Access Framework, passphrase dialogs, restore preview and explicit replace confirmation. Backup covers saved draft, current unsaved editor state as recovery, and all library entries. Added codec and repository synthetic tests plus an instrumentation workflow test for preview/cancel/failure/retry/confirm. See [Phase 249](phase-249-report.md), [D-249-01](DECISIONS.md#d-249-01-passphrase-encrypted-portable-mission-backup), and [security boundaries](security.md).
- Done: final software gate passed 570 JVM tests (0 failures/errors/skips), Android-test compilation, both debug APK builds, and lint (0 errors/28 warnings). The retained Pixel 3a AVD passed the read-only 30-second preflight. See [Phase 249](phase-249-report.md) for evidence and the blocked runtime attempt.
- In progress: owner review of the focused Phase 249 diff. No phone, document-provider operation, Cube or hardware was used.
- Broken or risky: the connected instrumentation runner installed APKs but ADB timed out before a test result appeared; runtime UI acceptance is blocked. Forgotten passphrase means no recovery; Compose passphrases and existing route-codec plaintext intermediates briefly exist as immutable `String` values; interrupted document-provider writes can leave partial files. Backup is version 1 with no cross-version migration path; on-device KDF time and real SAF export/import are unverified.
- Next: review the Phase 249 source, then run the focused workflow test and a dummy route backup export/import on a healthy disposable emulator. Keep another recovery copy until the imported backup is verified.
- Do not touch: Phase 247 changes, `output/`, operator phone/app data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-28 — Phase 248 encrypt mission routes at rest

- Done: owner approved AES-GCM encryption for the working draft, recovery copy and saved-route library, including legacy migration and preservation on failure. Added a versioned Android Keystore cipher with package/slot AAD and integrated encrypted new writes plus atomic lazy migration in `LocalMissionDraftRepository`. Added synthetic repository migration/failure tests and an isolated-key Android Keystore instrumentation test. See [Phase 248](phase-248-report.md), [D-248-01](DECISIONS.md#d-248-01-encrypt-device-local-mission-route-storage) and [security boundaries](security.md).
- Done: final focused repository migration tests passed 4/4; `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and `:app:lintDebug` succeeded (zero lint errors, 28 warnings). Evidence is under ignored `app/build/test-results/testDebugUnitTest/` and `app/build/reports/lint-results-debug.xml`; generated APKs are under `app/build/outputs/apk/`.
- In progress: review the scoped diff. Keystore runtime test remains unrun because the existing Pixel 3a AVD never reported `sys.boot_completed=1`; the required preflight stopped before installation.
- Broken or risky: uninstall/key loss can strand encrypted routes, and an older APK cannot read encrypted envelopes. This does not protect a rooted device or plaintext route exchange exports. Phase 247 demo changes and old untracked `output/` files predate this phase and remain untouched.
- Next: rerun `MissionStorageKeystoreTest` only after the retained emulator passes Android health checks; require a tested route export/recovery and compatible rollback path before production release.
- Do not touch: `output/`, operator phone/app data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials or map keys.

## 2026-11-28 — Phase 247 guided hardware-free demo

- Done: Systems → Guided demo now presents four in-memory sample panels for local route planning, illustrative coverage strips, a schematic saved-map view and sample telemetry. A persistent `DEMO · SAMPLE DATA` banner labels the data, and text states that it is illustrative, not a live link, saved plan, map source or vehicle command. The screen has no production editor, map-provider, transport or persistence callbacks. README points operators to the demo. See [Phase 247](phase-247-report.md) and D-247-01.
- In progress: source review and requested implementation handoff. Phase 247 is uncommitted and unpushed; older untracked `output/` artifacts remain preserved.
- Broken or risky: build, lint and emulator checks have not been run in this phase. Static sample copy can become stale; route/coverage illustrations are schematic and telemetry values are fictional. Do not present them as evidence of rover behavior.
- Next: request a software build and focused visual test on an existing healthy disposable emulator; inspect the demo at phone and tablet widths before treating it as presentation-ready.
- Do not touch: operator phone/data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials, Google key or unrelated `output/` artifacts.

## 2026-11-28 — Phase 246 capability guide and README correction

- Done: Systems → Capabilities & limits now gives a static, read-only overview of implemented software, live-proof requirements and unavailable rover controls. The Classic card correctly mentions optional RTK forwarding. README now acknowledges saved OpenFreeMap field packs and links to this handover. The final software gate passed 559 JVM tests, both debug APK builds and lint (zero errors/28 warnings). The focused guide walkthrough passed on the existing AOSP emulator in landscape and portrait after an Android first-use overlay was dismissed; final-source rerun passed `OK (1 test)` with clean pre/post Android health and clear screenshots. See [Phase 246](phase-246-report.md) and D-246-01.
- Done: committed and pushed as `4ec99dc5853fd15f308a6149f87a331df56386e8` on `main`; older untracked `output/` artifacts were preserved.
- Broken or risky: the first screenshots were obscured by Android's fullscreen tutorial and are not visual acceptance; the guarded rerun produced clear evidence. Static capability wording can become stale as features change. Synthetic UI checks do not prove Cube GPS/RTK accuracy, authenticated vehicle identity or operational safety.
- Next: review the Phase 246 source/documentation diff and maintain the guide when capabilities change. A real GPS/RTK and field-position check still needs a separately safe live setup; no hardware work was done here.
- Do not touch: operator phone/data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials, Google key or unrelated `output/` artifacts.

## 2026-11-28 — Phase 245 working plan on selected saved field map

- Done: Operate → Browse areas → a complete saved map now offers a default-hidden, read-only working-plan overlay. Orange route/outline geometry is distinguished from the blue saved-map boundary, and the screen identifies route points and valid outline vertices outside that selected pack. The map camera and mission draft remain unchanged by the toggle; no edit or upload callback is supplied. The final software gate passed 559 JVM tests, both debug APK builds and lint (zero errors/28 warnings). Final synthetic online pack preparation and separate offline emulator UI test each passed `OK (1 test)` with clean Android health; screenshot shows visible orange markers, blue border and nonoverlapping notices. See [Phase 245](phase-245-report.md) and D-245-01.
- In progress: owner diff review. The owner requested commit and push after verification; check Git for the resulting status. Earlier Phase 243/244 records and older `output/` artifacts remain preserved.
- Broken or risky: early camera/visual attempts failed and are retained in the report. The comparison uses a cached-map rectangle, not a surveyed field or safe route boundary; only a synthetic map was exercised. No live rover or phone verification was performed.
- Next: review the focused production/test diff and final screenshot. When real field coordinates and a safe hardware scope are available, compare the actual planned route against the operator's saved field on the phone without issuing mission or motor commands.
- Do not touch: operator phone/data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials, Google key or unrelated `output/` artifacts.

## 2026-11-28 — Phase 244 Operate saved field map offline check

- Done: a focused synthetic test prepared a native-complete OpenFreeMap field pack, restarted the app with Android networking off, opened it from Operate → Browse areas, and verified camera framing, boundary layer, rendered tiles/border and unchanged working mission. Both final emulator methods passed `OK (1 test)` separately; Android health passed, the test pack was deleted and emulator networking restored. The scoped build/JVM/lint gate passed (557 existing JVM tests were UP-TO-DATE, lint zero errors/27 warnings). See [Phase 244](phase-244-report.md) and D-244-01.
- In progress: owner diff review. Phase 244 is uncommitted and unpushed; earlier Phase 243 changes and older `output/` artifacts remain untouched.
- Broken or risky: the first test compile, early legend assertion and premature blank screenshot failed before the corrected final run; all are retained in the report. The small offline pack does not cover the whole viewport, so the app correctly warns that some map area may be unavailable. Synthetic map rendering does not establish real field accuracy or rover position.
- Next: review the scoped diff; later check a real saved field and actual GPS position under a separately authorized hardware scope.
- Do not touch: operator phone/data, Cube/radio/RTK settings, motor outputs, mission commands, caster credentials, Google key or unrelated `output/` artifacts.

## 2026-11-27 — Phase 243 Google planned-area preview verified on existing emulator

- Done: the synthetic Google preview test passed OK (1 test) on a healthy registered Google APIs emulator using temporary 3 GB runtime RAM. Its automatic camera fit included both route points without tapping Fit; the screenshot visibly shows Google tiles, numbered markers and route line, with no rover marker. The synthetic unavailable-map recovery test passed separately on healthy AOSP (OK, 1 test). The final scoped Gradle gate passed, with 557 existing JVM tests, both debug APKs and lint. No production app behavior changed. See [Phase 243](phase-243-report.md), D-243-01 and D-243-02.
- In progress: owner diff review. The Phase 243 test and documentation changes are uncommitted and unpushed; older untracked output artifacts remain untouched.
- Broken or risky: earlier Google emulator ANRs, empty-AVD disk failures and two test-control timeouts remain in the phase report. The timeouts came from a test assumption about visible controls under 2× text; the final direct camera assertion passed. Google tiles still depend on the configured key, network and provider. Synthetic route geometry does not prove a real field position, GPS fix or RTK accuracy.
- Next: review the scoped diff; later verify an actual saved field outline and rover GPS only under separate safe live conditions. No further Phase 243 emulator retry is needed.
- Do not touch: operator phone or saved data, Cube/radio settings, motor outputs, mission commands, caster credentials, Google key value or unrelated output artifacts.

## 2026-11-27 — Phase 242 planned-area browsing

- Done: added Operate → Browse planned areas for complete local saved field maps, the current plan and saved routes. Route selection opens a read-only, fitted map preview with no rover marker, mission upload or working-draft mutation; the screens distinguish planned geometry from rover position. The final app-source gate passed 557 JVM tests, both debug APK builds and lint with zero errors/27 warnings. Five focused synthetic Android UI tests passed on a healthy disposable AOSP emulator, including the Operate navigation path and visible numbered route markers. See [Phase 242](phase-242-report.md) and D-242-01.
- In progress: owner review of the Phase 242 diff and a configured Google Maps visual check. Older untracked `output/` artifacts remain untouched.
- Broken or risky: native MapLibre was visually tested, while the Google Maps fit path was only compiled. The focused saved-pack test checks eligible listing and selection; a real saved pack was not opened in this phase. No rover GPS fix, field coordinates or RTK accuracy is established by plan browsing.
- Next: review the scoped diff. If using Google Maps, check a configured device; when real field coordinates exist, open a saved pack and planned route and confirm they match the intended field. Live rover location still requires a separate safe GPS fix check.
- Do not touch: Cube or radio settings, motor outputs, mission commands, caster credentials, operator phone data or unrelated `output/` artifacts.

## 2026-11-27 — Phase 241 no-fix map position

- Done: read-only USB phone evidence showed Cube `GPS_RAW_INT` NO FIX, zero satellites and fresh `GLOBAL_POSITION_INT` at 0,0; the app followed that point into ocean tiles. With the owner's explicit approval, Mama GCS now treats 0,0 as unavailable while GPS fix is UNKNOWN or NO FIX, excludes it from the in-memory map track and labels the map status clearly. The full software gate passed: 557 JVM tests, zero failures/errors/skips, both debug APKs and lint zero errors/27 warnings. A data-preserving phone update succeeded; two subsequent live screenshots showed `GPS no fix · rover position unavailable`, no false rover dot and land map tiles. See [Phase 241](phase-241-report.md) and D-241-01.
- In progress: owner diff review and a separately scoped check of actual Cube GPS fix and location once a usable antenna signal is available. No emulator Android suite was run in this phase.
- Broken or risky: the Cube still reports no GPS fix and zero satellites; the app cannot determine its real location or prove RTK accuracy. This display fix does not change GPS hardware, Cube parameters or vehicle command behavior.
- Next: obtain a real Cube GPS fix, then confirm nonzero field coordinates and a correctly placed rover marker in Mama GCS. If satellites remain zero outdoors, have the hardware team inspect GPS module power, antenna and Cube-side GPS status. Review the uncommitted diff before any commit or release.
- Do not touch: Cube/radio parameters, motor outputs, mission commands, live caster credentials, unrelated `output/` artifacts or operator phone data.

## 2026-11-27 — Phase 240 Bluetooth Classic RTK injection

- Done: owner approved the typed Bluetooth correction boundary. The selected T12/HC-05 Classic socket can now send only CRC-validated RTCM3 encoded as MAVLink `GPS_RTCM_DATA` (233); generic vehicle sends stay blocked. The existing single-URL NTRIP prompt, explicit HTTP opt-in, optional fresh Cube GGA, bounded caster stream and sent/rejected counters appear on the Classic settings screen. Start and every correction require a fresh selected-autopilot heartbeat from the same session; stop, disconnect and app background close NTRIP. The final-source full gate recorded 555 JVM tests with zero failures/errors/skips, both debug APKs and lint zero errors/27 warnings. A focused synthetic screen test passed twice on the data-preserved USB phone (`OK (1 test)` each run), and empty-prompt/RTK controls were visually inspected. The final APK was installed without clearing phone data. See [Phase 240](phase-240-report.md) and D-240-01.
- In progress: owner diff review and a separately scoped live bench acceptance.
- Broken or risky: no Cube or radio link was available for this phase. A phone-side correction write does not prove reverse T12/R12 forwarding, Cube acceptance, GPS RTK fix or field precision. HTTP discloses credentials and optional GGA position on the network path; use rotated credentials, never the URL shared in chat.
- Next: review the diff. When hardware is available and motor/ESC outputs are physically disconnected, verify Classic heartbeat, caster connection, correction counters and Cube-reported GPS fix without changing Cube parameters or sending rover commands.
- Do not touch: Cube/radio parameters, motor outputs, mission commands, live caster credentials, unrelated `output/` artifacts or operator phone data.

## 2026-11-27 — Phase 239 phone UI acceptance

- Done: installed the final Phase 239 app and Android test APKs on the USB phone with `adb install -r` (both succeeded, saved data retained). `NtripPromptUiTest` passed on the phone: `OK (1 test)` in 4.193 seconds (`app/build/phase239-phone-ui-test.txt`). Manual screen inspection confirmed the RTK section, masked single-URL prompt, readable HTTP warning, both opt-ins default-off, and cancellation returning to `NTRIP: Stopped`; screenshots are ignored under `app/build/phase239-phone-rtk.png`, `phase239-phone-ntrip-dialog.png`, `phase239-phone-http-warning.png`, and `phase239-phone-after-cancel.png`. Mama GCS remained resumed and a bounded log check found no matching app fatal exception or ANR.
- In progress: owner review of the Phase 239 diff and a separately scoped live bench acceptance using rotated caster credentials.
- Broken or risky: the phone UI test used only a dummy URL with TCP disconnected. No production caster, actual GGA exchange, RTCM delivery to the Cube, receiver RTK fix or field accuracy was proven. HTTP exposes credentials and optional rover position on the network path.
- Next: on a secured bench with an RTK-capable receiver and an active direct TCP telemetry link, the operator can enter rotated caster credentials, explicitly opt into HTTP if necessary, optionally enable GGA, and compare caster/RTCM counters with Cube-reported GPS fix. Do not infer an RTK fix from a sent counter.
- Do not touch: Cube parameters, motor outputs, mission commands, live caster credentials, unrelated `output/` artifacts or existing emulator data.

## 2026-11-26 — Phase 239 final UI verification attempt

- Done: added a disconnected NTRIP remote-host dialog UI regression test using only a dummy URL. `:app:compileDebugAndroidTestKotlin --no-daemon --max-workers=1 --console=plain` passed (37 tasks, 3 executed/34 up-to-date), and `:app:assembleDebugAndroidTest --no-daemon --max-workers=1 --console=plain` passed (60 tasks, 4 executed/56 up-to-date). The earlier final software gate remains 553 JVM tests, both debug builds and lint with zero errors/27 warnings.
- In progress: run the new UI test and inspect the final dialog on a healthy Android device; changes remain uncommitted/unpushed.
- Broken or risky: ADB still lists no phone. A new disposable 2047 MB emulator passed compatibility checks but stopped before boot because the emulator required 7372.8 MB free and C: had about 5.9 GB. No Android UI test or live caster/Cube correction check ran in this attempt.
- Next: reconnect the USB phone or free enough C: space for the disposable emulator, then run the display-only dialog test. A separate live bench check still needs rotated caster credentials and a secure rover setup.
- Do not touch: the live caster URL/password, Cube settings, motor outputs, mission commands, existing emulator data or unrelated `output/` artifacts.

## 2026-11-26 — Phase 239 Mission Planner-style NTRIP follow-up

- Done: the owner approved a single remote-host URL prompt, an explicit per-session HTTP opt-in for an HTTP-only caster, and optional VRS GGA sharing of fresh Cube GPS position. The app masks and discards the raw URL after the prompt closes, displays a credential-free target, supports bounded HTTP/ICY/chunked caster responses, retains TLS hostname checks for HTTPS, and forwards validated RTCM only as typed TCP MAVLink message 233. The input cap is 256 KiB/min. Stop/retry tokens and a closed-client guard prevent an old worker from reopening a caster or overwriting a newer session. A local loopback caster and synthetic GPS are the only sources used in tests. The final full gate passed: 553 JVM tests, zero failures/errors/skips, both debug APK builds and lint zero errors/27 warnings (`app/build/phase239-url-complete-gate.txt`). See D-239-02 and [Phase 239 follow-up](phase-239-report.md).
- In progress: owner diff review and visual inspection of the new URL prompt. Changes remain uncommitted/unpushed; older untracked `output/` demo artifacts are unrelated.
- Broken or risky: the phone's USB debugging dropped after the first Phase 239 build installed and the TCP screen rendered; the new URL-dialog build has not yet been installed or visually checked. C: has only about 5.3 GB free versus the existing emulator's roughly 7.3 GB startup requirement. The actual caster/bridge internet route, GGA behavior and Cube/GPS acceptance remain unverified. HTTP exposes credentials and optional GGA position to the network path despite the in-app warning. The credential-bearing example shared in chat must not be reused as test data; rotate its password.
- Next: reconnect the phone for a display-only URL-dialog check, then conduct a separately scoped safe live bench test using rotated caster credentials. Confirm caster status, validated RTCM count, Cube-reported GPS fix progression and no movement or motor output.
- Do not touch: Cube parameters, radio/RC wiring, motor outputs, mission upload, movement, the live caster credentials or unrelated `output/` artifacts.

## 2026-11-26 — Phase 239 HTTPS NTRIP over direct TCP

- Done: the owner explicitly approved a TCP-only, HTTPS-only RTCM correction path. The app now validates immutable RTCM3 frames and packs MAVLink 2 `GPS_RTCM_DATA` (233) only; generic TCP send stays blocked. The TCP screen has session-only caster fields, explicit start/stop, sent/rejected counters and Cube-reported GPS fix. The full software gate passed before one final defensive-copy test was added: 545 JVM tests with no failures/errors/skips, both debug builds and lint zero errors/27 warnings. The final six RTCM tests and two TCP transport tests plus debug APK build passed. See [Phase 239](phase-239-report.md).
- In progress: owner diff review, visual UI acceptance and live caster/Cube acceptance. Changes are uncommitted/unpushed. Phase 237/238 were pushed as `998a9b6` in the prior turn; old untracked `output/` demo artifacts remain untouched.
- Broken or risky: two no-wipe AOSP emulator starts hit Android System UI ANRs before Phase 239 app installation; no visual UI test passed. This first stage sends no NTRIP GGA, so mounts requiring a rover position will not work. A phone connected to bridge Wi-Fi without internet may not reach the caster. Sent bytes do not prove Cube acceptance or RTK accuracy. Credentials stay in memory only; TLS caster support and the actual Cube return path remain unverified.
- Next: inspect the RTK UI on a healthy disposable emulator, then review source and records. A later live bench test needs a valid HTTPS caster, RTK-capable GPS and a safe Cube setup; do not command or move the rover during software validation.
- Do not touch: Cube parameters, radio/RC wiring, motor outputs, mission upload, movement or older `output/` artifacts.

## 2026-11-26 — Phase 238 saved-area warning follows the camera

- Done: preserved the selected pack's whole-area fit and refreshed the offline zoom/viewport notice on camera idle/direct fit. The full software gate passed: 539 JVM tests with no failures/errors/skips, both debug APK builds, lint zero errors/27 warnings. The focused selected-area test passed online and offline on a healthy disposable AOSP API 31 emulator; screenshots show the supported opening zoom and the zoom-11 warning. The older framing/deletion test passed offline after its native snapshot capture was changed to an Android on-screen capture. Post-test Android health passed. See [Phase 238](phase-238-report.md) and D-238-01.
- In progress: owner diff review. Phase 238 changes are uncommitted/unpushed; Phase 237's prior dirty test/docs and older untracked `output/` demo files remain preserved.
- Broken or risky: multiple Google APIs emulators failed quiet preflight with System UI ANRs. The older MapLibre native snapshot test crashed twice on the AOSP renderer before its capture step was replaced; the corrected test passed, but this does not prove general renderer reliability. Real-field and phone checks still need actual field coordinates. A large saved area that cannot fit within zoom 12–18 has not been visually exercised.
- Next: review the scoped diff and retain the conservative lower-zoom warning for a selected pack that cannot fit at zoom 12. Test a real field on the operator phone when its coordinates are available.
- Do not touch: operator phone data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands; older untracked `output/` demo files.

## 2026-11-25 — Phase 237 saved-map visual verification

- Done: the owner explicitly approved deleting three exact, unregistered old `app/build` AVD homes; C: recovered enough space for a fresh disposable API 34 emulator. Its quiet preflight passed. The synthetic Maps settings → View saved area path passed and actual Android screen captures show street tiles and blue saved-pack borders both online and with `Active default network: none`. The revised screenshot test built and passed. See [Phase 237](phase-237-report.md); production app code did not change.
- In progress: owner diff review. Phase 237 test and documentation changes are uncommitted/unpushed; older untracked `output/` demo files remain untouched.
- Broken or risky: MapLibre's native snapshot returned black while the actual Android screen rendered correctly, so visual evidence uses screen captures. The selected synthetic view warns that its current zoom is outside the saved 12–18 range; visible cached tiles at that zoom do not prove the whole viewport is saved. The real field and operator phone remain unverified without field coordinates.
- Next: review the scoped test/documentation diff. When actual field coordinates exist, download that area and inspect the exact field and required zooms offline on the operator phone before field reliance.
- Do not touch: operator phone data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands; older untracked `output/` demo files.

## 2026-11-24 — Phase 236 view saved map area

- Done: completed saved packs now have a View saved area action in Maps settings. A dedicated Field map route rechecks the pack ID and fits its bounds without changing the saved basemap preference. Missing or removed packs show one clear unavailable state. The synthetic API 34 emulator tests passed for incomplete-pack exclusion, selected-pack camera framing, expected partial-coverage warning and deletion; Android networking was off during the view test and restored afterward. The standard gate passed (539 JVM tests, zero failures/skips; lint zero errors/27 warnings), followed by a successful final APK rebuild. See [Phase 236](phase-236-report.md) and D-236-01.
- In progress: owner diff review and visual map acceptance. Phase 236 was committed and pushed as `0d6cafbeb971de894e5bec44d9abb10b4e39e790`; older untracked `output/` demo deliverables remain untouched.
- Broken or risky: the emulator repeatedly logged Android System UI ANRs, and native map captures stayed black even with software graphics. Camera and layer assertions passed, but the blue border and tiles were not visually proven in this phase. Native complete status remains a coverage hint, not a tile audit or surveyed field boundary.
- Next: inspect the saved-area map on a healthy emulator or operator device. The real-field phone check also needs actual field coordinates.
- Do not touch: operator phone plans, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-24 — Phase 235 saved map borders

- Done: the Field map displays blue outlines for native-complete saved offline map packs and a ready-pack count. The orange planning outline remains separate. An incomplete synthetic pack was excluded; the final APK was reinstalled on a disposable emulator and its offline test passed with two adjacent pack borders, then one border and the coverage warning after removing a pack. Final screenshots were reviewed. Android networking was disabled during inspection and restored afterward. See [Phase 235](phase-235-report.md) and D-235-01.
- In progress: owner diff review. The final gate passed (539 JVM tests, zero failures/skips; lint zero errors/27 warnings). The owner requested a Phase 235 commit and push after verification; check Git history for its revision.
- Broken or risky: pack bounds and native complete status are only map-availability hints. The actual field coordinates are unavailable, so the operator-phone real-field check remains open.
- Next: review the scoped diff, and later inspect the real field map on the phone when coordinates exist.
- Do not touch: operator phone plans, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-24 — example outline follow-up

- Done: on the disposable emulator, existing UI tests with example coordinates passed outline entry/recovery and outline Save draft/reload. The existing synthetic field-pack test passed separately. A new integrated test saved a four-corner example outline, downloaded its pack through Maps settings and displayed the Field map with MapLibre networking off and no coverage warning; its initial camera/notice timing failure was corrected, the final cleanup-wait rerun passed and the map screenshot was reviewed. The final standard gate passed (539 JVM tests, lint zero errors/27 warnings). See the dated follow-up in [Phase 234](phase-234-report.md).
- In progress: owner diff review. The owner requested a Phase 233/234 commit and push after verification; inspect Git history for the resulting revision.
- Broken or risky: manual emulator entry disconnected before confirming a point, so automated UI tests provide the entry evidence. Example coordinates do not validate the operator's real field, and the new integrated test disabled MapLibre network rather than Android-wide networking.
- Next: review the scoped diff and keep the actual-field phone check open until real coordinates are available.
- Do not touch: operator phone plans, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-24 — Phase 234 adjacent offline packs

- Done: changed the Field-map warning to consider the union of complete saved regions. Six JVM cases passed. The disposable emulator downloaded two synthetic adjacent packs, restarted with Android networking disabled, displayed the jointly covered map without a warning, and displayed `VIEW NOT FULLY SAVED OFFLINE` after one pack was removed. Both screenshots were reviewed; synthetic packs were cleaned up and emulator networking restored. See [Phase 234](phase-234-report.md) and D-234-01.
- In progress: owner diff review. The final standard gate passed with 539 JVM tests and lint zero errors/27 warnings; the scoped diff review found no unexpected dependency, permission, destination or command change. The owner requested a commit and push after verification; older untracked demo output remains untouched.
- Broken or risky: native complete status and region geometry do not audit individual assets or surveyed field boundaries. The owner does not yet have actual field coordinates; real-field phone acceptance remains open.
- Next: owner reviews the Phase 233/234 diff. When actual field coordinates exist, save the outline, download that area and inspect it offline on the phone.
- Do not touch: saved mission data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-24 — Phase 233 follow-up viewport check

- Done: expanded the Field-map warning from camera center to visible viewport containment within one complete saved region. On the disposable emulator with Android airplane mode on and no active network, the saved viewport rendered, an edge-crossing viewport showed `VIEW NOT FULLY SAVED OFFLINE`, and an outside center showed `NOT SAVED OFFLINE` over a blank map. The three screenshots were reviewed, two existing offline-map tests passed, and the post-test Android health check passed. The connected phone was inspected read-only: current Plan had zero outline vertices and local Library had zero saved plans. See the dated follow-up in [Phase 233](phase-233-report.md).
- In progress: owner diff review and real field outline once coordinates become available. The final follow-up gate passed (533 JVM tests, zero failures; lint zero errors and 27 warnings). Phase 233 remains uncommitted/unpushed; older untracked demo output remains untouched.
- Broken or risky: two expanded-test attempts had fixture/notice timing failures before the final pass; the report retains them. A complete saved region is map availability, not a surveyed field or rover safety proof. Multiple adjacent packs may conservatively trigger a viewport warning. The real field/phone offline test is still open because the owner does not yet have field coordinates.
- Next: review the scoped diff; when actual field coordinates become available, save the outline, download that area and inspect it on the phone offline without commanding hardware.
- Do not touch: saved mission data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-24 — Phase 233 Android offline field-map inspection

- Done: the separate Field map now labels a camera center or zoom outside complete saved packs as `NOT SAVED OFFLINE`. A synthetic pack survived app restart and rendered with emulator airplane mode on and no active default network; an unsaved location showed the notice and a blank map. The final screenshots were reviewed. Existing two offline-map regressions and pre/post Android health checks passed. See [Phase 233](phase-233-report.md) and D-233-01.
- In progress: owner diff review. The final JVM/build/lint gate passed (533 JVM tests, zero failures; lint zero errors and 27 warnings). Phase 233 is uncommitted/unpushed; older untracked demo output remains untouched.
- Broken or risky: initial test import and early-camera/screenshot timing failures were corrected and retained in the report. Center-only coverage is not viewport or field verification; real field and phone remain untested.
- Next: review the scoped diff; then verify the actual field area and zooms on the operator phone offline before relying on them.
- Do not touch: saved mission data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-24 — Phase 232 commit correction

- Done: Phases 230–232 were committed and pushed as `fec2cc5` after the owner's separate request. The earlier Phase 232 entry below records its pre-commit handover state; old untracked `output/` deliverables were excluded.

## 2026-11-24 — Phase 232 offline download recovery

- Done: added precise-resource progress, explicit Cancel and Resume, and reload of incomplete MapLibre regions after an app restart. A cancelled pack stays incomplete; a resumed pack is Ready only after MapLibre reports complete. The disposable Phase 209 emulator passed the cancel check, a separate-process interrupt/resume/offline-render sequence, and the Phase 231 offline-map and Maps settings regressions. Screenshots and failures are in [Phase 232](phase-232-report.md) and D-232-01.
- In progress: owner diff review. The final JVM/build/lint gate passed (533 JVM tests, zero failures; lint zero errors and 27 warnings). Phase 230–232 changes are uncommitted/unpushed; older untracked demo outputs remain untouched.
- Broken or risky: the first emulator boot logged a Google Play services ANR, then a no-wipe restart passed the health preflight. An early cancellation fixture completed too fast from cached tiles; an early resume test used Compose `setContent` twice. Both test issues were corrected and the final emulator path passed. Real field, phone-wide airplane mode, and physical rover use remain unverified.
- Next: review the scoped diff; then download the operator's actual field on Wi-Fi and inspect it with phone connectivity off before relying on it.
- Do not touch: saved mission data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-23 — Phase 231 offline field maps

- Done: added a bounded, user-started OpenFreeMap field download to Maps settings, based on the current local outline or route. Saved regions use the pinned MapLibre offline database; the UI distinguishes complete from incomplete and offers confirmed removal. A separate Field map choice displays saved vector tiles with visible attribution. The user explicitly approved OpenFreeMap. See [Phase 231](phase-231-report.md) and D-231-01.
- In progress: owner diff review remains. Phase 230 and Phase 231 changes are uncommitted/unpushed, and older untracked demo outputs remain untouched.
- Broken or risky: earlier AVD startup checks failed, but the Phase 209 AVD later booted without a snapshot and passed two offline-map and two settings tests. Screenshot review caught a blank canvas despite that initial test pass; a stronger check showed downloaded vector geometry. The offline waypoint label used a missing font stack; switching only the field style to the provider's Noto Sans font produced a visible `1` in the emulator screenshot. The USB phone rerun also passed. Real field coverage, phone-wide airplane mode and physical rover use remain unverified.
- Next: review the scoped diff, then have the operator download the actual field on Wi-Fi and check that exact area with phone connectivity off before field reliance.
- Do not touch: saved mission data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-23 — Phase 230 Google map failure recovery

- Done: added a navigation-only `Choose map provider` action for missing Google key, missing Play services and tile timeout. Timeout keeps Retry. The existing Maps settings owns the explicit choice; opening it does not change the saved provider. The synthetic recovery UI, online Google map regression, and full app-shell missing-key navigation passed on the existing Phase 209 disposable AVD with healthy Android gates. The timeout screen was visually reviewed. The app-shell test used a temporary keyless debug build without editing ignored local configuration; the normal keyed build was restored afterward. See [Phase 230](phase-230-report.md) and D-230-01.
- In progress: owner diff review. The restored normal-build Gradle gate passed with 37 executed and 60 up-to-date tasks; JVM XML reports show 533 tests/zero failures and lint zero errors/27 warnings. Phase 230 is uncommitted and unpushed.
- Broken or risky: other AVDs logged System UI or Play services ANRs, and a fresh AVD could not allocate its minimum userdata partition with current C: free space. Those failed preflights remain recorded. No real Google outage or physical device was tested.
- Next: review the scoped diff and Google key restrictions before any distribution.
- Do not touch: operator phone data, Cube/radio parameters, RC work, motor outputs, mission upload or rover commands.

## 2026-11-23 — Phase 229 optional Google Maps

- Done: added Google streets, satellite and hybrid as saved Maps choices beside MapLibre. The Google renderer shows existing fresh vehicle/home data and local route, fence and coverage preview without vehicle commands. A Google API key is supplied only through ignored local build configuration; Cloud restrictions have not been independently verified. The synthetic Google map test and three settings/persistence tests passed on a disposable API 31 emulator with healthy Android gates; a rendered screenshot was reviewed. See [Phase 229](phase-229-report.md) and D-229-01.
- In progress: owner diff review and release signing restriction check. The final build, 533 JVM tests, 4 focused emulator tests, and lint (zero errors, 27 existing warnings) passed. Phase 229 was committed and pushed as `de01a6e` at the user's request.
- Broken or risky: the first Play services renderer run crashed without Google's documented optional legacy HTTP library; it is fixed in the manifest. The first post-fix test had an off-main-thread assertion; the corrected test passed. Google map loading depends on network, billing, Android key restrictions and Play services. Release signing restrictions and physical-device map behavior remain unverified.
- Next: review the scoped diff and key handling, then have the owner verify release certificate restrictions before distributing a Google-enabled APK.
- Do not touch: Cube/radio parameters, RC work, motor outputs, mission upload, operator phone data or rover commands.

## 2026-11-23 — Phase 228 portrait waypoint jump

- Done: verified invalid and valid numbered waypoint jumps with a synthetic local route at 2× portrait and normal text. A visual check found the highlighted target card clipped at 2×; moving the large-text header into the scrollable editor made the complete card visible. The 2× Files import/save, outline jump and short-landscape Files regressions passed after the Files test scrolled back to the relocated Save action. Both jump screenshots were reviewed. Build, 533 JVM tests and lint passed. See [Phase 228](phase-228-report.md) and D-228-01.
- In progress: owner diff review remains a release gate. The user separately requested a Phase 228 commit and push on 2026-11-23; check Git history for its result.
- Broken or risky: the initial partial-card screenshot, one Android-health-rejected run and the first Files test timeout remain recorded. Other layouts, languages, assistive services and physical mission behavior are unverified.
- Next: review the scoped diff and targeted evidence, then decide on commit/push separately. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-23 — Phase 227 portrait follow-up

- Done: closed the 2× portrait outline-test gap. The test now scrolls the lazy Route control and horizontal Review tab into view, verifies their visible/selected state, and uses keyboard Done for the vertex jump only at enlarged text while preserving the Go-button tap at normal text. Both full outline flows, the short-landscape jump, and real Files picker passed with healthy Android gates. Screenshots show vertices 4 and 2 highlighted. The test APK build and lint passed; JVM results were up to date at 533 passing tests. No app code or hardware behavior changed in this follow-up. See [Phase 227](phase-227-report.md) and D-227-01.
- In progress: owner diff review remains a release gate. The user requested a scoped Phase 227 commit and push on 2026-11-23; check Git history for the result.
- Broken or risky: two earlier 2× portrait assertions failed and one test attempt stalled with the keyboard open; all remain recorded. Other viewport sizes, languages and physical mission behavior remain unverified.
- Next: verify the requested Phase 227 commit and push, then review the diff and targeted emulator evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 227 route jumps with Files open

- Done: made waypoint and field-outline vertex jump controls and the tab strip independently scrollable in short landscape at 2× text. The focused jumps test and existing real Files picker test passed on the disposable API 31 emulator with healthy Android gates. The ordinary-layout outline test passed at normal text. Screenshots show the selected targets above the safety banner. Build succeeded; 533 JVM tests passed; lint had zero errors and 27 warnings. See [Phase 227](phase-227-report.md) and D-227-01.
- In progress: owner diff review remains a release gate; Phase 227 changes are uncommitted and unpushed.
- Broken or risky: the initial short-layout failures and an older outline test timeout at 2× portrait are recorded. Other sizes, languages and physical mission behavior remain unverified.
- Next: review the scoped diff and targeted evidence, then decide on commit/push separately. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 226 short-landscape Files panel

- Done: moved the route header into the scrollable editor only for a short landscape window at 2× text, and separated the Files actions and GPX note into reachable rows. A follow-up test confirmed all seven actions are visible and enabled; real DocumentsUI GeoJSON/GPX export, cancellation, import preview, replacement and explicit save passed on the disposable API 31 emulator at 2× and normal text; portrait 2× passed. Build succeeded, 533 JVM tests passed, lint zero errors / 27 warnings. See [Phase 226](phase-226-report.md) and D-226-01.
- In progress: owner diff review remains a release gate. Earlier APK/demo outputs remain separate untracked deliverables; check Git history for Phase 226 commit status.
- Broken or risky: initial layout and test failures, one DocumentsUI keyboard cancellation failure, and emulator startup ANRs are retained in the report. Clean retries passed. Other sizes, languages and physical mission behavior remain unverified.
- Next: review the Phase 226 diff and targeted evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 225 landscape import preview

- Done: found that a narrow landscape import dialog at 2× text had no visible detail area. Widened only the landscape AlertDialog, and added a test that rotates the preview after selecting a file through real DocumentsUI. GeoJSON/GPX passed at 2× and normal text in a 640 × 320 dp landscape viewport; portrait 2× also passed. All three focused runs had healthy Android gates. Build succeeded; 533 JVM tests passed; lint zero errors / 27 warnings. See [Phase 225](phase-225-report.md) and D-225-01.
- In progress: owner diff review remains a release gate. Earlier APK/demo outputs remain separate untracked deliverables; check Git history for the Phase 225 commit status.
- Broken or risky: the first passing run was actually portrait and is not landscape evidence. Full Files-panel usability in the short landscape window was not verified; the targeted preview test deliberately uses the real picker in portrait and rotates the open preview. Other languages, devices and physical mission behavior remain unverified.
- Next: review the Phase 225 diff and focused evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 224 small-screen import preview

- Done: reproduced clipped GeoJSON/GPX import details on a disposable 320 × 640 dp API 31 emulator at 2× text. Made the preview details scrollable while keeping both actions available. The real picker test passed at 2× and normal text after the fix, with healthy Android gates and visual screenshots. Build succeeded; 533 JVM tests passed; lint zero errors / 27 warnings. See [Phase 224](phase-224-report.md) and D-224-01.
- In progress: owner diff review remains a release gate. Earlier APK/demo outputs remain separate untracked deliverables; check Git history for the Phase 224 commit status.
- Broken or risky: one synthetic route, screen size and language do not cover every accessibility setting or physical mission behavior. The first revised test had an ambiguous name selector; its failure and correction are recorded.
- Next: review the Phase 224 diff and focused evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 223 2× import preview checked and clipped copy fixed

- Done: installed the user-approved Android 31 image and current SDK tools, recovered a genuine API 31 disposable emulator, and fixed a test-only DocumentsUI Back injection failure. The 2× GeoJSON preview exposed clipped saved-route text; shortened that notice. The focused picker test passed at 2× and normal text, and all four screenshots show complete preview content and actions. Build succeeded; 533 JVM tests passed; lint zero errors / 27 warnings. Earlier Android 34 startup failures remain recorded. See [Phase 223](phase-223-report.md) and D-223-01.
- In progress: owner diff review remains a release gate. Prior APK/demo outputs remain separate untracked deliverables; check Git history for the Phase 222/223 commit status.
- Broken or risky: this is one screen size, language and synthetic route; other accessibility settings and physical operation remain unverified. The failed Android 34 AVDs were not used as acceptance evidence.
- Next: review the small Phase 223 diff and evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 222 enlarged-text route import previews

- Done: on a disposable API 31 emulator at 1.5× Android text, the existing real-picker GeoJSON/GPX test passed `OK (1 test)` with a healthy post-run gate. Both screenshots show complete outline messages and reachable Cancel/Replace actions; no app code change was needed. The emulator font setting was restored. See [Phase 222](phase-222-report.md) and D-222-01.
- In progress: owner diff review remains a release gate. Phase 222 records are uncommitted; the earlier APK and demo outputs remain separate untracked deliverables.
- Broken or risky: 2× text, other screens, translations, assistive technologies and physical navigation are unverified.
- Next: review the Phase 222 evidence and record diff before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 221 import preview outline status

- Done: import confirmation now shows `Field outline: N vertices` for GeoJSON outlines or `No field outline` for routes without one. The existing disposable-emulator DocumentsUI test passed for both formats, including save behavior and restoration. Visually reviewed both small-screen dialog screenshots. Fresh build succeeded; 533 unit tests passed; lint zero errors / 27 warnings. See [Phase 221](phase-221-report.md) and D-221-01.
- In progress: owner diff review is still a release gate. Phase 221 was committed and pushed as `0bd278f`; the earlier APK and demo outputs remain separate untracked deliverables.
- Broken or risky: one emulator size and synthetic routes do not prove accessibility scaling, arbitrary providers, field accuracy or physical operation.
- Next: review the Phase 221 diff and focused evidence before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 220 oversized route file rejection

- Done: a disposable-emulator DocumentsUI test rejects 256,001-character GeoJSON and GPX files at the shared 256,000-character reader limit, shows the size error, opens no preview, and preserves saved and unsaved route state. The focused test passed `OK (1 test)` with a healthy post-run gate. Build passed; 533 JVM tests were up-to-date, lint zero errors / 27 warnings. No production code changed. See [Phase 220](phase-220-report.md) and D-220-01.
- In progress: owner diff review remains a release gate. The user requested separate Phase 219 and 220 commits; the requested debug APK and demo media under `output/` remain separate untracked deliverables.
- Broken or risky: API 31 and API 34 disposable emulators logged startup ANRs and System UI dialogs before a later clean API 31 launch passed. Synthetic file rejection does not establish arbitrary provider behavior or physical navigation accuracy.
- Next: review the Phase 219 and 220 diffs/evidence before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 219 maximum accepted GeoJSON route

- Done: a disposable-emulator DocumentsUI test imported and explicitly saved 250 ordered waypoints with a closed 64-vertex field outline. It verified the visible preview, unchanged saved draft before Save, and exact stored coordinates. The focused test passed `OK (1 test)` with a healthy post-run gate. Build passed; 533 JVM tests were up-to-date, lint zero errors / 27 warnings. No production code changed. See [Phase 219](phase-219-report.md) and D-219-01.
- In progress: owner diff review remains a release gate. Phase 219 was committed as `bdd2bcd` after the user's request. Earlier demo media and the requested debug APK under `output/` remain separate untracked deliverables.
- Broken or risky: a synthetic boundary-sized import on one emulator does not establish performance across phones, field navigation accuracy or mission execution.
- Next: review the Phase 219 test and evidence before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 218 over-limit GeoJSON imports

- Done: a disposable-emulator DocumentsUI test rejects a 251-waypoint GeoJSON route and a 65-vertex field outline, verifies visible errors and no replacement preview, and preserves both saved and unsaved route state. The focused test passed `OK (1 test)` with a healthy post-run gate. Build passed; 533 JVM tests were up-to-date, lint zero errors / 27 warnings. No production code changed. See [Phase 218](phase-218-report.md) and D-218-01.
- In progress: owner diff review remains a release gate. Phase 218 changes are uncommitted pending a specific request. Earlier demo media under `output/` remain separate untracked deliverables.
- Broken or risky: the first emulator health window caught a Google Play services ANR before a later clean preflight. Synthetic files do not establish every third-party input's handling or physical navigation accuracy.
- Next: review the Phase 218 test and evidence before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 217 rejected GPX imports

- Done: a disposable-emulator DocumentsUI test rejects an invalid GPX coordinate and a 251-point GPX route, verifies visible errors and no replacement preview, and preserves both saved and unsaved route state. The focused test passed `OK (1 test)` with a healthy Android post-run gate. Build passed; 533 JVM tests were up-to-date, lint zero errors / 27 warnings. No production code changed. See [Phase 217](phase-217-report.md) and D-217-01.
- In progress: owner diff review remains a release gate. Phase 217 changes are uncommitted pending a specific request. Earlier demo media under `output/` remain separate untracked deliverables.
- Broken or risky: initial emulator startup showed a System UI ANR, and the restarted emulator logged one Google Play services ANR before a later clean preflight. Synthetic rejection does not establish every third-party GPX's handling or physical navigation accuracy.
- Next: review the Phase 217 test and evidence before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 216 exact GPX route exchange

- Done: existing GPX codec and DocumentsUI tests now check exact high-precision route coordinates and a visible notice that GPX omits the field outline. Both focused API 31 emulator tests passed `OK (1 test)` with healthy post-run gates. The build passed; the 533-test JVM result was up-to-date, and lint reports zero errors / 27 warnings. No production code changed. See [Phase 216](phase-216-report.md) and D-216-01.
- In progress: owner diff review remains a release gate. Earlier demo media under `output/` remain separate untracked deliverables. Phase 216 is uncommitted pending a specific request.
- Broken or risky: the emulator logged two startup ANRs before a clean no-wipe restart and quiet preflight. Exact file values and the emulator picker do not prove physical field accuracy or mission execution.
- Next: review the Phase 216 diff and evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 215 exact GeoJSON coordinate exchange

- Done: a focused codec check and the real DocumentsUI export/import workflow now use high-precision route and outline coordinates with exact comparisons. Both fresh API 31 emulator checks passed `OK (1 test)` with healthy Android. The software build gate passed in 2m 18s; 10 tasks executed and 87 were up-to-date, including the existing 533-test JVM result. Lint XML reports zero errors / 27 warnings. No production code changed. See [Phase 215](phase-215-report.md) and D-215-01.
- In progress: owner diff review remains a release gate. The earlier 2026-11-21 demo media under `output/` remain separate untracked deliverables.
- Broken or risky: exact local file preservation does not prove physical field accuracy, mission upload or rover behavior. The picker test uses synthetic data, an emulator Downloads provider and the configured map provider.
- Next: review the Phase 215 diff and evidence before any release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-21 — Phase 214 saved route precision round trip

- Done: a real-activity Android test now verifies a precise waypoint through UI edit, explicit local save, app reopen and no-change edit, with exact stored values and emulator draft restoration. Full software gate passed: 533 JVM tests in 84 suites, both debug APKs, lint zero errors / 27 warnings. The focused API 31 emulator test passed `OK (1 test)` with a healthy post-run gate. See [Phase 214](phase-214-report.md) and D-214-01.
- In progress: owner diff review remains a release gate. The 2026-11-21 demo media under `output/` are separate untracked user deliverables.
- Broken or risky: API 34 startup logged Google Play services and System UI ANRs; API 31 initially logged a Google Play services ANR before a later quiet preflight passed. These failures are retained. Physical field accuracy, mission upload and rover behavior remain unverified.
- Next: review the Phase 214 diff/evidence before release. Keep RC work paused.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-20 — Phase 213 precise route waypoint edit

- Done: existing route waypoints now prefill edit fields with round-trip decimal values, preventing a no-edit Apply from dispatching seven-decimal-rounded coordinates. Typed Add and map-based Add keep their previous behavior. The full software gate passed: 533 JVM tests in 84 suites, debug app/test APKs and lint with zero errors / 27 warnings. The disposable API 34 emulator passed focused precise Edit, typed Add and map-based Add workflow checks (`OK (1 test)` each), 2×-font screenshot review and all three Android health gates. See [Phase 213](phase-213-report.md) and D-213-01.
- In progress: owner diff review remains a release gate; source changes are uncommitted until requested.
- Broken or risky: the precise no-edit check dispatches a synthetic local action, while the separate map workflow verifies real local save behavior; a high-precision saved-route no-edit round trip was not tested. Extreme-value exponent fallback, physical route accuracy and rover safety remain unverified.
- Next: review the Phase 213 diff and evidence before any release. Keep RC work paused; commit/push only on request.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-20 — Phase 212 plain decimal outline edit values

- Done: stored outline coordinates that would display in scientific notation now use plain decimal text when it fits the existing 32-character input bound; ordinary values and signed zero keep their canonical form. A no-edit Apply preserves the exact tested Double values. The full software gate passed: 533 JVM tests in 84 suites, both debug APK builds and lint with zero errors / 27 warnings. The disposable API 34 emulator passed focused outline round-trip and route Add tests (`OK (1 test)` each), visual 2×-font inspection and both Android health gates. See [Phase 212](phase-212-report.md) and D-212-01.
- In progress: owner diff review remains a release gate; source changes are uncommitted until requested.
- Broken or risky: exceptionally tiny coordinates whose plain form would exceed 32 characters still show exponent notation to avoid truncation; that fallback was not directly emulator-tested. Physical spoken accessibility, saved-draft recovery, field accuracy and rover behavior remain unverified.
- Next: review the scoped Phase 212 diff and evidence before any release. Keep RC work paused; commit/push only on request.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-20 — Phase 211 outline coordinate dialog title

- Done: Add outline coordinate now opens a dialog titled `Add outline vertex`; Edit outline remains `Edit outline vertex`, and route Add remains `Add waypoint`. The shared coordinate validation and local action callbacks are unchanged. The full software build gate passed: 533 JVM tests in 84 suites, debug app/test APKs and lint with zero errors / 27 warnings. A disposable API 34 emulator passed the focused outline and independent route Add tests (`OK (1 test)` each). At the operator's request, the restored combined outline-to-route test also passed `OK (1 test)` after correctly scrolling the horizontally offscreen Route tab and the route Add control into view; its 2×-font route-dialog screenshot and Android health gate passed. See [Phase 211 follow-up](phase-211-report.md#2026-11-20-follow-up--combined-test-rerun) and D-211-01.
- In progress: owner diff review remains a release gate; source changes are uncommitted until requested.
- Broken or risky: four earlier combined-test attempts failed on test navigation at enlarged text; their evidence and healthy Android gates are retained in the phase report. The final combined test passed. Physical spoken TalkBack, saved-draft recovery and field/rover behavior are unverified.
- Next: review the scoped Phase 211 diff and evidence before any release. Keep RC work paused; commit/push only on request.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-20 — Phase 210 accessible outline removal

- Done: each field-outline Remove action now announces its numbered vertex and opens a draft-bound local confirmation; cancel and changed/non-editable drafts cannot dispatch removal. Full software gate passed: 533 JVM tests in 84 suites, both debug APK builds, lint zero errors / 27 warnings. A fresh disposable API 34 emulator passed the focused native accessibility/confirmation test and affected real-activity coverage recovery test (`OK (1 test)` each), 2x-font screenshot review and both post-run Android health gates. See [Phase 210](phase-210-report.md) and D-210-01.
- In progress: owner diff review remains a release gate; source changes are uncommitted until requested.
- Broken or risky: the existing AVD showed an Android System UI ANR, and the new AVD showed Google service ANRs during first boot before a quiet preflight passed; those failures are preserved. Spoken TalkBack/Switch Access on a physical phone, actual field coverage and saved-route recovery remain unverified.
- Next: review the scoped Phase 210 diff and evidence before any release. Keep RC work paused; commit/push only on request.
- Do not touch: Cube/radio parameters, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-20 — Phase 209 waypoint row accessibility

- Done: approved software-only route row update gives Edit, Up, Down and Remove buttons contextual numbered accessibility names. Full production-code gate passed: 533 JVM tests in 84 suites, both debug APK builds, lint zero errors / 27 warnings. A fresh disposable API 34 emulator passed final focused route/native accessibility-tree and Add keyboard tests (`OK (1 test)` each), 2x-font screenshot review and both post-run Android health gates with zero new crash/ANR events. See [Phase 209](phase-209-report.md) and D-209-01.
- In progress: owner diff review remains a release gate.
- Broken or risky: the original AVD had Android System UI crashes/ANRs; the fresh AVD's first test pass coincided with Google Play services ANRs before settling, all retained in the phase report. Spoken TalkBack/Switch Access on a physical device remains unverified. The Phase 208 diagnosis is documented separately; RC work is paused.
- Next: keep RC work paused and review the Phase 209 diff and evidence before any release.
- Do not touch: paused RC diagnosis, Cube/radio settings, motor outputs, mission upload, saved operator phone data or rover commands.

## 2026-11-20 — Phase 208 RC2/RC3 option and calibration readback

- Done: connected Mission Planner screenshots show `RC2_OPTION=0`, `RC3_OPTION=0`; each has min/trim/max 1100/1500/1900 µs and `REVERSED=0`. The labelled forward stick produced RC2 1051 µs, below its displayed min. See [Phase 208](phase-208-report.md).
- Broken or risky: RC2/RC3 options do not explain why configured throttle points to RC3 while the reported stick moves RC2. Forward is the low side of RC2 in the observed capture, and output direction, calibration and failsafe are unverified. A one-parameter RCMAP change could conflict with current `RCMAP_PITCH=2`.
- Next: with outputs isolated, check throttle return/opposite movement on RC2, then review a complete non-conflicting input mapping, transmitter direction/calibration and current failsafe/mode settings before any separately approved write. Commit/push only on request.
- Do not touch: parameter writes, radio calibration, arming, motor outputs or rover commands in this read-only phase.

## 2026-11-20 — Phase 208 labelled steering/throttle input check

- Done: direct connected Cube Radio Calibration screenshots show centred RC1–RC8 at 1501 µs; steering-left changed RC1 to 1051 µs while RC2/RC3 stayed centred; throttle-forward changed RC2 to 1051 µs while RC1/RC3 stayed centred. Current `RCMAP_ROLL=1` matches the reported steering axis, while `RCMAP_THROTTLE=3` differs from the reported throttle axis. See [Phase 208](phase-208-report.md).
- Broken or risky: inputs are observed, not rover outputs or safe movement. Relevant `RC2_OPTION`/`RC3_OPTION`, full throttle range, return to centre and failsafe remain unverified. Do not change RCMAP solely from the captures.
- Next: read those option values and confirm isolated throttle return/full-range channel behavior before reviewing any configuration proposal. Commit/push only on request.
- Do not touch: calibration, parameter writes, radio configuration, motor outputs or rover commands during diagnosis.

## 2026-11-20 — Phase 208 direct Cube RC input screenshots

- Done: three connected Mission Planner Radio Calibration captures show RC1 at 1926 µs in one, RC2 at 1951 µs with RC4 at 1273 µs in another, and RC5/RC8 at 1951 µs in a third. RC3 is 1501 µs in all three. See [Phase 208](phase-208-report.md).
- Broken or risky: the captures do not identify which physical stick/switch was moved at each instant. RC1 can change in the direct Cube view, so the earlier phone-only no-RC1 observation is not universal. `RCx_OPTION` and the actual control mapping remain unresolved.
- Next: correlate each capture with the operator's movement, or repeat one axis at a time with labelled observations; read relevant `RCx_OPTION` before considering a parameter change. Keep outputs isolated. Commit/push only on request.
- Do not touch: calibration, parameter writes, radio configuration, wiring or rover commands during the read-only check.

## 2026-11-20 — Phase 208 current RCMAP readback received

- Done: operator-supplied connected Mission Planner screenshot reports CubeOrangePlus / ArduRover V4.7.2 with current displayed `RCMAP_ROLL=1`, `RCMAP_PITCH=2`, `RCMAP_THROTTLE=3`, `RCMAP_YAW=4`. It agrees with the older file for roll/throttle. See the dated [Phase 208 follow-up](phase-208-report.md).
- Broken or risky: the screenshot shows configured channel selection, not a live physical stick-to-channel test. The separate Mama GCS steering sweep showed no RC1 change and variation on multiple other channels. `RCx_OPTION`, T12 mixing and actual Cube response remain unverified. Do not change RCMAP by guessing.
- Next: on the secured, output-isolated setup, inspect Mission Planner Radio Calibration bars one axis at a time plus relevant `RCx_OPTION` values. Compare those channel movements with RCMAP before considering any parameter change. Commit/push only on request.
- Do not touch: parameter writes, radio configuration, wiring, motor outputs or rover commands during this read-only diagnosis.

## 2026-11-20 — Phase 208 RC mapping check incomplete

- Done: a read-only live T12_485 Classic RC activity observation on 19 November recorded RC3, RC6, RC7 and RC8 variation during an operator-reported steering sweep; RC1 and RC2 stayed constant in that observation. No parameter or vehicle command was sent. See [Phase 208](phase-208-report.md).
- Broken or risky: multiple channels varied, so Phase 207's RC8 snapshot is not a unique steering assignment. The older `RCMAP_ROLL=1` and `RCMAP_THROTTLE=3` file values have not been confirmed on the current Cube. The requested live Mission Planner readback was not supplied before interruption; phone and Cube/Mission Planner were unavailable on 20 November.
- Next: with outputs isolated, read the connected Cube's current `RCMAP_` and relevant `RCx_OPTION` values, then repeat one-control-at-a-time RC observation. Do not change parameters or infer rover readiness. Commit/push only on request.
- Do not touch: Cube/radio settings, wiring, motor outputs, vehicle commands or saved operator data.

## 2026-11-19 — Phase 207 RC/PWM display timing and stick observation

- Done: RC/PWM samples arriving between 500-ms screen ticks now use a current elapsed-time reading, so a fresh packet is not briefly hidden as a future timestamp. The future-time and five-second freshness guards remain. See [Phase 207](phase-207-report.md) and D-207-01.
- Verification: 13 focused emulator RC/activity UI tests passed, including the new paused-ticker test; the full gate passed 533 JVM tests in 84 suites, debug app/test APK builds and lint with zero errors / 27 warnings. A data-preserving phone update showed 16 fresh channels over T12_485 Classic. With operator-confirmed disconnected outputs and secured rover, steering-left hold changed RC8 to 1951 µs and centre returned it to 1501 µs; throttle-forward hold changed RC2 to 1051 µs and centre returned it to 1501 µs. See the phase report for limits and local screenshots.
- Broken or risky: these are Cube-reported channel values, not proof of vehicle control mapping or actuator safety. The older accepted file's `RCMAP_ROLL=1` and `RCMAP_THROTTLE=3` differ from the observed movement channels; present Cube parameters and T12 mapping have not been read back. Source identity, physical output and failsafe remain unverified.
- Next: read the current Cube RC mapping/calibration and T12 channel assignment before naming controls; keep outputs isolated. Review the diff before release. Commit/push only on request.
- Do not touch: Cube/radio parameters, physical wiring, motor outputs, vehicle commands, missions or operator saved data for this display fix.

## 2026-11-19 — Phase 206 decoder observation

- Done: Link & messages has an explicit 30-second, receive-only counter observation for one session. It freezes accepted selected-autopilot and inside/outside CRC-candidate changes on completion, or an incomplete reason if the session changes or counters/clock become inconsistent. See [Phase 206](phase-206-report.md) and D-206-01.
- Verification: four focused JVM tests passed; the full gate passed 533 JVM tests in 84 suites, both debug APK builds and lint with zero errors / 27 warnings. The synthetic disposable-emulator UI test passed twice (`OK (1 test)` each), and its screenshot was inspected. The dated live phone follow-up completed one Classic observation in 30,072 ms with 232 accepted selected-autopilot messages, 70 inside-rescan CRC candidates and 0 outside; a fresh heartbeat was visible afterward. See [Phase 206](phase-206-report.md).
- Broken or risky: this is volatile UI evidence, and completion can lag the 30-second target. Counter changes from untrusted input cannot prove packet loss, physical corruption, Cube identity or rover safety. One short live window does not establish sustained reliability or RC/SBUS behavior.
- Next: review the diff before release. If the operator wants longer reliability evidence, run a separately scoped receive-only observation without changing hardware. Commit/push only on request.
- Do not touch: operator phone data, Cube/radio parameters, rover commands, mission upload or release deployment for this phase.

## 2026-11-19 — Phase 205 explicit parser-context report

- Done: the existing frozen, explicitly saved telemetry report now includes total checksum failures, inside/outside rescan candidate counts and pending incomplete bytes, labeled at capture for active sessions or before close for historical sessions. It explains that these counts are parser evidence, not physical corruption or packet loss. Preview, size limit and save flow are unchanged. See [Phase 205](phase-205-report.md) and D-205-01.
- Verification: focused report JVM tests passed; the full gate passed 529 JVM tests in 83 suites, both debug APK builds and lint with zero errors / 27 warnings. After an emulator System UI ANR blocked its preflight, a data-preserving USB-phone update and final synthetic preview test passed (`OK (1 test)`); the split-counter screenshot and separate limitation/pending-byte capture were visually inspected. An intermediate third-screenshot attempt stalled and was interrupted; the bounded final test passed.
- Broken or risky: saved reports are historical snapshots and can be shared manually. Parser counts are influenced by untrusted bytes and cannot identify a failed hop or prove source identity, link quality or rover safety. The emulator visual run remains blocked by the recorded Android environment ANR; the phone visual run passed.
- Next: review the Phase 205 diff before release. A later real-session report can be compared with the live panel without changing hardware; no physical acceptance is claimed. Commit/push only on request.
- Do not touch: operator routes/settings, Cube/radio parameters, rover commands, mission upload or release deployment for this report-only phase.

## 2026-11-19 — Phase 204 parser candidate diagnostics

- Done: Link & messages now separates invalid-CRC candidates that start inside a previously rejected parser rescan span from other CRC candidates and shows the current incomplete-candidate byte count. Existing unsupported candidate and total counters remain. CRC validation, source selection, heartbeat and commands are unchanged. See [Phase 204](phase-204-report.md) and D-204-01.
- Verification: focused parser/accumulator/panel JVM tests passed; the full gate passed 528 JVM tests in 83 suites, both debug APK builds and lint with 0 errors / 27 warnings. The disposable AVDs hit Android System UI ANRs before instrumentation. A subsequent data-preserving USB-phone update allowed the focused synthetic UI test to pass (`OK (1 test)`), and its screenshot was inspected. In a read-only live Classic T12_485 session, 24-second snapshots showed accepted messages 935 → 1,115, checksum candidates 252 → 286, inside-rescan 250 → 283 and outside-rescan 2 → 3. See the dated follow-up in [Phase 204](phase-204-report.md).
- Broken or risky: overlap is only parser provenance, not proof of false packets or a physical cause; outside-span CRC failures can also be false starts. Pending bytes are transient. The live sample had a recent heartbeat and valid MAVLink 2 but does not establish long-term reliability or physical safety. The Cube reported `PreArm: Hardware safety switch`.
- Next: review the Phase 204 diff before release. Investigate any recurring natural link gap in a separately scoped, receive-only session; keep checksum classification and physical diagnosis separate. A healthy disposable-emulator visual run remains optional environment coverage. Commit/push only on request.
- Do not touch: operator phone data, Cube/radio parameters, rover commands, mission upload or release deployment for this phase.

## 2026-11-19 — Phase 203 bounded telemetry processing

- Done: production MAVLink receive and timeout work now runs on a serialized background dispatcher while retaining the caller's cancellation Job. `stop()` joins the receiver; heartbeat/timeout StateFlow updates are atomic. Existing finite transport buffers and read-only command boundaries remain. A local TCP overflow test verifies an explicit link error instead of silent chunk loss. See [Phase 203](phase-203-report.md) and D-203-01.
- Verification: final full gate passed 523 JVM tests in 83 suites, both debug APK builds and lint (0 errors / 27 warnings). After two preserved Google Play services startup ANR preflight failures, a no-wipe emulator boot allowed a 90-second settling interval, passed the 30-second health preflight, and passed four offline Classic MAVLink UI tests plus post-test Android health. Evidence locations and the earlier test-clock correction are in the phase report.
- Broken or risky: bounded queues can still overload and disconnect; the UI tests used synthetic frames, not a live Cube. TCP telemetry remains unencrypted and unauthenticated. A non-suspending `close()` cancels in-flight work but does not join it; the receive loop checks cancellation between results. No physical reliability or source identity was established.
- Next: review the Phase 203 diff; repeat read-only live receive timing when hardware is available. Plan bridge authentication and MAVLink identity separately before trusting telemetry for physical decisions. Commit/push only on request.
- Do not touch: operator phone data, Cube/radio parameters, rover commands, mission upload or release deployment for this phase.

## 2026-11-19 — Phase 202 telemetry report timeline

- Done: Prepare telemetry report now includes the current or last closed TCP session's bounded socket/heartbeat events, newest first, with elapsed ages frozen at capture. The report and on-screen card use one event projection; missing or mismatched TCP timing is labeled unavailable. Preview and explicit file-picker save remain unchanged. See [Phase 202](phase-202-report.md) and D-202-01.
- Verification: 521 JVM tests in 82 suites passed with zero failures/errors/skips, both debug APKs built, lint reported zero errors / 27 warnings. The final three-test report UI suite and Android health gate passed on a healthy disposable emulator; a scrolled synthetic preview screenshot was inspected. An earlier screenshot cut off event rows, so the visual test was revised and rerun.
- Broken or risky: a saved report is historical; bounded status observations can miss rapid changes and cannot prove continuous socket availability or identify the physical fault. No live Cube gap or operator-phone test occurred in this phase.
- Next: review the Phase 202 diff; when a natural live gap occurs, prepare a report immediately and compare same-session event ages with heartbeat/position evidence. Keep physical acceptance separate. Commit/push only on request.
- Do not touch: saved routes/settings, Cube/radio parameters, mission upload or rover commands for this report-only phase.

## 2026-11-19 — Phase 201 TCP/heartbeat timeline

- Done: Analyze telemetry → Link & messages now places up to eight observed TCP status transitions in elapsed-time order with the existing selected-autopilot heartbeat threshold and recovery events. TCP status history resets on a new connect attempt, stores no endpoint or error text, and does not change the five-second link rule. See [Phase 201](phase-201-report.md) and D-201-01.
- Verification: after the final clock-refresh correction, the full gate passed 517 JVM tests in 82 suites with zero failures/errors/skips, both debug APK builds, and lint with zero errors / 27 warnings. Five synthetic UI tests, including the actual Diagnostics screen update, passed on a healthy disposable emulator with no new crash/ANR during acceptance; the timeline screenshot was inspected. Earlier software-GPU emulator starts failed health checks and are recorded in the phase report.
- Broken or risky: no live Cube gap was measured in this phase. Rapid socket changes may be missed by state collection; a bounded timeline cannot prove continuous availability or locate the physical fault. The operator phone was unavailable.
- Next: during a natural live gap, compare the ordered TCP events with the selected heartbeat and position evidence in one session. Keep source/authentication and physical-safety conclusions separate. Review the diff before release; commit/push only on request.
- Do not touch: saved routes/settings, Cube/radio parameters, mission upload or rover commands for this diagnostic UI phase.

## 2026-11-18 — Phase 200 heartbeat-gap evidence

- Done: Link & messages now shows whether selected position and bytes were received after five seconds of a current heartbeat gap, and retains the latest three completed gaps with elapsed start/recovery/duration and receipt evidence. The record is volatile and excludes the recovery chunk. See [Phase 200](phase-200-report.md) and D-200-01.
- Verification: 510 JVM tests in 80 suites passed with zero failures/errors/skips; debug app/test APK builds passed; lint reported zero errors and 27 warnings. Three synthetic heartbeat UI tests passed twice on the USB phone; the final completed-gap screenshot was inspected. No live Cube gap was measured in this phase.
- Broken or risky: the earlier live heartbeat interruption while selected position continued remains unexplained. Receipt evidence is unauthenticated and cannot identify the failed hop or establish safety. A missing observation does not prove no data was sent.
- Next: observe a natural live gap with the new rows and TCP socket/message evidence in one session; investigate the source without changing the timeout or making vehicle commands. Review the diff before release. Commit/push only on request.
- Do not touch: saved phone data, Cube/radio parameters, mission upload or rover commands for this diagnostic work.

## 2026-11-18 — Phase 199 speed receive evidence

- Done: Analyze telemetry's detailed speed card now shows selected-autopilot heartbeat and `GLOBAL_POSITION_INT` speed receipt ages assessed at the same elapsed instant as speed availability. It names missing, invalid and stale receipts, including both sources when both expire. The compact Operate card and five-second speed gate stay unchanged. See [Phase 199](phase-199-report.md) and D-199-01.
- Verification: final debug app/test APKs and 508 JVM tests in 80 suites passed with zero failures/errors/skips; lint reported zero errors and 27 warnings. The final five-test speed UI suite passed on the USB phone, and fresh/stale/degraded synthetic images were inspected. A first intermediate five-test phone run had one timer test lose its Compose hierarchy; that test and the full suite passed on rerun. A live intermediate build showed heartbeat age exceeding 40 seconds while speed-position receipts remained under a second and the app showed Link lost. The final label correction was checked synthetically, not with a repeated live gap.
- Broken or risky: the observed link repeatedly changed between Connected and Link lost; the source of the missing selected-autopilot heartbeat is unresolved. Recent position receipts while degraded do not authenticate the Cube or make speed safe to display. No rover command or parameter change was made.
- Next: diagnose why selected-autopilot heartbeats stop while `GLOBAL_POSITION_INT` continues, using same-session message observations and transport counters. Keep this as a separate read-only task; do not infer a radio/cable cause from the UI alone. Review the Phase 199 diff before release. Commit/push only on request.
- Do not touch: operator saved data, Cube/radio parameters, mission upload or rover commands for this diagnostic UI phase.

## 2026-11-18 — Speed card receive-clock alignment

- Done: the read-only rover speed card now checks the selected `GLOBAL_POSITION_INT` speed and selected-autopilot heartbeat with elapsed receive timestamps. It retains the independent five-second limits, connection/invalid-value gates and existing source. See [speed flicker report](phase-198-report.md) and D-198-01.
- Verification: on the USB phone before the change, `Connected` coexisted with alternating `0.00 km/h` and `Heartbeat missing or older than 5 seconds`; the elapsed heartbeat card separately showed ages around 80–716 ms and zero completed gaps over five seconds during a 40-second observation. After the change, 506 JVM tests in 80 suites, both debug APK builds, lint (0 errors / 27 warnings), and four focused phone UI tests passed. Twelve live phone snapshots across about 49 seconds stayed `Connected` with speed available; a screenshot was inspected.
- Broken or risky: the sampled live interval does not prove sustained link reliability or prove every prior flicker had a wall-clock cause. A real five-second heartbeat or speed gap still makes the card unavailable. The phone reported a hardware safety-switch warning; no action was taken. No vehicle command or parameter change was made.
- Next: if the card flickers again, capture its unavailable reason alongside current heartbeat age and `GLOBAL_POSITION_INT` receive age in the same session; investigate the actual message gap. Review this diff before any release. Commit/push only on request.
- Do not touch: operator saved data, Cube/radio parameters, mission upload or rover commands for this display-only fix.

## 2026-11-17 — Phase 197 Classic serial-card detail

- Done: the Classic serial card now shows current heartbeat/byte evidence instead of retaining the socket-opening `waiting for MAVLink heartbeat` sentence after a fresh heartbeat. Connection errors remain visible. See [Phase 197](phase-197-report.md).
- Verification: focused JVM regression and Android-test compilation passed; the full debug app/test build and 505 fresh JVM tests passed with zero failures/errors; lint had zero errors / 20 warnings. The emulator hit an Android System UI ANR before instrumentation. A data-preserving phone update succeeded; the live T12_485 card showed `FRESH` with the matching detail in landscape. The focused synthetic screen test then passed on the USB phone (`OK (1 test)`), and its fresh/stale captures were inspected.
- Broken or risky: waiting and stale card variants passed synthetic Android UI assertions on the phone; only the fresh state was observed on the real T12_485 link. Live link reliability, RC movement, wiring and physical safety remain unverified by this phase.
- Next: keep a healthy disposable-emulator UI run as a separate environment check; longer hardware reliability and RC acceptance remain separate. Review the diff before any release; commit/push only on request.
- Do not touch: operator phone saved routes/settings, Cube/radio parameters, mission upload or vehicle commands for this display-only phase.

## 2026-11-17 — Phase 196 Classic checklist clock alignment

- Done: the Classic receive checklist now compares packet receipts with a monotonic clock sampled during composition, avoiding rejection caused by its cached one-second UI tick. The five-second, current-session and future-timestamp guards remain unchanged. See [Phase 196](phase-196-report.md).
- Verification: focused regression passed; the full fresh JVM/build/lint command passed with 504 tests, zero failures/errors and lint at zero errors / 20 warnings. Both disposable-emulator starts had Android System UI ANRs before testing. A data-preserving phone update succeeded; a post-fix active T12_485 Classic session showed live bytes, validated MAVLink, a fresh heartbeat and fresh RC_CHANNELS, with 952 chunks. After USB reconnection, four samples across 38 seconds stayed Connected with a fresh accepted heartbeat and RC_CHANNELS. Link & messages showed a 138 ms heartbeat age, zero completed gaps over five seconds and 17,568 decoded supported messages in the active Classic session.
- Broken or risky: the first prior Classic disconnect remains unexplained. The timed post-fix check resolves the observed checklist contradiction in one active session, but does not prove long-run link stability, RC stick movement, SBUS wiring or hardware safety. The Classic serial card still displays its stale socket-opening detail about waiting for heartbeat beside a FRESH heartbeat.
- Next: fix the separate stale socket-opening detail in a scoped UI phase, and run the existing Classic UI suite on a healthy disposable emulator. Longer-run hardware reliability and RC-stick acceptance remain separate. Review the diff and evidence before any release; commit/push only on request.
- Do not touch: Cube/radio parameters, mission upload, RC observation or vehicle commands in this display-only phase.

## 2026-11-17 — USB phone / T12_485 Classic receive check

- Done: the USB-debugging phone was identified and Mama GCS showed an Android pairing record for `T12_485`. The operator selected that remote; the app later confirmed `T12_485` as the open Classic serial peer. In read-only sessions it received bytes, decoded supported MAVLink and showed an accepted autopilot heartbeat. See [live Classic check](bluetooth-live-check-2026-11-17.md).
- Verification: a first session showed 541,352 input bytes, 6,369 decoded supported messages and a heartbeat age of 795 ms; a later confirmed-`T12_485` session showed 457,702 input bytes, 2,728 chunks and a heartbeat age of 160 ms. The later socket stayed displayed as Connected across a 40-second observation. No RC-stick, vehicle command or physical movement test was run.
- Broken or risky: the first observed session later showed Disconnected; its cause was not established. In the later session, the Classic checklist said heartbeat NOT CONFIRMED while Link & messages showed an accepted recent heartbeat. A stale UI clock tick is a code-level hypothesis, not yet a verified fix. Pairing, valid MAVLink and a brief connected interval do not prove sustained reliability, remote identity or physical safety.
- Next: with separate implementation approval, reproduce and fix the Classic checklist inconsistency using a controlled test, then repeat read-only phone acceptance. Investigate any recurring disconnect with timed evidence; keep RC and command acceptance separate.
- Do not touch: Cube/radio parameters, mission upload, RC observation or physical vehicle commands during this read-only check.

## 2026-11-17 — Phase 195 warning accessibility and enlarged text

- Done: the Operate warning banner labels its action for accessibility, allows more message lines at enlarged text scale, and wraps its footer. The focused warning history stacks filter and search controls when text is enlarged. See [Phase 195](phase-195-report.md).
- Verification: fresh 503 JVM tests, debug app/test builds and lint passed (0 errors / 20 warnings). A disposable Pixel 3a API 34 emulator passed the final 11-test warning UI suite and post-run health. Enlarged-text landscape banner/history and portrait Operate captures were inspected.
- Broken or risky: the first AVD boot showed a System UI ANR before APK install; its window evidence was preserved and a no-wipe restart passed preflight. Tests inject 2.0 Compose font scale and inspect accessibility semantics, but do not run spoken TalkBack or verify a physical phone. An enlarged banner reduces map area; Cube warning validity remains unproven.
- Next: owner review of the Phase 195 source/test/record diff; a physical-device TalkBack check and live Cube `STATUSTEXT` acceptance remain separate when authorized. Commit/push only on request.
- Do not touch: operator phone data, Cube settings, physical commands or mission upload for this UI phase.

## 2026-11-17 — Phase 194 focused warning history

- Done: Operate's warning banner opens a focused Link & messages view with Warnings only selected and the first retained warning visible immediately. Search opens on demand and clears its query when hidden; normal Diagnostics remains unfiltered and keeps its existing order. See [Phase 194](phase-194-report.md).
- Verification: fresh 503 JVM tests, debug app/test builds and lint passed (0 errors / 20 warnings). The disposable emulator passed the final eight-test warning UI suite and post-run health; portrait, landscape and cleared-history screenshots were inspected.
- Broken or risky: earlier landscape layouts and a partial-string test assertion failed; corrections and logs are recorded in Phase 194. Warnings only hides routine messages, retained text can be stale or spoofed, and synthetic checks do not prove live Cube delivery or physical fault state.
- Next: owner review of the source/test/record diff. Live Cube `STATUSTEXT` acceptance is separate when hardware is available and authorized. Commit/push only on request.
- Do not touch: operator phone data, Cube settings, physical commands or mission upload for this UI phase.

## 2026-11-17 — Phase 193 warning path navigation acceptance

- Done: added a synthetic test through the real Operate → Diagnostics route, including retained message count, Warnings only, search and Clear. Production app code is unchanged. See [Phase 193](phase-193-report.md).
- Verification: 503 unchanged JVM tests were up-to-date with zero failures; debug app/test builds and lint passed (0 errors / 20 warnings). A disposable emulator passed the final six-test warning suite and post-run Android health; the filtered compass-warning screenshot was inspected.
- Broken or risky: the first emulator boot had a System UI ANR. Two initial test assertions failed because controls were offscreen; the test now scrolls them into view. Synthetic state does not prove live Cube delivery, warning authenticity or physical fault status.
- Next: owner review of the test/record diff; live Cube `STATUSTEXT` acceptance only when hardware is available and separately authorized. The user subsequently authorized commit and push of Phase 193.
- Do not touch: operator phone data, Cube settings, physical commands or mission upload for this test-only phase.

## 2026-11-17 — Phase 192 retained warning-report count

- Done: Operate shows how many severity 0–4 reports, including repeats, remain in the current selected-autopilot last-50-message history beside the newest warning. No telemetry or stored state changed. See [Phase 192](phase-192-report.md).
- Verification: fresh build, 503 JVM tests and lint (0 errors / 20 warnings) passed. A healthy disposable emulator passed five focused UI tests and post-run health; portrait and landscape screenshots were inspected. No Cube was connected.
- Broken or risky: the count is reports, not unique or active faults. Older reports can be evicted, and a warning can outlive its physical cause. The session reset test used a synthetic empty list, not live telemetry.
- Next: owner review of the scoped UI/test/record diff. Real Cube `STATUSTEXT` acceptance remains separate when hardware is available. The user separately requested commit and push; this does not authorize release or hardware operation.
- Do not touch: operator phone data, Cube settings, physical commands or mission upload for this display-only phase.

## 2026-11-17 — Phase 191 autopilot message search

- Done: Diagnostics can search the bounded retained `STATUSTEXT` list by message text, combine search with Warnings only, clear the query and show explicit zero matches. No telemetry or stored history is changed. See [Phase 191](phase-191-report.md).
- Verification: fresh build, 502 JVM tests and lint (0 errors / 20 warnings) passed. After two emulator startup ANRs, a healthy disposable AVD passed five focused UI tests and post-run health. Portrait and landscape screenshots were inspected. No hardware was connected.
- Broken or risky: active filters can hide messages; the list can evict older entries and reported faults can become stale. Emulator startup instability remains observed, with memory pressure a possible but unproven contributor.
- Next: owner review of the scoped UI/test/record diff. Real Cube `STATUSTEXT` acceptance is separate when hardware is available. The user separately requested commit and push; this does not authorize release or hardware operation.
- Do not touch: operator phone data, Cube settings, physical commands or mission upload for this display-only phase.

## 2026-11-17 — Phase 190 warning-history visual acceptance

- Done: completed Phase 189's targeted warning-history visual check on the verified disposable Pixel 3a API 34 emulator, with no app code changes. See [Phase 190](phase-190-report.md).
- Verification: after two failed startup preflights, a fresh no-wipe software-rendered emulator passed a 30-second health preflight. All four `AutopilotWarningUiTest` tests passed, Android's post-run health gate passed, and the filtered warning screenshot was inspected. The Phase 189 build/JVM/lint results remain historical evidence.
- Broken or risky: earlier System UI/Google Play services ANRs remain in the record; host memory pressure was observed but its causal role is unproven. This is synthetic UI evidence, not live Cube or full app acceptance.
- Next: check real Cube `STATUSTEXT` receipt only when hardware is available under an authorized bench procedure. The user separately requested commit and push of this documentation.
- Do not touch: operator phone data, Cube settings, physical commands or mission upload for this test-only phase.

## 2026-11-16 — Phase 189 bounded autopilot message history

- Done: Diagnostics shows all up to 50 retained selected-autopilot messages, newest first, with a warnings-only filter, shown/retained counts, and current/link-lost/historical labels. See [Phase 189](phase-189-report.md).
- Verification: 501 JVM tests, debug app and Android-test builds, and lint passed with 0 errors / 20 warnings. Focused disposable-emulator verification was blocked by System UI ANRs on three health preflights before tests ran, including after OneDrive quit. No Cube was connected.
- Broken or risky: messages are untrusted last reports, may be stale after link loss, and the in-memory list can evict older entries. The 50-row card can be tall on a phone.
- Next: recover a healthy isolated test device, run the focused UI test and inspect its image. The user explicitly requested commit and push; this does not authorize release or hardware operation.
- Do not touch: operator phone data, Cube parameters, physical commands, or mission upload for this display-only phase.

## 2026-11-16 — Phase 188 visual acceptance completed

- Done: the final synthetic warning UI suite passed on the disposable emulator in landscape and portrait, including the receive-age update, navigation and disconnection behavior. The portrait screenshot was visually inspected; see [Phase 188](phase-188-report.md).
- Verification: `Test-AndroidAcceptance.ps1 -Serial emulator-5554 -TestClass com.mamadrones.gcs.AutopilotWarningUiTest` returned `OK (3 tests)` with no new Android crash or ANR. The final source build, 501 JVM tests and lint (0 errors / 27 warnings) were completed on 2026-11-14. This is synthetic software evidence, not a live Cube test.
- Broken or risky: a received warning can outlive its physical cause, and unsigned telemetry is not authenticated. The emulator map was black because the synthetic fixture had no map source; the banner and instruments remained visible.
- Next: review the scoped diff and check a real `STATUSTEXT` from the Cube on authorized bench hardware when available. Commit/push only on request.
- Do not touch: operator phone data, Cube parameters or physical vehicle commands for this display-only phase.

## 2026-11-14 — Phase 188 autopilot warning display

- Done: Operate now displays the newest reported severity 0–4 `STATUSTEXT` from the selected autopilot, including up to two lines of message text, severity and receive age, with a Diagnostics link. Diagnostics puts recent messages first and keeps the full last warning visible if it has moved beyond the five most recent. See [Phase 188](phase-188-report.md).
- Verification: 501 JVM tests in 80 suites passed, debug app and Android-test APKs built, and lint passed with 0 errors / 27 warnings. The first two synthetic emulator checks passed with a clean health gate; the component and landscape Operate screenshots were inspected. A portrait test that rotated after content failed from fixture recreation, was corrected, and awaits a new healthy emulator run. Startup ANR logs are retained under ignored `app/build/reports/`.
- Broken or risky: an unsigned telemetry message can be forged, and the last warning can remain after its physical cause resolves. The banner says last reported and is hidden on link loss; lack of a message does not prove healthy sensors. No live Cube acceptance was performed.
- Next: rerun the final three synthetic banner UI tests after a clean 30-second emulator health preflight, inspect the portrait screenshot, and review the scoped diff. Commit/push only on request.
- Do not touch: operator phone data, Cube/rover parameters or physical commands for this display-only phase.

## 2026-11-14 — Phase 187 outline warning and vertex jump

- Done: Field outline now displays its current local geometry warning and lets the user jump to a numbered highlighted vertex. Portrait Go and landscape keyboard Done were exercised. See [Phase 187](phase-187-report.md).
- Verification: ten focused JVM tests, app/test APK builds and lint passed. The final focused emulator flow and two existing Review regressions passed with post-run Android health checks; three screenshots were visually inspected.
- Broken or risky: Google-service startup ANRs blocked the first emulator preflight; a later clean preflight permitted testing. Android's landscape numeric keyboard covers the short editor, so Done is the verified jump path there. A jump is a navigation hint, not a diagnosis or physical-safety verdict.
- Next: owner review of the scoped UI/test changes. Commit/push only on request; preserve the operator-confirmed TCP record below.
- Do not touch: operator phone data, Cube parameters, physical rover commands or mission upload in this software-only phase.

## 2026-11-14 — Phase 186 picker visual guard

- Done: the mission-planning screenshot test now fails if an Android overlay owns focus or an ANR/error dialog is present. The Phase 185 picker screenshot was recaptured unobscured. See [Phase 186](phase-186-report.md).
- Verification: Android-test APK build and lint passed; a 30-second emulator preflight, two focused emulator tests and post-run health gate passed. The saved picker image was visually inspected.
- Broken or risky: the focused-window check depends on Android's `dumpsys window` format. This is targeted software evidence, not full regression, Cube acceptance, mission upload or physical route safety.
- Next: owner review of the scoped test/record diff; commit/push only on request. Preserve the operator-confirmed TCP record below.
- Do not touch: operator phone data, physical rover commands or Cube parameters for this software-only phase.

## 2026-11-14 — Phase 185 affected-item picker

- Done: aggregated route warnings now let the operator choose each affected point or leg in a lazy picker; single-target actions still navigate directly. See [Phase 185](phase-185-report.md).
- Verification: ten focused JVM tests, debug app/test APK builds and lint passed using temporary build outputs outside OneDrive. Three focused emulator UI assertions passed, including Cancel, two targets and unchanged saved draft.
- In progress: visual acceptance needs an unobscured picker screenshot and a healthy emulator preflight/post-run gate.
- Broken or risky: the initial screenshot was covered by a System UI ANR; a no-wipe restart and a fresh temporary data directory also logged Android ANRs during health preflight. Local route findings are not Cube acceptance, upload or physical-safety evidence.
- Next: repeat only the focused visual acceptance on a healthy disposable emulator. Review the scoped diff; commit/push only on request. Preserve the operator-confirmed TCP record below.
- Do not touch: operator phone data, physical rover commands or Cube parameters for this software-only phase.

## 2026-11-14 — Phase 184 warning-specific navigation

- Done: each local readiness warning row now has its own numbered editor action, including separate targets for an outside waypoint and a crossing leg. See [Phase 184](phase-184-report.md).
- Verification: focused JVM task, debug app/test APK builds and lint passed. Three disposable-emulator flows passed; the Review screenshot shows both warning actions.
- Broken or risky: aggregated rows focus their first affected index only. Local drafting results do not establish Cube acceptance, vehicle upload or physical route safety.
- Next: owner review of the scoped diff; commit/push only on request. Preserve the operator-confirmed TCP record below.

## 2026-11-14 — Phase 183 affected-waypoint focus

- Done: Review Route shortcuts now focus and highlight the first affected waypoint, or show add-point controls for an incomplete route. See [Phase 183](phase-183-report.md).
- Verification: focused JVM task passed before an Android-test import error; the corrected Android test APK and lint passed. Three disposable-emulator flows passed, and the updated Review action screenshot was inspected.
- Broken or risky: focus is a hint for the first issue, not a full correction or upload/safety approval. Multiple issues still require operator review.
- Next: owner review of the scoped diff; commit/push only on request. Preserve the operator-confirmed TCP record below.

## 2026-11-14 — Phase 182 readiness warning editor shortcuts

- Done: Review warnings now expose Route and Field outline tab shortcuts without editing or sending anything. See [Phase 182](phase-182-report.md).
- Verification: debug app/test APK build and lint passed; the disposable-emulator shortcut/correction flow passed, and the warning screenshot was visually reviewed.
- Broken or risky: shortcuts open a tab but do not identify a unique point or vertex. Local readiness remains distinct from upload or physical route approval.
- Next: owner review of the scoped UI/test diff; commit/push only on request. Preserve the operator-confirmed TCP record below.

## 2026-11-14 — Phase 181 route readiness warning coverage

- Done: added focused domain and real-app emulator checks for duplicate legs and outline conflicts, including correction back to local review readiness. Production behavior was unchanged. See [Phase 181](phase-181-report.md).
- Verification: focused JVM tests, Android test APK build and lint passed; the disposable-emulator warning/correction flow passed (1 test).
- Broken or risky: these are local drafting checks only. Mission upload, Cube acceptance and physical route safety remain unverified and unavailable.
- Next: owner review of the scoped test diff; commit/push only on request. Preserve the operator-confirmed direct TCP record below.

## 2026-11-14 — Phase 180 landscape map test repair

- Done: replaced the planner test's fixed screenshot scan with native map marker checks, tightened the synthetic outline and required visible marker separation. The production map was not changed. See [Phase 180](phase-180-report.md).
- Verification: debug Android test APK and lint passed; the broader planner emulator test passed after the fixture correction. The saved screenshot visibly shows markers 1 and 2 joined by the route line.
- Broken or risky: native map render timing still varies by emulator. This is software test evidence only; mission upload and physical route execution remain unavailable.
- Next: owner review of the test diff; commit/push only on request. Preserve the operator-confirmed TCP record below.

## 2026-11-14 — Phase 179 local route readiness

- Done: Review tab now projects existing local route checks into an actionable Ready for review / Needs changes card. Missing optional outline is shown as unchecked; vehicle mission settings and Cube acceptance are outside this result. See [Phase 179](phase-179-report.md).
- Verification: focused JVM, build/lint and the focused emulator readiness test passed. The broader planner test reached the new assertions, then timed out on landscape map rendering; see [Phase 179](phase-179-report.md).
- Broken or risky: local geometry is not a drivable path or vehicle mission acceptance. Mission upload and commands remain unavailable. Landscape native map rendering timeout remains open.
- Next: owner review of the Phase 179 diff and separate investigation of the map rendering test. Preserve the operator-confirmed TCP record and pre-existing uncommitted documentation corrections.

## 2026-11-14 — Operator confirms sustained Cube TCP telemetry

- Done: the operator corrects the prior status and confirms they have proved sustained live Cube → TCP → Mama GCS connection reliability in their own test. Treat this path as operator-verified, rather than outstanding solely because the later phases used simulation.
- Verification: this confirmation is a user report. The duration, heartbeat interval record, build, bridge identity and test conditions were not supplied in this correction; do not invent those measurements or reinterpret Phase 178's emulator test as live evidence.
- In progress: document quantitative live evidence if needed for release qualification. The separate T12/R12 Bluetooth route and RCIN behavior have not been validated by this TCP result.
- Next: focus on the remaining hardware integration and mission/control safety gates when authorized; do not repeat the TCP reliability test merely to establish that the operator has already done it.

## 2026-11-06 — Phase 178 simulated heartbeat recovery timeline

- Done: added an Android-test-only recovered-gap scenario and a steady → delayed → recovered timeline check. It uses immutable fixture values only; no socket, saved data, hardware or command path is involved. See [Phase 178](phase-178-report.md).
- Verification: focused JVM timing-panel test, debug/test APK build and lint passed. Final disposable-emulator fixture passed three tests with no window ANR; the recovered-heartbeat screenshot was reviewed. The earlier assertion-only failure is retained in [Phase 178](phase-178-report.md).
- In progress: no production implementation work; real TCP reliability remains independently unverified while hardware is unavailable.
- Broken or risky: simulated completed-gap evidence does not establish TCP, Wi-Fi, bridge or Cube recovery behavior.
- Next: preserve the test-only boundary; use read-only live observation only when the hardware becomes available and authorization is explicit.
- Do not touch: Cube configuration, actuator commands, saved phone data or safety thresholds without specific authorization. Commit/push only when requested.

## 2026-11-06 — Phase 177 simulated link-health fixture

- Done: added Android-test-only in-memory scenarios for steady heartbeat, delayed heartbeat with decoder input, and a closed TCP session. The fixture renders the real shell and timing card but opens no socket, reads no device data, saves no data and sends no command. See [Phase 177](phase-177-report.md).
- Verification: focused JVM projection test, debug/test APK builds and lint passed. Final disposable-emulator fixture passed two tests with no window ANR; delayed-heartbeat screenshot was reviewed. Earlier fixture-only assertion/lifecycle failures are retained in [Phase 177](phase-177-report.md).
- In progress: no production implementation work; real TCP reliability remains independently unverified while hardware is unavailable.
- Broken or risky: supplied fixture values are not real telemetry and cannot establish Cube, bridge or TCP reliability. TCP socket and telemetry samples remain separately observed.
- Next: preserve the test-only boundary; perform an explicitly authorized read-only live observation when hardware is available.
- Do not touch: Cube configuration, actuator commands, saved phone data or safety thresholds without specific authorization. Commit/push only when requested.

## 2026-11-05 — Phase 176 heartbeat timing diagnostics

- Done: added fixed-size, memory-only selected-source heartbeat timing and decoder-input evidence with TCP socket status to the diagnostics screen; five-second liveness behavior and command restrictions are unchanged. See [Phase 176](phase-176-report.md).
- Verification: 494 JVM tests passed with no failures/errors/skips; final APK and lint build passed (0 lint errors, 27 warnings). A simulated emulator UI fixture passed and its screenshot was inspected. The first broad build failed on a test-only import, which was corrected; an initial emulator startup was stopped under memory pressure.
- In progress: independently test the summary with the real TCP bridge when authorized.
- Broken or risky: a sampled or simulated check does not establish live reliability; bytes are not necessarily heartbeats, TCP status and timing are not atomic, and vehicle identity and physical safety are unverified.
- Next: review the scoped diff, then perform a read-only live TCP observation when authorized.
- Do not touch: Cube configuration, actuator commands, saved phone data or safety thresholds without specific authorization. Commit/push only when requested.

## 2026-11-05 — Inspector timestamp display repair

- Done: refresh the inspector's display clock on each diagnostics snapshot as well as its periodic tick; keep future/invalid timestamp rejection and session liveness logic intact. See [timestamp investigation](timestamp-inspector-investigation.md).
- Verification: full JVM suite 491 tests, no failures/errors/skips; debug and Android test APKs built and lint passed. One in-memory phone UI regression passed. Five-minute live TCP observation had 47 Connected samples and 15 visible heartbeat-age samples without the prior unavailable label; 32 rows were not visible.
- In progress: determine the cause of the independently observed intermittent heartbeat timeout. The display repair is not proven to fix it; sampled monitoring can miss brief gaps.
- Broken or risky: display ages still depend on wall clock and sampled snapshots; TCP identity and physical safety are unverified.
- Next: investigate continuous heartbeat timing with bounded diagnostic evidence and compare identical input when the intermittent gap recurs.
- Do not touch: Cube parameters, actuators, saved phone data, safety thresholds or vehicle commands without authorization. Commit/push only when requested.

## 2026-11-05 — Phase 174 synthetic MAVLink resynchronization

- Done: reproduced a valid heartbeat hidden by a false incompatible-flag candidate in unsupported data, then added a bounded CRC-aware rescan for unsigned candidates with known invalid checksums. Signed and unknown-CRC candidates keep their full boundaries. See [Phase 174](phase-174-report.md) and D-174-01.
- Verification: full JVM suite passed 491 tests in 79 suites, no failures/errors/skips; debug and Android test APK builds and lint passed, with 0 errors/27 warnings. Synthetic session tests preserve genuine heartbeat timeout and signed-frame rejection. No phone, Cube or Android instrumented test ran.
- In progress: determine whether this synthetic failure mode contributes to the real TCP Link lost warning and rising counters; validate a representative stream against an independent decoder.
- Broken or risky: CRC is not authentication; false signed or unknown-CRC candidates may still hide later messages. Live link identity, sustained reliability and physical safety remain unverified.
- Next: review the parser/security diff and independently compare a suitable telemetry stream before live retesting. Keep the five-second timeout and control restrictions.
- Do not touch: Cube parameters, actuators, saved phone data or vehicle commands without authorization. Commit/push only when requested.

## 2026-11-05 — signed-out TCP phone check

- Done: user-requested data-preserving update of the USB-connected phone succeeded; installed APK matched the current build. TCP opened without an admin prompt and the app showed an autopilot heartbeat. Accounts & audit showed Sign in while the top bar showed Connected. See [Phase 173](phase-173-report.md).
- Verification: fresh `:app:assembleDebug` succeeded, followed by the read-only phone observation. No unit/emulator suite, command-boundary test or sustained stability test was run. The user confirmed an earlier disconnect was intentional.
- In progress: investigate the separately observed intermittent Link lost warning and rising decoder counters.
- Broken or risky: the TCP peer is unauthenticated; the displayed heartbeat does not establish physical identity or safe operation. Brief observations cannot establish sustained reliability.
- Next: compare the stream with an independent decoder and validate lifecycle and failure handling with controlled data.
- Do not touch: Cube parameters, actuators, or saved phone data without authorization. Commit/push only when requested.

## 2026-11-05 — TCP connection without administrator sign-in

- Done: removed the administrator sign-in requirement from the read-only TCP connection screen and view model. Account and UDP policies remain in force; see [Phase 173](phase-173-report.md) and D-173-01.
- Verification: `:app:assembleDebug` passed after the change, 14 tasks executed and 30 up-to-date. User previously deferred runtime tests; no unit, emulator or hardware test ran for this change.
- In progress: validate signed-out TCP connection and receive-only behavior; investigate intermittent TCP heartbeat status using the earlier Phase 172 evidence.
- Broken or risky: any app user can now initiate a TCP handshake to a reachable IPv4 endpoint. Telemetry remains unencrypted and unauthenticated; the link-status flicker cause is unresolved.
- Next: review the authorization and security diff, then perform the requested read-only connection check with the secured Cube setup.
- Do not touch: Cube parameters, actuators or existing phone data without authorization. Commit/push only when requested.

## 2026-11-05 — intermittent TCP telemetry status under investigation

- Done: captured the user-reported top-bar switch from Connected to Link lost and back. The recorded status change lasted approximately 1.6 seconds; accepted heartbeat counts increased across it. The heartbeat age row was not visible at the transition. See [Phase 172](phase-172-report.md).
- In progress: compare heartbeat age and TCP socket status during another occurrence; investigate parser resynchronization and timing only with evidence.
- Broken or risky: the cause is unconfirmed, and rising checksum/unsupported-candidate counters cannot be interpreted directly as packet-loss percentages. The inspector's wall-clock freshness display and session's elapsed-time timeout are different measurements.
- Next: observe the reconnected session with the HEARTBEAT age visible; retain the five-second liveness threshold pending diagnosis.
- Do not touch: Cube parameters, actuators, or phone data; no command transmission. Commit/push only when requested.

## 2026-11-05 — live TCP telemetry observation

- Done: on the user's USB-connected phone, the active TCP session received valid MAVLink 2 and recent accepted autopilot heartbeats; system ID 1 was displayed. See the dated observation in [Phase 172](phase-172-report.md).
- Verification: supported decoded messages rose from 3,222 to 3,527; checksum failures rose from 475 to 510 in subsequent observations. This was read-only UI inspection, not a complete software or hardware test.
- In progress: investigate the rising checksum-failure counter and independently confirm the network source and bridge wiring. RC movement, commands and disconnect handling were not exercised.
- Broken or risky: CRC-valid telemetry does not authenticate the Cube; the cause and meaning of the checksum-failure count are not yet established. TCP and the bridge remain unqualified for vehicle operation.
- Next: inspect decoder diagnostics and bridge configuration with the user while maintaining a stationary, secured setup.
- Do not touch: Cube parameters, actuators or saved phone data without the appropriate authorization. Commit/push only when requested.

## 2026-11-05 — TCP telemetry implementation (runtime verification pending)

- Done: added administrator-initiated IPv4/TCP connection UI and a receive-only transport using the existing MAVLink session and single-link gate. See [Phase 172](phase-172-report.md) and D-172-01.
- Verification: `:app:assembleDebug` passed after the final source changes, 9 tasks executed and 35 up-to-date. User deferred tests; no emulator, synthetic server or hardware test ran.
- In progress: runtime verification of TCP framing, connection lifecycle and actual Cube heartbeat.
- Broken or risky: TCP socket liveness is not a Cube heartbeat or authenticated vehicle identity. A Wi-Fi-to-MAVLink TCP server and physical integration remain unverified. TCP uses Android's default network and has no endpoint audit record.
- Next: verify the link with a controlled server and the secured, stationary Cube setup; observe telemetry only and inspect heartbeat and decoder counters.
- Do not touch: saved phone data, Cube parameters, actuators or command paths. Commit/push only when requested.

## 2026-11-04 — Phase 171 optional coverage control investigation

- Done: extended the real-app 2× platform accessibility test to verify adjacency/editability for blank sideways-error and extra-margin inputs in portrait and landscape. No production UI or hardware behavior changed. See [Phase 171](phase-171-report.md) and D-171-01.
- Verification: test APK build and lint passed; final focused emulator run passed `OK (1 test)` with Android healthy at ignored `app/build/acceptance-20261104-184608-6f6d1b01/`. The disposable draft was restored byte for byte; font returned to 1.0 and TalkBack disabled. Earlier failed TalkBack attempts and an emulator exit are retained in the report. No full JVM/Android regression reran.
- In progress: real touch-capable TalkBack or human listening check of the blank editors and diagram, broader device regression, owner walkthrough and release acceptance.
- Broken or risky: instrumentation suppressed TalkBack and ADB input did not move its accessibility focus, so spoken announcements remain unverified. Past emulator instability and Cube heartbeat remain unresolved. Coverage is modeled, not physical proof.
- Next: review the scoped test/docs diff, then complete a genuine TalkBack listening pass when a touch-capable interface is available. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 170 coverage accessibility at 2x text (complete for scoped emulator check)

- Done: shortened two optional coverage input labels while retaining their meaning in supporting text; added a visible description before the diagram using its Canvas wording. Added a real-activity 2x-font portrait/landscape test for width/overlap accessibility order, pass count/spacing, preview-only wording, diagram text and disposable draft/recovery restoration. See [Phase 170](phase-170-report.md) and D-170-01.
- Verification: app/test APK build and lint passed; final focused emulator test passed `OK (1 test)` with Android healthy at `app/build/acceptance-20261104-174443-3cfbd19c/`. Six final screenshots reviewed under ignored `app/build/phase170/`; effective font restored to 1.0. Earlier failed tests and corrections are retained in the report/decision record. No full regression reran.
- In progress: direct TalkBack/Switch Access check of blank optional fields, broader device regression, owner walkthrough, release acceptance and physical coverage validation.
- Broken or risky: raw accessibility snapshots were stale until the test cleared the API 34 cache; the optional fields' spoken labels remain unverified. Past emulator startup ANRs and Cube heartbeat remain unresolved. Coverage is modeled, not evidence of worked soil.
- Next: review the scoped diff and evidence, then run an assistive-technology session for optional inputs when practical. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 169 coverage content visibility (complete)

- Done: added real-activity synthetic checks for generated pass count and spacing below the fixed toolbar in portrait/landscape at normal/2x text, with a guard against Android's full-screen tutorial. Repaired tab-dependent setup and an existing lazy comparison regression wait. No production layout change; see [Phase 169](phase-169-report.md) and D-169-01.
- Verification: initial build/lint passed (0 errors, 27 warnings); final test APK rebuilt. Two final viewport tests and two mission/coverage regressions passed individually on a disposable emulator with Android healthy. Eight unobstructed screenshots reviewed; effective font restored to 1.0. Earlier startup ANRs, test-navigation timeouts and covered screenshots are retained in the report; no full JVM or Android suite reran.
- In progress: broader accessibility/device checks, full regression, owner walkthrough, release acceptance and physical coverage validation.
- Broken or risky: emulator startup can still record System UI/Google Play services ANRs. Cube heartbeat remains unresolved. Modeled coverage is not proof of field work.
- Next: review the focused diff and evidence; continue risk-based software checks or the owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 168 mission-planning regression

- Done: ran scoped synthetic route, field, coverage, save/reopen and GeoJSON exchange scenarios on a disposable emulator. Improved picker-test cleanup to restore an absent recovery copy and assert draft/recovery restoration; no production app code changed. See [Phase 168](phase-168-report.md) and D-168-01.
- Verification: build/lint succeeded (9 executed, 88 up-to-date; 0 errors, 27 warnings). Three emulator batches passed 19 tests with Android healthy; synthetic coverage and crossing screenshots were reviewed. JVM test task was up-to-date; no fresh full JVM or full Android regression is claimed.
- In progress: broader Android regression, owner walkthrough, release acceptance and physical coverage validation.
- Broken or risky: emulator first exceeded boot wait then started and passed health preflight; prior ANRs and Cube heartbeat remain unresolved. Coverage is modeled, not proof of physical work.
- Next: review regression results and test cleanup, and continue owner walkthrough or other risk-based checks. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 167 crossing-error guidance

- Done: crossing-field errors now direct users to edit or reorder vertices in Field outline. Geometry validation is unchanged; see [Phase 167](phase-167-report.md) and D-167-01.
- Verification: build/lint passed (24 executed, 73 up-to-date; 0 errors, 27 warnings); 485 JVM tests passed. Four affected synthetic emulator tests passed with Android healthy; the error screenshot was reviewed.
- In progress: broader Android regression, owner walkthrough, release acceptance and physical coverage validation.
- Broken or risky: past emulator startup ANRs and Cube heartbeat remain unresolved. Edited/reordered geometry may still be invalid; modeled coverage is not physical proof.
- Next: review the wording and continue risk-based regression or the owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 166 edit crossing recovery

- Done: added a synthetic real-activity test that edits one field vertex into crossing geometry, checks the error and preview invalidation, corrects it through Edit, regenerates coverage, saves and reopens. Route, vertex IDs/order and disposable draft/recovery restoration are checked; no production code changed. See [Phase 166](phase-166-report.md) and D-166-01.
- Verification: app/test APK build and lint succeeded (10 executed, 78 up-to-date; 0 errors, 27 warnings). One focused emulator test passed with Android healthy; error and preview-summary screenshots reviewed. No full regression ran.
- In progress: broader Android regression, owner walkthrough, release acceptance and physical coverage validation.
- Broken or risky: past emulator startup ANRs and Cube heartbeat remain unresolved. Model output does not establish actual field coverage.
- Next: review the test and consider broader risk-based regression or the owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 165 edit outline vertex

- Done: field vertices can be edited by stable ID with full coordinate precision, validation, stale-edit rejection, preview invalidation and existing local save/recovery behavior. Route and vertex order are retained; see [Phase 165](phase-165-report.md) and D-165-01.
- Verification: build/lint succeeded (30 executed, 67 up-to-date; lint 0 errors, 27 warnings); 485 JVM tests passed. Three focused synthetic emulator tests passed with Android healthy, and the edit-dialog screenshot was reviewed. Two earlier emulator starts failed the health gate; evidence is retained.
- In progress: broader Android regression, owner walkthrough, release acceptance and physical coverage validation.
- Broken or risky: emulator startup ANRs and Cube heartbeat remain unresolved. A valid coordinate edit can create invalid field geometry; modeled coverage is not physical verification.
- Next: review the changes and run broader risk-based regression or owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 164 clear-outline confirmation

- Done: added draft-bound confirmation for clearing a field outline, with cancel, stale-draft guard, count and save/preview explanation. Existing clear action and recovery behavior remain; see [Phase 164](phase-164-report.md) and D-164-01.
- Verification: build/lint passed (27 executed, 70 up-to-date; 0 errors, 27 warnings); 484 JVM tests passed. Stale-snapshot test and two real-app tests passed with Android healthy. Real-app confirmation passed at 2× text; unobscured screenshot reviewed and temporary emulator settings restored. Several earlier emulator preflight ANRs are retained.
- In progress: broader Android regression, owner walkthrough, release acceptance and physical coverage validation. Tests used synthetic disposable-emulator data.
- Broken or risky: emulator startup ANRs and Cube heartbeat remain unresolved. The confirmation protects the editor path; coverage remains a model, not physical verification.
- Next: review dialog wording, snapshot guard and tests; continue risk-based software testing or owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 163 field vertex reordering

- Done: added local field vertex Move up/Move down with boundary controls, stable IDs and existing draft recovery/save behavior. Outline changes clear coverage preview. Updated walkthrough; see [Phase 163](phase-163-report.md) and D-163-01.
- Verification: 484 JVM tests and focused real-app reorder tests passed; a later four-core run had 15 mission tests pass and two opt-in stages skip. A 23-test coverage batch had four lazy-list wait failures; after the test-navigation repair, all four passed together with Android healthy. The full batch was not rerun. Earlier startup failures retained; see Phase 163 report.
- In progress: broader Android regression, owner walkthrough, release acceptance and physical coverage validation remain open. Test data was synthetic.
- Broken or risky: emulator startup ANRs and Cube heartbeat remain unresolved. Reordering can create invalid geometry; planner validation remains required. Coverage previews do not establish physical coverage.
- Next: review the domain action, view-model path and row controls together, and continue risk-based tests or owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 162 real-editor recovery

- Done: added a real-activity synthetic test for invalid field recovery through editor controls; no production code changed. See [Phase 162](phase-162-report.md) and D-162-01.
- Verification: app/test APK build and lint succeeded (10 executed, 78 up-to-date). The real-editor test passed in 73.034 seconds with Android healthy; screenshots reviewed. Earlier System UI/Google Play services ANRs and a fresh-image boot timeout were recorded; no dialogs dismissed.
- In progress: broader regression, owner walkthrough and physical validation. The test restores the prior disposable draft/recovery in finally, but did not separately assert post-restoration equality; interruption can prevent cleanup.
- Broken or risky: emulator startup ANRs and Cube heartbeat remain unresolved. Modeled coverage does not establish physical coverage.
- Next: review the scoped test change and continue risk-based software regression or the owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 161 invalid field recovery

- Done: added an in-memory MissionScreen test for valid → self-crossing → corrected field, verifying preview clearing, error, recovery, preserved route and no dispatched mission actions. No production code changed; see [Phase 161](phase-161-report.md) and D-161-01.
- Verification: build/lint succeeded (10 executed, 78 up-to-date); focused emulator test passed in 21.871 seconds with Android healthy, and screenshots were reviewed. An earlier System UI ANR preflight failure is retained; the cause is unknown.
- In progress: broader software regression, actual field-editor gesture-path testing, owner walkthrough, release acceptance and physical coverage validation. The completed test used in-memory synthetic data.
- Broken or risky: emulator startup ANRs and Cube heartbeat remain unresolved. Coverage is modeled and does not establish physical coverage.
- Next: review the scoped test change; consider a real-activity field-editor recovery check. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-04 — Phase 160 mission-planning regression

- Done: extended the existing disposable-emulator route, field, preview, GeoJSON export/import journey with tool-settings comparison. No production code changed; see [Phase 160](phase-160-report.md) and D-160-01.
- Verification: build and lint succeeded (9 executed, 79 up-to-date). After three failed emulator preflights, the updated real-app route and GeoJSON journey passed in 92.798 seconds with Android healthy; preview screenshot reviewed. Earlier failures and diagnostics were preserved.
- In progress: broader software regression, owner walkthrough, release acceptance and physical coverage validation. The completed run used synthetic data.
- Broken or risky: emulator startup ANRs and Cube heartbeat remain unresolved. The test temporarily replaces a disposable emulator draft and creates a unique temporary file; interruption can prevent cleanup. Coverage is modeled, not physical verification.
- Next: review the scoped test change and continue risk-based software testing or owner walkthrough. Hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 159 toolbar visibility

- Done: added fixture checks for coverage controls relative to the toolbar at normal and enlarged text, plus a real-activity check at 2×. Tested controls scroll fully into view; no production code changed. See [Phase 159](phase-159-report.md) and D-159-01.
- Verification: both fixture checks and the real-activity check passed individually with Android healthy; original emulator font restored. Screenshots reviewed. Previous emulator ANR, System UI ANR dialog and incomplete boot are preserved. No full regression ran.
- In progress: broader accessibility and software regression, owner walkthrough and release acceptance. Results cover selected controls and configurations only.
- Broken or risky: emulator instability and Cube heartbeat remain unresolved. Coverage previews do not establish physical coverage.
- Next: review this scoped test change and continue risk-based regression or owner walkthrough. Investigate emulator startup failures separately; hardware remains on hold.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 158 enlarged-text tool comparison

- Done: added and extended a 320 dp / 2× font synthetic test for tool-comparison validation, applying options B and A, and regenerating the preview after B. No production app code changed. See [Phase 158](phase-158-report.md) and D-158-01.
- Verification: latest test APK build/lint passed with 27 warnings; the extended test passed with Android healthy at system font 2× (25.124 s). An initial System UI ANR was recorded before a healthy retry. Screenshots show scrolling content can pass behind the fixed header at 2×. Earlier focused tests passed twice with Android healthy: once with the Compose 2× fixture and once with Android's system font also temporarily set to 2×. The emulator's original 1.0 font scale was restored and verified; screenshots were reviewed. A startup Google Play services ANR and a later Bluetooth-system error were recorded before healthy retries. No full regression ran.
- In progress: broader accessibility and software regression, owner walkthrough, release acceptance, and physical field/hardware validation. One viewport/font scale does not certify accessibility.
- Broken or risky: emulator/Compose instability and Cube heartbeat remain unresolved. Coverage remains a model, not measured soil treatment.
- Next: review the test and evidence, then continue risk-based software checks or owner walkthrough. Resume hardware work only when requested.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 157 mission and coverage regression

- Done: ran focused mission/coverage regression and corrected the enlarged-text test to scroll to the lazily composed comparison, swipe its horizontal row and assert the second range fits. No production app code changed. See [Phase 157](phase-157-report.md), D-157-01 and D-157-02.
- Verification: 47 freshly executed targeted JVM tests passed; the initial five-test coverage batch had four passes and one enlarged-text timeout with Android healthy. Two route/GeoJSON tests passed with Android healthy; the corrected and strengthened enlarged-text test passed separately with Android healthy. Its final synthetic screenshot was reviewed. Final test APK build/lint succeeded with 27 warnings. These results span multiple batches, not one clean full run.
- In progress: broader regression, owner walkthrough, release acceptance and physical field/hardware validation. Software coverage models do not prove physical soil coverage.
- Broken or risky: an emulator restart showed a Bluetooth-system error before a later healthy preflight. Previous emulator/Compose instability and Cube heartbeat remain unresolved.
- Next: review the scoped test-navigation change and evidence; use the practice guide on a disposable installation. Resume hardware work only when requested.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 156 use compared settings

- Done: added explicit **Use option A/B** actions for valid, current comparisons. A selected option copies only volatile width/overlap, preserves field/direction/headland, clears previous preview/map and prompts a new preview. Stale, invalid, busy and unavailable choices are rejected. See [Phase 156](phase-156-report.md) and D-156-01.
- Verification: five targeted JVM tests passed; build/lint succeeded with 27 warnings. The new both-options UI test and existing comparison regression each passed on the disposable emulator with Android healthy; both option and applied-state screenshots were reviewed. Earlier emulator startups had System UI ANRs and a Bluetooth system-process crash; after the user closed unused apps a later health preflight passed. No full regression ran.
- In progress: owner walkthrough, broader regression, release acceptance and physical field/hardware validation. A selected option changes only temporary preview inputs; it does not establish accurate physical coverage.
- Broken or risky: emulator/Compose instability and Cube heartbeat remain unresolved. No root cause for the emulator errors is established.
- Next: review the scoped change and use the updated practice guide; resume hardware work only when requested.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 155 compare tool settings

- Done: added a volatile coverage comparison for two width/overlap options using the same field, direction and headland. Separate cards show modeled passes, length and unplanned range; input or field changes invalidate old results. It selects and saves nothing, changes no route and sends no command. See [Phase 155](phase-155-report.md) and D-155-01.
- Verification: final targeted JVM tests passed 2/2; final build and lint succeeded with 27 warnings. The final comparison emulator check passed with Android healthy, including precise-width display, and its screenshot was reviewed. The direction regression passed before the final display-only correction. Emulator preflights detected Google Play services/System UI ANRs and a Bluetooth-system crash before later quiet intervals; those failures remain unresolved. No full regression ran.
- In progress: broader regression, owner walkthrough, release acceptance and hardware/field validation. Model ranges cannot establish actual soil coverage or accuracy; canceled bounded calculations may finish in the background without publishing.
- Broken or risky: existing emulator/Compose instability and Cube heartbeat remain unresolved. Results are temporary and can clear when the panel is disposed; a comparison does not change the normal coverage settings.
- Next: review the scoped feature and test evidence, then use the updated practice guide. Resume hardware work only when requested.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 154 mission-planning walkthrough

- Done: added a plain-language [mission-planning walkthrough](mission-planning-walkthrough.md) covering synthetic waypoints, field outline, coverage preview, save and GeoJSON exchange, with local-data and physical-coverage limits. Linked it from README. See [Phase 154](phase-154-report.md) and D-154-01.
- Verification: the existing automated real-app create/preview/save/export/import journey passed `OK (1 test)` in 70.466 s with Android healthy. Reviewed the synthetic coverage diagram screenshot. Two prior 30-second preflights detected Google Play services ANRs; a later quiet interval passed. No fresh app build or full regression ran.
- In progress: owner-operated walkthrough and release acceptance; the automated test is not a manual owner validation or proof of physical coverage.
- Broken or risky: emulator/Compose instability and hardware heartbeat remain unresolved; coverage is a model, not confirmed soil treatment or a rover mission.
- Next: review and use the walkthrough on a disposable installation; preserve real drafts before practicing. Resume TELEM1 diagnosis only when hardware work restarts.
- Do not touch: phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 153 emulator stability preflight

- Done: reviewed Phase 148/152 failures and added a read-only, emulator-only preflight requiring a monitored healthy interval before acceptance. It does not replace or relax the existing post-test health gate. See [Phase 153](phase-153-report.md), D-153-01 and [testing guidance](TESTING.md).
- Verification: nine controlled fake-ADB cases passed, including ANR, crash, unavailable logs, invalid clock, error dialog and physical-serial rejection. A disposable emulator passed a 30-second preflight, then the focused mission recovery test passed `OK (1 test)` in 57.273 s with Android healthy. No app build or full regression ran.
- In progress: diagnose the actual System UI/Google-service ANR causes and assess stability over repeated runs; one quiet interval and passing test are not proof of a fix. Log rollover, clock changes and unavailable device evidence limit the preflight.
- Broken or risky: earlier emulator/Compose failures, physical heartbeat and physical coverage remain unresolved. The preflight waits but neither restarts the emulator nor clears logs or dialogs.
- Next: review the preflight diff and evidence; continue the owner's mission-planning walkthrough or diagnose instability using new evidence. Resume hardware work only when requested.
- Do not touch: phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 152 stopped-process recovery

- Done: added opt-in disposable-emulator instrumentation stages for an unsaved synthetic route and field outline. The host confirmed the app PID vanished after force-stop; a fresh process recovered the draft and explicitly saved it. No production code changed. See [Phase 152](phase-152-report.md) and D-152-01.
- Verification: guarded test APK build/lint succeeded (9 tasks executed, 60 up-to-date). The guard was skipped without its explicit argument. The final enabled verification returned `OK (1 test)` in 27.713 s; no new ANRs, crash lines or error dialog across the test interval. An earlier guarded run passed assertions but had seven background-service ANRs and failed its health gate; startup failures and the first successful unguarded run are retained in the report.
- In progress: owner walkthrough, release acceptance and testing other Android process-loss circumstances. Force-stop is a controlled abrupt stop, not proof of all low-memory, reboot or crash behavior.
- Broken or risky: prior emulator/Compose instability remains unexplained; hardware heartbeat and physical coverage remain unverified. The test stages intentionally skip unless separately enabled and replace synthetic data on a disposable emulator only.
- Next: review the Phase 152 test and evidence; investigate remaining emulator instability or perform the owner's local-planning walkthrough. Resume TELEM1 diagnosis only when hardware work restarts.
- Do not touch: phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 151 editor recovery check

- Done: added a real-activity emulator test creating two unsaved waypoints and a three-vertex outline, closing/reopening the editor, verifying recovered state and explicitly saving it. See [Phase 151](phase-151-report.md) and D-151-01. No production code changed.
- Verification: test APK build/lint passed (10 tasks executed, 59 up-to-date; 27 lint warnings). Assertions passed on both attempts; the first failed the Android health gate due to a Google Play services ANR, and the retry passed with Android healthy. The synthetic screenshot at ignored `app/build/phase151/recovered.png` was reviewed.
- In progress: a separate OS process-death recovery check, owner walkthrough and release acceptance. Closing/reopening the activity creates a fresh editor but does not establish process-death behavior.
- Broken or risky: the screenshot did not establish map rendering, earlier emulator/Compose failures remain open, and hardware heartbeat and physical coverage remain unverified.
- Next: review the test and recovery evidence; plan process-death validation on a disposable emulator if needed, and resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 150 local planning journey

- Done: added and ran a synthetic real-app journey creating two waypoints and a three-vertex field, previewing coverage, saving, exporting GeoJSON and reimporting through Android DocumentsUI. Corrected the stale README heading. See [Phase 150](phase-150-report.md) and D-150-01.
- Verification: final test APK build/lint passed (9 tasks executed, 60 up-to-date; 27 lint warnings). The focused emulator journey passed with Android health gate; its coverage screenshot was reviewed at ignored `app/build/phase150/coverage.png`. The first test attempt timed out on an offscreen lazy-list item and is recorded in the report.
- In progress: owner review, a human-operated walkthrough and release acceptance. The new journey is automated, not a manual demonstration or vehicle test.
- Broken or risky: previewed coverage is modeled, hardware heartbeat and physical field performance remain unverified, and prior emulator/Compose issues remain open.
- Next: review the test and demonstration evidence; perform the owner's manual walkthrough and resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 149 software readiness review

- Done: reviewed the latest software evidence, test-helper diff, hardware history and release/recovery gates; see [Phase 149](phase-149-report.md). Recorded the 21 October Mission Planner title showing ArduRover 4.7.1 on CubeOrangePlus as a historical observation in [hardware integration](hardware-integration.md).
- Verification: inspected current clean baseline `3329b5f`, Phase 148 local logs and 478-test JVM XML summary; no new tests or hardware checks ran. The 211 software Android methods passed across batches/retries, not a single clean run.
- In progress: owner review/teach-back, realistic demo verification, dependency/secret review and validated release/recovery path remain open. README's old “Current uncommitted change” heading is stale.
- Broken or risky: emulator/Compose failures remain unexplained; current Cube heartbeat through T12 and physical coverage remain unverified. No production release or rover control authorization is established.
- Next: review the Phase 149 findings and correct stale README status in a scoped change; resume TELEM1 heartbeat isolation when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-03 — Phase 148 regression continuation

- Done: reconciled 211 software Android test methods against passing instrumentation results across batches and retries; the four physical remote methods were excluded. The interrupted navigation, mission, map and visual batches had failures or stalls that later passed individually or in a healthy retry. See [Phase 148](phase-148-report.md).
- Verification: coverage `OK (18 tests)`, final visual `OK (12 tests)`, keyboard `OK (9 tests)`, large-font map `OK (1 test)` and affected workflows `OK (3 tests)` passed with Android health gates. Final test APK build/lint succeeded (9 executed, 60 up-to-date). Earlier 478 JVM tests were fresh on 2026-11-02. The final synthetic large-font map screenshot was reviewed at ignored `app/build/phase148/large-map-final.png`.
- In progress: owner review and release gates. Passing results came from multiple batches/retries, not one uninterrupted clean suite. The test-only fullscreen education handler was added after a failure capture showed that prompt dimming the map.
- Broken or risky: original Compose snapshot exception and Android System UI/Bluetooth instability remain unexplained; a passing retry is not a root-cause fix. Hardware heartbeat, physical coverage and release acceptance remain open.
- Next: review the test helper diff and recorded failures; resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 148 broader software regression (incomplete)

- Done: a fresh JVM run passed 478 tests; two emulator batches passed 50 telemetry/RC and 27 BLE software tests with Android health gates. See [Phase 148](phase-148-report.md).
- Follow-up: the stalled parameter search test passed on a separate clean emulator userdata image with the Android health gate passing. Its first isolated run had passing assertions but a Google Play services ANR, so that run failed the health gate. The incomplete 42-test batch is not counted as passed.
- In progress: settings/navigation, mission, coverage and map instrumentation remain incomplete; the earlier System UI ANRs and interrupted batch remain recorded.
- Broken or risky: emulator ANRs occurred with both default and software-renderer launch options; the original Compose snapshot exception remains unresolved. Hardware, physical coverage and release gates remain open.
- Next: use a healthy disposable emulator to run the remaining reviewed batches and reconcile counts. Do not infer a parameter-screen defect from the earlier ANRs alone.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 147 emulator retry

- Done: launched the disposable emulator with a temporary four-core setting and ran the affected coverage comparison test three times; all passed. See [Phase 147](phase-147-report.md).
- Verification: the existing installed APKs were reused. Three isolated instrumentation invocations returned `OK (1 test)`; no matching Android error window was observed before runs or afterward. No fresh build, JVM tests or lint ran.
- In progress: original snapshot exception and prior Android freezes remain unexplained. The launch setting and available memory changed together, so their effect cannot be isolated.
- Broken or risky: three passes do not prove long-term emulator stability, physical coverage, hardware communication or release readiness.
- Next: retain the launch-only configuration for further software checks and capture evidence if the exception or Android freeze recurs; resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 146 snapshot exception investigation

- Done: inspected the Phase 145 stack and coverage coroutine path; no definitive cause or code fix established. See [Phase 146](phase-146-report.md).
- Verification: a launcher ANR blocked the first emulator start; after restarts, two comparison test attempts failed with no Compose hierarchy while Android System UI was unresponsive. Neither reproduced the original snapshot exception. Existing APKs were reused; no build, JVM test or lint ran.
- In progress: obtain a healthy disposable emulator and reproduce the original exception before choosing a fix. The Phase 145 retry passed but does not resolve it.
- Broken or risky: emulator System UI/launcher freezes, original intermittent snapshot exception, hardware heartbeat, physical coverage and release gates remain open.
- Next: repeat the affected test on a healthy emulator and compare failure evidence; resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 145 coverage comparison checks

- Done: four selected synthetic coverage tests passed first run; direction comparison passed on one retry after a Compose snapshot threading exception. See [Phase 145](phase-145-report.md).
- Verification: existing app/test APKs were installed on the no-wipe emulator. Headland, sideways error, advisory overlap and overlength input checks passed; the direction check's first failure remains unexplained. The synthetic comparison screenshot in ignored `app/build/phase145/comparison.png` was reviewed.
- In progress: investigate the intermittent direction test exception and broader Android regression; the retry is not a fix.
- Broken or risky: physical field coverage, positioning accuracy, hardware heartbeat and release acceptance remain unverified.
- Next: diagnose the Compose snapshot exception if reproducible, and resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 144 invalid route picker test

- Done: added a disposable-emulator test selecting an invalid route through Android DocumentsUI; it checks the visible error, no import preview, and preservation of a saved route and distinct unsaved edit. See [Phase 144](phase-144-report.md) and D-144-01. Production code is unchanged.
- Verification: final test APK build and lint passed (9 tasks executed, 60 up-to-date; 27 lint warnings), and the focused picker test passed. Earlier fixture and assertion failures are recorded in the report. No matching Android error window was found afterward.
- In progress: owner diff review and broader Android regression.
- Broken or risky: interrupted tests may leave synthetic emulator data. Hardware heartbeat, physical operation and release gates remain open.
- Next: review the test and run broader software regression as needed; resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 143 field coverage verification

- Done: six targeted emulator tests passed for the real planner preview, width/overlap changes, outline invalidation, triangle and concave offline maps, and clearing a selected preview after an outline edit. See [Phase 143](phase-143-report.md).
- Verification: existing Phase 140 APKs were installed without clearing data. Six separate invocations each reported `OK (1 test)`. The synthetic portrait screenshot at ignored `app/build/phase143/coverage-portrait.png` was reviewed; a bounded window check found no Android error dialog.
- In progress: broader software regression and owner review; these checks do not cover every field shape or setting.
- Broken or risky: calculated coverage and modeled gaps are estimates; actual soil coverage, positioning accuracy and physical operation are unverified. Hardware heartbeat and release gates remain open.
- Next: continue risk-based software verification and resume TELEM1 diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 142 route exchange verification

- Done: six targeted emulator tests passed, covering real Android picker export/import for GeoJSON and GPX, cancellation, explicit saving, format round trips and invalid input handling. See [Phase 142](phase-142-report.md).
- Verification: the existing Phase 140 app and test APKs were installed without clearing data. Three instrumentation invocations returned `OK (1 test)`, `OK (1 test)` and `OK (4 tests)`; the final bounded window check found no matching Android error dialog.
- In progress: broader Android regression and owner review. Invalid import preservation was tested at the ViewModel boundary with in-memory storage, not through the system picker.
- Broken or risky: emulator tests do not establish hardware operation, route upload or field accuracy; prior intermittent emulator/MapLibre issues and release gates remain open.
- Next: continue targeted software verification and resume TELEM1 heartbeat diagnosis when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 141 mission planning regression

- Done: four selected mission planning instrumentation checks passed on the no-wipe disposable emulator, covering the local editor save/reopen flow, both waypoint jump paths, and map markers through route edits, rotation and style change. See [Phase 141](phase-141-report.md).
- Verification: the previously built Phase 140 app and test APKs were installed without clearing data; all four invocations reported `OK (1 test)`. The synthetic map screenshot in ignored `app/build/phase141/landscape-hybrid.png` was reviewed. A bounded window check found no Android error dialog after the runs.
- In progress: broader Android regression and owner review; this was not the entire app suite.
- Broken or risky: prior intermittent emulator/MapLibre problems, hardware heartbeat, field accuracy and release gates remain open. The tests use synthetic routes and do not establish physical operation.
- Next: continue software regression according to outstanding risk; resume TELEM1 heartbeat isolation when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 140 local waypoint jump

- Done: Route now accepts a numbered local waypoint, validates it against the current draft, scrolls to that row and marks its stable ID. Keyboard Done and Go share the same jump action. No route edit, persistence, telemetry or vehicle command changed. See [Phase 140](phase-140-report.md) and D-140-01.
- Verification: fresh build/test APK, 478/478 JVM tests and lint passed (zero errors, 27 warnings). Two focused emulator tests passed: the synthetic 250-point, 2× text case covers invalid inputs and first/last jumps; the wide-layout case covers the Go button and separate list offset. Neither emitted a route action. The waypoint-250 screenshot was reviewed in ignored `app/build/phase140/waypoint-250.png`. Two earlier test runs timed out while the keyboard covered the short landscape editor; the report preserves that history.
- In progress: owner diff review and broader Android regression.
- Broken or risky: the visible jump highlight is screen-local and clears when the draft changes. Hardware heartbeat, physical operation, field accuracy and release gates remain open.
- Next: complete the remaining UI regression on a healthy disposable emulator before release; resume TELEM1 heartbeat isolation only when hardware work restarts.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 139 local waypoint removal confirmation

- Done: Route-list Remove now opens a dialog naming the selected waypoint; Cancel/dismiss does not edit, and confirmation emits the existing remove action only while that ID remains present and the draft editable. No hardware, transport, mission transfer, persistence schema or vehicle command change. See [Phase 139](phase-139-report.md) and D-139-01.
- Verification: fresh build/test APK, 478/478 JVM tests and lint passed (zero errors, 27 warnings). After correcting screenshot capture for the dialog's separate window, the focused 2x-text Compose check and real mission-editor save/relaunch check both passed on the no-wipe emulator. The final dialog screenshot was visually reviewed in ignored `app/build/phase139/remove-confirmation.png`. The first screenshot attempt failed and the intermediate screenshot showed the underlying screen; both are recorded in the report.
- In progress: owner diff review and broader software regression. Existing map-workflow removal tests were updated and compiled but not rerun here.
- Broken or risky: prior emulator/MapLibre issues, current Cube heartbeat, physical operation/field accuracy and release gates remain open. No physical phone or hardware test in this phase.
- Next: use a healthy disposable emulator for broader software regression; continue TELEM1 heartbeat isolation only when hardware work resumes.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — current hardware port correction

- Done: operator confirms R12 telemetry lead is currently on Cube TELEM1; separate SBUS/RCIN remains the reported RC path. Updated [hardware record](hardware-integration.md) and README without erasing the older TELEM2 bench evidence. No firmware, parameter, app code or hardware change.
- In progress: read-only live SERIAL1 and Cube heartbeat isolation for the current wiring. The older accepted file lists SERIAL1 MAVLink2/57,600 but does not verify the present live settings.
- Broken or risky: no current valid Cube heartbeat or RC_CHANNELS has been independently demonstrated through T12 Bluetooth in Mama GCS. Wiring continuity, physical safety, speed enforcement and command path are unverified.
- Next: with motor/ESC outputs isolated, check TELEM1-to-R12 UART pins and live SERIAL1 readback, then compare Cube-origin heartbeat at the Cube port and phone side. Keep vehicle commands unavailable.
- Do not touch: saved phone data, Cube/radio parameters, motor outputs or vehicle commands. Commit/push only when requested.

## 2026-11-02 — Phase 138 map gesture timeout comparison

- Done: repeated the existing synthetic planning-map gesture test on the no-wipe Android Studio emulator, alternating baseline and host screenshot attempts; see [Phase 138](phase-138-report.md). No app/test source changes.
- Verification: fresh app/test APK packaging succeeded (79/79 tasks executed). All 12 targeted instrumentation invocations passed. Two captures show synthetic waypoint overlays while the test fixture is active; exact capture/long-press overlap was not established. Bounded checks reported no new ANR/crash indicators or app-error window. Unit, lint and full regression were not run.
- Broken or risky: the earlier Phase 137 phone timeout remains unexplained; this emulator run did not reproduce or fix it. The capture frames did not establish basemap tile rendering. Prior MapLibre crash, emulator startup failures, hardware and release gates remain open.
- Next: if a gesture timeout recurs, timestamp the native gesture and capture on the reproducing device. Continue separate map, hardware and release validation without inferring physical safety from synthetic tests.
- Do not touch: saved phone data, user settings, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 137 configured map phone checks

- Done: two existing synthetic configured-map interaction methods passed on the phone; a planning repeat also passed. See [Phase 137](phase-137-report.md).
- Verification: synthetic map interaction checks passed; an in-memory settled-frame test passed on the phone before and after map recreation, checking both numbered markers and map detail. Build/lint passed (10 tasks executed, 59 up-to-date; 27 warnings). One earlier concurrent-capture long-press attempt timed out; a no-capture retry passed. Post-check found no matching app crash/ANR indicators.
- In progress: investigate the earlier capture-time long-press timeout if it recurs, and complete remaining hardware and release checks.
- Broken or risky: the long-press timeout cause is unknown. The prior intermittent MapLibre crash, emulator ANRs, hardware, field and release acceptance remain open.
- Next: review results and investigate the gesture timeout if reproducible; keep provider credentials and phone data protected.
- Do not touch: saved phone data, user settings, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 136 map recreation test

- Done: added a synthetic map creation, source-query and removal/recreation test using a uniquely created temporary style. See [Phase 136](phase-136-report.md).
- Verification: debug and test APK build and lint passed (10 tasks executed, 87 up-to-date; 27 lint warnings); unit tests were up-to-date. After reconnection, the new synthetic test passed on the phone; a bounded post-check found no matching app crash/ANR indicators.
- In progress: configured-map visual tests and a controlled baseline comparison remain open; the new test does not save routes or settings.
- Broken or risky: the test is not a controlled reproduction of the prior query/teardown race; MapLibre crash, emulator ANRs, hardware and release acceptance remain open.
- Next: review the candidate and remaining checks; do not claim the previous crash fixed without stronger evidence.
- Do not touch: saved phone data, user settings, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 135 MapLibre candidate evaluation

- Done: user approved evaluating MapLibre 13.7.1 with OkHttp 4.12.0; candidate catalog change was prepared for evaluation. See [Phase 135](phase-135-report.md); preserve the pre-existing Phase 134 documents.
- Verification: fresh build, 478/478 unit tests, lint zero errors/27 warnings; debug and release runtime graphs resolve candidate and OkHttp 4.12.0. Four selected synthetic map fixture tests passed on the user phone after a data-preserving update; no app crash/ANR indicators were found in the bounded post-check. Both task emulators had System UI ANRs.
- In progress: selected phone map tests passed; configured-map visual tests and controlled teardown/query baseline comparison remain open. The document-picker test replaces a saved route, so do not run it against user phone data. No baseline crash reproduction or runtime fix evidence exists.
- Broken or risky: emulator startup, earlier MapLibre native crash, network/security review, field and release acceptance remain unresolved. The candidate remains an evaluation, not a release.
- Next: restore Android health, run focused map tests and review candidate before any deployment. Roll back only the catalog entry if directed or needed; preserve existing documents and data.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 134 MapLibre and OkHttp investigation

- Done: reviewed the resolved debug map/network graph, prior crash stack, upstream 13.7.1 notes and repository advisory pages; see [Phase 134](phase-134-report.md).
- Verification: offline Gradle dependency report succeeded. MapLibre 13.6.1 and OkHttp 4.12.0 resolve together; no build, lint, instrumentation, vulnerability scan or hardware tests ran. No dependency or code changes.
- Broken or risky: 13.7.1 describes a feature-query lifecycle race fix that overlaps the saved crash API, but the crash cause and candidate compatibility are unproven. Emulator ANRs, security exposure review, field and release acceptance remain open.
- Next: separately scope and seek specific approval for an isolated MapLibre candidate evaluation; retain OkHttp for that comparison and do not claim a fix without evidence.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 133 dependency warning review

- Done: mapped all 26 Phase 132 version warnings to 15 catalog/wrapper groups, documented roles, risks, priorities and future test plans; see [Phase 133](phase-133-report.md).
- Verification: reconciled the saved lint XML and reviewed current declarations and selected vendor documentation. No fresh build/tests, dependency changes, security scan or hardware checks were performed.
- Broken or risky: advisory/transitive review remains incomplete; MapLibre crash and emulator startup failures are unresolved. Suggested versions are historical lint observations, not approved updates. Field and release acceptance remain open.
- Next: investigate MapLibre/OkHttp compatibility and upstream advisories; separately scope any update and obtain specific approval before changes.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 132 lint warning review

- Done: reviewed the Bluetooth permission attribute and debug landscape fixture; retained both declarations and warnings without suppression. See [Phase 132](phase-132-report.md).
- Verification: fresh Gradle unit tests 478/478, lint zero errors and 28 warnings; 45 tasks executed. No app code, permission, test, dependency or lint changes. Android UI and hardware checks were not run.
- Broken or risky: Android 16 large-screen debug fixture orientation is not verified; Bluetooth beacon filtering and runtime behavior remain hardware-dependent. Emulator ANRs, prior MapLibre crash, field and release acceptance remain open.
- Next: separately review the 26 version warnings and design an adaptive large-screen fixture when prioritized; investigate emulator reliability or use a healthy authorized device.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 131 host and emulator investigation

- Done: checked host resources and emulator acceleration; repeated one no-wipe startup on the Phase 130 emulator. See [Phase 131](phase-131-report.md).
- Verification: the later boot showed a System UI ANR and Bluetooth HCI startup abort, so the map-recovery and document-picker tests were not run. No build, lint or unit checks were run.
- Broken or risky: startup failures persist beyond first boot; cause and prior MapLibre crash remain unproven. Hardware, field accuracy and release acceptance remain open.
- Next: targeted emulator/host profiling or focused tests on a healthy authorized device; retain crash and ANR health gates.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 130 fresh-emulator comparison

- Done: created and observed a separate task-owned API 34 emulator with fresh data and baseline launch settings; see [Phase 130](phase-130-report.md).
- Verification: boot reached launcher and crash buffer was empty, but Android event logs recorded Google Play services and Bluetooth ANRs. Map-recovery and document-picker tests were not run; no build, lint or unit checks were run.
- Broken or risky: startup instability also appeared on fresh emulator data; root cause and prior MapLibre crash remain unproven. Hardware, field accuracy and release acceptance remain open.
- Next: inspect host/emulator evidence or use a healthy authorized test device for the focused tests; keep health checks enabled.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 129 emulator startup investigation

- Done: reviewed earlier errors and observed two no-wipe starts of the task-owned emulator. Both encountered System UI ANRs before focused tests; see [Phase 129](phase-129-report.md).
- Verification: startup crash buffers were empty; Android ANR events and dialogs were recorded. Map and document-picker tests, builds and unit tests were not run in this phase. No app or configuration changes.
- Broken or risky: emulator startup remains unreliable; Bluetooth HCI and MapLibre crash causes remain unproven. Hardware, field accuracy and release acceptance remain open.
- Next: investigate Android/host startup evidence or run focused checks on a healthy authorized device; retain the health gate.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 128 complete software regression

- Done: completed the software regression on a disposable emulator; no application or hardware changes. See [Phase 128](phase-128-report.md).
- Verification: fresh build, 478/478 JVM tests, and all 206 software Android methods passed across 11 healthy batches; lint had 28 warnings and no errors. Four hardware-only methods were excluded. Font setting restored.
- Broken or risky: two earlier emulator startups showed System UI ANR and Bluetooth service error; the successful suite does not prove those or the earlier MapLibre native crash fixed. Hardware, field accuracy and release acceptance remain open.
- Next: investigate recurring emulator failures and review the saved evidence; conduct hardware acceptance separately when available.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 127 emulator investigation

- Done: reviewed prior Android service/MapLibre failure logs; observed two no-wipe cold starts and ran the real map-recovery plus document-picker group after each. See [Phase 127](phase-127-report.md).
- Verification: both targeted runs passed 13/13 tests with healthy Android gates; startup crash and ANR buffers were empty at observation points. Existing APKs were reused; no fresh build, full regression, physical device or production code changes.
- Broken or risky: intermittent Bluetooth HCI startup, System UI/media-provider ANRs and the earlier native MapLibre SIGSEGV remain unexplained. Two clean runs and a 40-second observation period do not establish a repair or prove a cause.
- Next: review saved logs; investigate recurrence with narrowly scoped, privacy-aware emulator diagnostics; separately rerun the complete software gate when appropriate.
- Do not touch: user data, existing emulator contents, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 126 affected-test fixes and grouped reruns

- Done: test-only changes add a bounded real-keyboard refocus and system-screenshot readiness, plus refresh RC synthetic evidence after scrolling. The five earlier failed methods and subsequently observed RC/PWM failures passed in their affected grouped retests. See [Phase 126](phase-126-report.md) and D-126-01.
- Verification: the original affected groups passed 40, 27, 21 and 28 tests with healthy Android gates; the last group used a rebuilt test APK after the separate RC fixture adjustment. Real keyboard screenshots were inspected. App/test builds and lint passed with most tasks up-to-date; the full current inventory was not rerun.
- Broken or risky: prior Android Bluetooth/System UI/media-provider failures and MapLibre native SIGSEGV remain unexplained. An intermediate 28-test run failed a new PWM visibility check, an isolated retest passed, and a subsequent full-group attempt stalled; the final group passed. Emulator startup and sequence reliability are not proven fixed by a healthy rerun. Hardware and release gates remain open.
- Next: review test-only retry behavior and evidence; separately rerun the complete software gate and investigate emulator/MapLibre root causes.
- Do not touch: existing emulator data, user phone data, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 126 continued on fresh emulator

- Done: fresh emulator restarted and the 206-method software Android inventory ran across batches and retries. All 206 methods emitted a passing status at least once, including isolated retests; see [Phase 126](phase-126-report.md).
- Verification: fresh JVM 478/478, debug builds and lint passed (28 warnings). The grouped Android regression was not clean: five UI tests failed then passed individually; the document-picker batch also had an Android media-provider ANR, and one navigation batch was interrupted by ADB before a healthy 11-test rerun. Some passing method statuses occurred within an unhealthy batch.
- Broken or risky: no clean full grouped Android acceptance; prior MapLibre native crash, Android system-service instability, grouped test timeouts, physical hardware telemetry and field/release acceptance remain open.
- Next: investigate grouped planner, keyboard, document-picker and Android media-service reliability; reproduce on a healthy emulator without weakening assertions, then rerun the affected sequence and full gate.
- Do not touch: user phone data, existing emulator data, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 126 regression blocked by emulator startup

- Done: fresh JVM, debug APK and lint build passed; current Android inventory reviewed. See [Phase 126](phase-126-report.md).
- Verification: 478 JVM tests passed with no skips; 97 Gradle tasks executed and lint had 28 warnings. No Android test batch began: repeated system-service errors and ANRs failed the emulator health precheck, including on a new isolated AVD.
- In progress: restore a healthy Android emulator environment and rerun all 206 software Android methods; four physical-only methods remain excluded.
- Broken or risky: Android software regression incomplete; prior native MapLibre crash remains unexplained, and hardware, field accuracy and release gates remain open.
- Next: diagnose the Android Bluetooth/System UI startup failures without dismissing dialogs, then rerun the software inventory with healthy gates.
- Do not touch: old emulator data, user phone data, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 125 map-test stability

- Done: ran the affected 27-test group three consecutive times on the disposable emulator; all passed with healthy Android gates. See [Phase 125](phase-125-report.md).
- Verification: three runs of 27 tests, no recorded failures, skips, crashes or ANRs; build verification succeeded with 79 tasks up-to-date. The original emulator font setting remained unset. No application code changed.
- Broken or risky: the earlier native MapLibre SIGSEGV remains unexplained; three healthy repetitions do not prove it cannot recur. Full current software regression after the Phase 124 test changes, physical telemetry, real field accuracy and release gates remain open.
- Next: review the stability evidence; separately scope full software regression or physical hardware acceptance.
- Do not touch: user phone data, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-31 — Phase 124 grouped-test repair and retest

- Done: test-only synchronization refreshes simulated position, waits for real screenshots and rendered coverage pixels, and waits for a MapView frame before dense source queries. Existing assertions remain. See D-124-01 and the follow-up in [Phase 124](phase-124-report.md).
- Verification: test APK and lint builds succeeded; most Gradle tasks were up-to-date. The original affected groups passed 27 and 17 tests respectively with healthy Android gates on the disposable emulator. Cyan coverage line and invalid-coordinate screenshots were visually inspected.
- Broken or risky: previous native MapLibre SIGSEGV remains unexplained; the guard and one grouped pass do not prove it cannot recur. Two startup System UI freezes and an unhealthy grouped run with System UI/Google services ANRs occurred before the passing run. Full current software suite was not rerun after this test-only revision; hardware and release gates remain open.
- Next: review the test-only changes and evidence; further stress or full regression should be scoped separately. Preserve original failure logs.
- Do not touch: user phone data, hardware, parameters or vehicle commands. Commit/push only when requested.

## 2026-10-30 — Phase 124 full software regression

- Done: reviewed the Android inventory and ran all 206 software methods on a disposable emulator, separating actual normal and 2x Android font tests. All 206 passed at least once, including isolated retests. See [Phase 124](phase-124-report.md).
- Verification: 478 fresh JVM tests passed; debug APKs and lint succeeded with 28 warnings and 97 Gradle tasks executed. The uninterrupted emulator run was not clean: two map assertions failed, the app crashed in a MapLibre native source-feature query, and a coordinate-test screenshot returned null after restart. Each affected test passed individually; failures and crash remain open evidence.
- In progress: investigate the grouped-run map crash, map assertion failures and screenshot reliability; passing isolated retries do not establish sequence stability.
- Broken or risky: no clean full-sequence Android acceptance, full device/locale coverage, provider outage validation, Cube heartbeat, physical field accuracy or release gate.
- Next: inspect saved crash/assertion logs and reproduce the sequence before proposing a scoped fix; preserve all test assertions.
- Do not touch: user phone data, hardware or vehicle commands. Commit/push only when requested.

## 2026-10-30 — Phase 123 enlarged-text header

- Done: at large system font on wide screens, the header shows the full workspace title and moves the rover selector into the existing menu; normal wide layout is retained. See [Phase 123](phase-123-report.md) and D-123-01.
- Verification: Gradle unit-test, app/test APK and lint tasks succeeded (27 executed, 70 up-to-date). Actual 2x header and one/two/three-marker portrait/landscape map tests passed on a healthy emulator; two normal-font checks also passed. The relocated selector dialog also passed a fresh targeted test; screenshots reviewed. A prior two-row map regression, a system-service ANR and font-restoration retry are recorded.
- In progress: owner review of the diff and the extra menu tap to select a rover.
- Broken or risky: untested screen sizes, languages and physical devices, full Android regression, provider outages, prior native MapLibre crash, Cube heartbeat, field accuracy and release gates remain open.
- Next: human review; separately scope additional accessibility or hardware acceptance.
- Do not touch: user phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 122 system-font mission fit

- Done: large-text planning fit padding adapts to short map dimensions, preventing tested landscape route markers from overlapping. Actual Android 2x font setting and real mission activity tested; normal-text behavior checked. See [Phase 122](phase-122-report.md), D-122-01 through D-122-03.
- Verification: 478 fresh JVM tests, app/test builds and lint passed. Actual 2x one/two/three-point portrait and landscape test, normal-scale control test and three map regressions passed with healthy emulator gates. Screenshot review confirmed separation. Original emulator font setting restored to unset; earlier test-navigation failure, overlapping screenshot, restoration retry and startup ANRs are retained.
- In progress: human review of the uncommitted diff and map-fitting trade-off.
- Broken or risky: landscape workspace title truncates at 2x font (`Pl...`); full Android regression, other device/font configurations, provider outages, prior native MapLibre crash cause, hardware telemetry and physical accuracy remain unverified.
- Next: review the fit change and evidence, then address landscape title truncation or pursue separately scoped real-device/hardware acceptance.
- Do not touch: user phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 121 large-text map fitting

- Done: at font scale >= 1.8 planning map controls start collapsed and close after Fit draft, keeping the route clear and avoiding excessive right-inset zoom-out. See [Phase 121](phase-121-report.md), D-121-01 and D-121-02.
- Verification: 478 fresh JVM tests, app/test builds and lint passed. Two constrained-map emulator tests passed for one/two/three points and 2x text in both fixture shapes and control modes; three normal/large-text coverage and map-dialog regressions passed. Reviewed screenshots; earlier overlapping-marker failures and Android startup ANRs remain documented.
- In progress: review the uncommitted diff and the additional-tap/auto-collapse behavior.
- Broken or risky: actual device/system font scaling, smaller viewports, provider outages, full Android regression, native MapLibre crash cause, hardware telemetry and physical coverage remain unverified.
- Next: human review and, when available, real-device accessibility and hardware acceptance.
- Do not touch: user phone data, vehicle hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 120 targeted emulator retest passed

- Done: Fit draft reserves the measured width of its map controls; real mission editor tests cover add, edit, reorder, remove, portrait/landscape fit and style change. See [Phase 120](phase-120-report.md) and decisions D-120-01 through D-120-03.
- Verification: 478 fresh JVM tests and app/test build/lint passed. Three targeted emulator tests passed after a test-side frame guard; the stricter workflow passed again, and portrait and Hybrid screenshots show numbered markers clear of controls. Earlier hidden marker, startup ANRs, native test-query crash and early black screenshot are retained in the report.
- In progress: review the uncommitted diff; native MapLibre crash cause is not fully established despite the guarded passing retest.
- Broken or risky: full Android regression, tiny viewports/large fonts, provider outages, hardware heartbeat, physical field accuracy and release gates remain unverified.
- Next: human review of the fit behavior and evidence; separately plan any broader device or hardware acceptance.
- Do not touch: user phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 120 mission fit fix awaiting emulator retest

- Done: real-editor test exposed a portrait waypoint hidden under map controls; implemented measured control-width fit padding and updated the existing camera expectation. See [Phase 120](phase-120-report.md), D-120-01 and D-120-02.
- Verification: 478 fresh JVM tests, app/test APK builds and lint passed. Initial Android workflow failed before the fix; the Android test did not run against the fix because repeated emulator startups hit System UI ANRs or a snapshot timeout.
- In progress: the production fit change, edited workflow, rotation/style behavior and related map dialog require a healthy emulator retest and screenshot review.
- Broken or risky: no visual/runtime acceptance of this fix; narrow layouts and large text remain unverified. Hardware heartbeat, physical coverage and release gates remain open.
- Next: follow the exact targeted emulator tests in the Phase 120 report; investigate any failures rather than weakening assertions.
- Do not touch: user phone data, physical hardware, parameters or commands. Do not commit/push without explicit request.

## 2026-10-30 — Phase 119 configured-map visual follow-up

- Done: replaced the immediate configured-map screenshot with checks for rendered label features, marker pixels and nonblack map pixels, retaining the previous source assertions. No production map behavior changed.
- Verification: the revised configured-style test passed on the disposable emulator, with both numbered markers visible in initial, edited and Hybrid images; see [Phase 119](phase-119-report.md) for commands, evidence and prior black screenshots. Some Hybrid edge imagery remains low-resolution.
- In progress: provider availability and full-resolution tile settlement on other devices are not established.
- Broken or risky: emulator startup can freeze; full Android regression, Cube heartbeat, physical field accuracy and release gates remain unverified.
- Next: review the evidence and uncommitted Phase 119 diff; separately address any further map/provider or hardware acceptance requirements.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 119 waypoint source synchronization

- Done: added separate offline-circle and configured-style circle/label checks for synthetic route add, edit, reorder, remove, clear and style reload; no production behavior changed. See [Phase 119](phase-119-report.md) and D-119-01.
- Verification: both new instrumentation cases passed together; the existing offline two-marker pixel regression passed separately. App and test APK builds and lint succeeded; JVM tests were up-to-date, not rerun.
- In progress: configured-style screenshot captured a black map, so source-query success does not establish visible numbered labels or tiles. Investigate on a settled configured style before claiming visual acceptance.
- Broken or risky: an initial System UI ANR blocked instrumentation; a clean restart and test-package reinstall recovered it. Full Android regression, Cube heartbeat, physical coverage and release gates remain unverified.
- Next: independently investigate the black configured-map capture and check visible numbered markers after edits/reload; keep offline and online evidence separate.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 118 waypoint source fix

- Done: separated waypoint circle and label GeoJSON sources so a glyphless style no longer hides the tested circles. See [Phase 118](phase-118-report.md), D-118-04 and D-118-05.
- Verification: original two-marker test passed; three related map/mission checks passed; final marker/style-reload batch passed both after a fresh synthetic telemetry fixture update. 478 JVM tests passed; app/test builds and lint succeeded. Earlier failed attempts remain recorded.
- In progress: labels still require glyphs; only one configured-map screenshot and local-style scenarios were reviewed. Full landscape tile settling and broader provider availability remain unverified.
- Broken or risky: emulator startup ANRs, full Android regression, intermittent menu failure, Cube heartbeat, physical coverage and release gates remain unverified.
- Next: review the source split and test evidence, then broaden map/provider testing on a stable emulator as needed.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 118 waypoint geometry comparison

- Done: compared original and offset-longitude synthetic route geometry on the disposable emulator. See [Phase 118](phase-118-report.md) and D-118-03.
- Verification: both marker checks failed with empty local point-source queries; Android health was clear during that batch. The independent-source follow-up was blocked by an emulator System UI ANR.
- In progress: the original test remains failed and the cause is unknown; the geometry comparison did not identify a fix.
- Broken or risky: emulator startup, local/online marker behavior, full Android regression, hardware telemetry and physical coverage remain unverified.
- Next: inspect the local source against an independent source and representative style on a stable emulator, then fix the established cause and rerun the original assertion.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 118 source comparisons

- Done: ran failure-preserving local-style comparisons after recovering an emulator session. See [Phase 118](phase-118-report.md) and D-118-02.
- Verification: original marker test continued to fail with empty point-source queries after hiding/removing labels and replacing point features. Health gate reported no new errors during those tests. A nonvertical geometry comparison was blocked by a later emulator ANR and removed without changing the failed assertion.
- In progress: waypoint-source/rendering cause remains unknown; no production fix or passing retest yet.
- Broken or risky: local style lacks glyphs, emulator startup is unreliable, online map behavior and physical hardware remain unverified.
- Next: test geometry and a representative style on a stable disposable emulator, identify the cause, then repair and rerun focused regression.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 118 failed-test follow-up blocked

- Done: prepared and built a failure-preserving local-style comparison; it was removed after the emulator blocked execution. See [Phase 118](phase-118-report.md) and D-118-02.
- Verification: diagnostic test APK build passed; neither retry ran instrumentation because both emulator starts had System UI ANRs, and the runner refused the error dialog.
- In progress: the existing offline marker test remains failed; the empty point-source cause and glyph hypothesis remain unverified.
- Broken or risky: emulator reliability, landscape marker rendering, online map tiles, full Android regression, Cube heartbeat and physical coverage remain unverified.
- Next: use a healthy disposable emulator to run the retained test and compare a representative style; preserve the earlier failures and avoid weakening the assertion.
- Do not touch: phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 118 diagnostic follow-up

- Done: captured the failed offline landscape test and checked its projected positions and waypoint source. See [Phase 118](phase-118-report.md).
- Verification: diagnostic test failed again with an empty queried waypoint source; its screenshot shows the route line without visible circles. Android health was clear during the test, though startup service ANRs occurred. A later label-layer experiment was blocked by an Android ANR and removed without changing the original assertion.
- In progress: determine why the local-style point source is empty; the lack of glyphs is only a hypothesis. The configured online style has not been compared.
- Broken or risky: no verified landscape marker rendering or online provider tiles; emulator reliability, full Android regression, Cube heartbeat and physical coverage remain unverified.
- Next: use a stable disposable emulator to distinguish local style/glyph behavior from app rendering, then fix and rerun the failed test and regression.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 118 landscape map investigation incomplete

- Done: added an independent offline-style landscape route test and failure diagnostics; no production code changed. See [Phase 118](phase-118-report.md) and D-118-01.
- Verification: test APK built; first test reached camera idle and projected separation, then failed its two-marker pixel check with Android healthy. Diagnostic revision built but did not run because two later emulator starts showed System UI ANRs.
- In progress: rerun diagnostics on a stable disposable emulator and determine whether the original failure is rendering, projection, occlusion or test sampling.
- Broken or risky: no fully verified landscape map or online provider tiles; full Android regression, prior intermittent menu failure, Cube heartbeat and physical coverage remain unverified.
- Next: inspect failure screenshot and coordinates, fix the established cause and run the targeted regression without weakening assertions.
- Do not touch: saved phone data, physical hardware, parameters or commands. Commit/push only when requested.

## 2026-10-30 — Phase 117 mission test follow-up

- Done: the revised landscape route-pixel test passed on the isolated emulator. See [Phase 117](phase-117-report.md) and D-117-01.
- Verification: targeted mission test passed (1) with no new crash/ANR in the health gate; prior mission and coverage tests also passed. The new screenshot shows overlapping route markers on a blank-looking basemap.
- In progress: confirm the fully rendered landscape route and basemap after camera and tile loading; the pixel heuristic alone does not establish this.
- Broken or risky: emulator stability and earlier Android ANRs remain unresolved; full Android regression, intermittent menu failure, Cube heartbeat and physical coverage remain unverified.
- Next: diagnose capture timing/map rendering with independent evidence, preserving all failures and user data.
- Do not touch: saved phone data, physical hardware, parameters or vehicle commands. Commit/push only when requested.

## 2026-10-30 — Phase 117 mission visual review incomplete

- Done: original mission and coverage emulator tests passed and portrait/landscape screenshots were reviewed; coverage diagrams were visible. Added a test-only route-render check for landscape capture. See [Phase 117](phase-117-report.md) and D-117-01.
- Verification: original tests passed with healthy gate; revised test APK and lint passed after correcting a dp/pixel compilation error. The revised test was blocked by emulator startup ANRs and a Bluetooth crash and has not run.
- In progress: verify the revised test and inspect its landscape screenshot on a stable emulator. Original landscape map capture was blank; its cause is unconfirmed.
- Broken or risky: full Android regression, intermittent menu failure, Cube heartbeat, real coverage accuracy and release gates remain unverified.
- Next: restore a healthy disposable emulator without dismissing errors or wiping data; run the revised mission test and investigate failures.
- Do not touch: saved phone data, physical hardware, parameters or vehicle commands. Commit/push only when requested.

## 2026-10-29 — Phase 116 emulator follow-up

- Done: all eleven previously excluded data-changing methods passed on the isolated synthetic emulator after using 3 GB RAM and four CPU cores, without concurrent Gradle work. See [Phase 116](phase-116-report.md) and D-116-02.
- Verification: four health-gated batches passed 4, 3, 2 and 2 tests, with zero newly observed crash/ANR events in each. Settings screenshot was reviewed; the mission screenshot was obscured by an Android full-screen notice.
- In progress: emulator resource tuning worked for this run; the earlier ANRs' exact cause and long-term stability remain unproven.
- Broken or risky: full current Android regression, intermittent menu failure, Cube heartbeat and release gates remain unverified.
- Next: review the test evidence; use a stable disposable emulator for broader software coverage and separately resume hardware diagnosis when evidence is available.
- Do not touch: saved phone data, physical hardware, firmware, parameters or vehicle commands. Commit/push only when requested.

## 2026-10-29 — Phase 116 emulator testing incomplete

- Done: reconciled the eleven excluded methods and reviewed their storage/file side effects. See [Phase 116](phase-116-report.md) and D-116-01.
- Verification: both APK build tasks were up to date. Three task-started emulator attempts encountered Android ANRs; the health gate refused instrumentation on the fresh AVD. None of the eleven methods ran.
- In progress: Phase 116 awaits a stable disposable emulator; do not treat startup or APK installation as a test pass.
- Broken or risky: full Android regression, the intermittent menu failure and Cube heartbeat remain unverified. Startup and error evidence is in ignored build output and may disappear on clean.
- Next: fix or replace the emulator environment without wiping user data, then run the listed methods under the health gate and record results.
- Do not touch: saved phone data, physical hardware, firmware, parameters or vehicle commands. Commit/push only when requested.

## 2026-10-29 — Phase 115 menu investigation

- Done: added isolated repeated menu navigation checks, with no production behavior change. See [Phase 115](phase-115-report.md) and D-115-01.
- Verification: test APK build and lint succeeded; phone fixture passed 12 cycles each in portrait and landscape, and the formerly failing Foundation flow passed twice. The earlier failure remains recorded.
- In progress: the original intermittent failure was not reproduced and its cause remains unknown; passing repetitions do not prove it cannot recur.
- Broken or risky: eleven phone tests that mutate user data remain excluded; full Android regression and the Cube heartbeat remain unverified.
- Next: capture popup and rotation evidence if the failure returns; run excluded tests only in a disposable environment and resume hardware diagnosis with new evidence.
- Do not touch: saved user data, physical hardware, parameters or command paths. Commit/push only when requested.

## 2026-10-29 — Phase 114 header screenshot investigation

- Done: confirmed the landscape fixture header overlay follows visible Android status icons; the targeted light screenshot now temporarily hides the status bar. No production UI was changed. See [Phase 114](phase-114-report.md) and D-114-01.
- Verification: two comparison tests passed on the phone; the targeted Foundation test failed once on missing `menu-more`, then passed on retry with a clear landscape screenshot. Android test build and lint succeeded; JVM tests and production assembly were up to date.
- In progress: the first navigation failure is unexplained; portrait screenshots showed system icons even when insets reported hidden. Live production light theme was not checked.
- Broken or risky: eleven data-mutating phone tests remain excluded; complete Android regression and Cube heartbeat remain unverified.
- Next: investigate navigation failure if it recurs, run excluded checks only in a disposable environment, and resume heartbeat diagnosis when hardware evidence is available.
- Do not touch: saved user data, physical hardware, live parameters or command paths. Commit/push only when requested.

## 2026-10-29 — Phase 113 phone UI repairs

- Done: mobile workspace titles can wrap; the waypoint hint test scrolls its lazy list explicitly; the marker test waits for rendering without lowering white/purple thresholds. See [Phase 113](phase-113-report.md) and D-113-01.
- Verification: 478 JVM tests passed; debug and test APKs built; all 3 formerly failing tests plus 2 related layout checks passed on the user's phone, with clean observed health and synthetic screenshots reviewed. Lint passed (report task up-to-date).
- In progress: none for these three checks; preserve Phase 112's original failures and other uncommitted documentation.
- Broken or risky: eleven phone tests remain excluded by user request; broader Android regression and real Cube heartbeat remain unverified. Larger titles take more vertical space; the synthetic landscape settings capture had undiagnosed top-label artifacts. No hardware/safety claim follows from these checks.
- Next: review the full diff and test evidence; run excluded tests only in a safe disposable environment and continue hardware diagnosis separately.
- Do not touch: saved user data, physical hardware, live parameters, command paths or unrelated work. Commit/push only when requested.

## 2026-10-29 — Phase 112 phone software follow-up

- Done: with user approval, updated the phone app and test APK in place. Ran 182 distinct non-hardware software methods; 179 passed at least once. Six interrupted freshness/foundation checks and the RC expiry check passed on retry. See [Phase 112](phase-112-report.md) for all failures and evidence.
- In progress: 3 phone checks remain unresolved: home-marker white-pixel assertion/map retry, waypoint hint visibility and enlarged workspace title ellipsis. Eleven tests were not run because they temporarily replace saved routes or preferences; user chose to keep phone data unchanged.
- Broken or risky: the prior full emulator suite remains incomplete; synthetic phone results do not verify Cube telemetry, source authenticity or hardware safety. Test screenshots and a synthetic GeoJSON remain on the phone.
- Next: investigate the three phone failures and use a stable disposable environment for data-mutating tests; do not assume retries erase failed runs.
- Do not touch: saved user data, physical hardware, live parameters, outbound commands or unrelated work. Commit/push only when requested.

## 2026-10-29 — Phase 112 software regression incomplete

- Done: inventoried 44 software Android classes (193 declared tests), excluded the 4 physical BLE tests, reviewed emulator-only storage and existing map-provider side effects. Fresh JVM rerun: 478 tests passed; debug build and lint checks passed with tasks up-to-date. See [Phase 112](phase-112-report.md) and D-112-01.
- In progress: Android software regression has not started; the health-gated runner refused a System UI ANR dialog and later startup also recorded an ANR. Three no-wipe emulator boot attempts and logs are recorded; task-started emulator stopped.
- Broken or risky: no current full Android suite result; synthetic/unit results do not verify physical telemetry or safety. Hardware team's heartbeat investigation remains open.
- Next: restore a stable emulator environment, rerun the inventoried non-hardware batches and record all failures, skips and Android health.
- Do not touch: physical hardware, app data, live parameters, outbound commands or unrelated work; do not dismiss ANR dialogs or wipe data to force acceptance. Commit/push only when requested.

## 2026-10-29 — Phase 111 independent multi-source checks

- Done: added independent MAVLink 1/2 source fixtures and tests for pre-heartbeat rejection, system/component filtering and fresh-session selection. See [Phase 111](phase-111-report.md) and D-111-01.
- Verification: 478 JVM tests passed; Android test APK built; 3 targeted emulator tests passed, Android healthy and four connection panels visually reviewed. Production debug assembly up-to-date; lint passed (report task up-to-date).
- In progress: none in this phase.
- Broken or risky: simulated source IDs do not establish sender authentication or the physical Cube-to-phone heartbeat. Hardware-team investigation remains open.
- Next: review the test diff; resume hardware localization when the team has evidence.
- Do not touch: physical hardware, live parameters, outbound commands, user data or unrelated work. Commit/push only when requested.

## 2026-10-29 — Phase 110 independent radio status checks

- Done: added independent MAVLink 1/2 radio fixtures and parser/Classic-path tests distinguishing radio-only evidence from a separately received vehicle heartbeat. See [Phase 110](phase-110-report.md) and D-110-01.
- Verification: 477 JVM tests passed; Android test APK built; 14 targeted emulator tests passed with Android healthy and four synthetic panels visually reviewed. Production debug assembly up-to-date; lint passed (report task up-to-date).
- In progress: none in this phase.
- Broken or risky: synthetic fixtures do not confirm physical Cube-to-phone forwarding or trusted identity. The hardware team is investigating the missing Cube heartbeat.
- Next: review the test and documentation diff; resume read-only hardware localization when the team has evidence.
- Do not touch: physical hardware, live parameters, outbound commands, user data or unrelated work. Commit/push only when requested.

## 2026-10-29 — Phase 109 independent MAVLink fixtures

- Done: added synthetic PyMAVLink 2.4.49 MAVLink 1/2 golden vectors and parser/Classic-path tests for heartbeat, RC, system status, truncation and corruption. See [Phase 109](phase-109-report.md) and D-109-01.
- Verification: 476 JVM tests passed; Android test APK built; 2 targeted emulator tests passed, Android healthy and both panels visually reviewed. Production debug assembly up-to-date; lint passed (report task up-to-date).
- Broken or risky: fixtures do not verify the physical Cube-to-phone heartbeat, sensor accuracy or source authentication; hardware-team investigation remains open.
- Next: review these uncommitted test and documentation changes; investigate the physical telemetry path when hardware is available.
- Do not touch: hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.

## 2026-10-29 — Phase 108 synthetic Classic receive path

- Done: added test-only synthetic MAVLink integration through the Classic parser, session, selected-source routing, repository, assessment and connection panel, including expiry, recovery and reconnect. See [Phase 108](phase-108-report.md) and D-108-01.
- Verification: 473 JVM tests passed; Android test APK built; 2 targeted emulator tests passed with Android healthy and live/stale screenshots reviewed. Production debug app build was up to date; lint passed (report task up-to-date).
- Broken or risky: synthetic frames do not prove physical Cube-to-phone heartbeat, source authentication, sensor accuracy or safety; the five-second window is diagnostic only.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, commands, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 107 Classic battery-summary receipt timing

- Done: the Classic connection check uses elapsed current-session SYS_STATUS battery-summary sample and accepted SYS_STATUS evidence. Separate battery display and per-pack policies are unchanged. See [Phase 107](phase-107-report.md) and D-107-01.
- Verification: 472 JVM tests passed; both debug APKs built; 6 targeted emulator checks passed with Android healthy and stale screenshot reviewed. Initial lint passed; 472 unit tests and lint passed again after strengthening the pack-isolation test (lint report task up-to-date).
- Broken or risky: the five-second window is diagnostic only; message receipt does not establish battery health, source identity or hardware safety.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 106 Classic system-status receipt timing

- Done: the Classic connection check uses elapsed current-session system-status sample and accepted SYS_STATUS evidence. The separate battery check retains its calendar-time policy. See [Phase 106](phase-106-report.md) and D-106-01.
- Verification: 470 JVM tests passed; both debug APKs built; 6 targeted emulator checks passed with Android healthy and stale screenshot reviewed. Lint passed (report task up-to-date).
- Broken or risky: the five-second window is diagnostic only; message receipt does not establish sensor health, source identity or hardware safety.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 105 Classic Rover HUD receipt timing

- Done: the Classic connection check uses elapsed current-session Rover HUD sample and accepted VFR_HUD evidence. Other measurement checks retain their existing policies. See [Phase 105](phase-105-report.md) and D-105-01.
- Verification: 467 JVM tests passed; both debug APKs built; 6 targeted emulator checks passed with Android healthy and stale screenshot reviewed. Lint passed (report task up-to-date).
- Broken or risky: the five-second window is diagnostic only; message receipt does not establish speed, movement, source identity or hardware safety.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 104 Classic GPS receipt timing

- Done: the Classic connection check uses elapsed current-session GPS sample and accepted GPS_RAW_INT evidence, including messages reporting no fix. Other measurement checks retain their existing policies. See [Phase 104](phase-104-report.md) and D-104-01.
- Verification: 464 JVM tests passed; both debug APKs built; 6 targeted emulator checks passed with Android healthy and stale screenshot reviewed. Lint passed (report task up-to-date).
- Broken or risky: the five-second window is diagnostic only; message receipt does not establish a GPS fix, accuracy, source identity or hardware safety.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 103 Classic attitude receipt timing

- Done: the Classic connection check uses elapsed current-session attitude sample and accepted ATTITUDE evidence. Other measurement groups retain their existing policies. See [Phase 103](phase-103-report.md) and D-103-01.
- Verification: 461 JVM tests passed; both debug APKs built; 5 targeted controlled-clock emulator tests passed with Android healthy and stale screenshot reviewed. Lint passed (report task up-to-date); two real-clock screen/RC regressions passed with Android healthy.
- Broken or risky: the five-second window is diagnostic only. Message receipt does not verify sensor accuracy, source identity or hardware behavior.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, commands, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 102 Classic position receipt timing

- Done: the Classic connection check uses elapsed current-session position and accepted GLOBAL_POSITION_INT receipt evidence. Other measurement groups retain calendar-time checks. See [Phase 102](phase-102-report.md) and D-102-01.
- Verification: 458 JVM tests passed; both debug APKs built. First emulator run passed 8/9; the existing RC freshness test timed out waiting for initial FRESH, while the new position test passed. The exact RC test passed 1/1 on retry with Android healthy; lint passed (report task up-to-date).
- Broken or risky: the five-second window is a diagnostic, not a failsafe. Receipt does not verify GPS fix, position accuracy, source identity or hardware behavior.
- Next: review the diff and investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 101 PWM output timing

- Done: PWM display uses elapsed selected-source heartbeat and per-port receipt evidence; stale, missing or inconsistent timing hides values. See [Phase 101](phase-101-report.md) and D-101-01.
- Verification: 456 JVM tests and 12 targeted emulator tests passed; debug APKs built and stale-port screenshot inspected. The first unit-test compilation failed on a missing assertion import, corrected on rerun. Lint passed.
- Broken or risky: the five-second window is a diagnostic, not a physical failsafe. Emulator tests do not verify hardware, deep sleep, source identity or PWM-to-actuator mapping.
- Next: review the diff; investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: physical hardware, live parameters, command paths, persistent user data or unrelated work. Commit/push only when requested.


## 2026-10-29 — Phase 100 RC activity timing

- Done: RC activity observation now uses elapsed session, selected heartbeat and accepted RC evidence, retaining bounded historical ranges on interruption. PWM timing is unchanged. See [Phase 100](phase-100-report.md) and D-100-01.
- Verification: fresh 454 JVM tests passed; both debug APKs built; eight targeted emulator checks and Android health gate passed, with light/dark screenshot review; lint passed (report task up-to-date).
- Broken or risky: five-second timeout is diagnostic only; duplicate samples within one elapsed millisecond remain indistinguishable. Physical radio, RC input, deep sleep and safe operation are not verified.
- Next: review the phase diff; investigate the separate Cube-to-phone heartbeat path with the hardware team when available.
- Do not touch: hardware controls, live parameters, unrelated work or Git history. Commit/push only when requested.


Read this first, then the [project instructions](../AGENTS.md). Keep the newest session first; put detailed chronology in the linked phase report. Update status when evidence changes, without removing earlier failed-run evidence.

## 2026-10-29 — Phase 99 RC input display timing

### Done

- The RC input panel uses elapsed current-session, selected-heartbeat, RC sample and accepted-observation evidence before displaying channel values. PWM and the RC activity recorder retain their existing calendar-time policies. See [Phase 99](phase-99-report.md).

### In progress

- Phase 99 publication was requested; check Git for current commit and remote status. Fresh JVM run passed 452/452; debug builds and lint passed. Emulator retry passed 5/5 with a controlled RC clock; a separate actual RC timer check passed 1/1. The initial 4/5 run and test-only changes after lint are documented in the phase report.

### Broken or risky

- Five seconds remains an unverified diagnostic threshold. Receipt does not establish physical stick movement, calibration, wiring, vehicle identity or safety. PWM, RC activity and other measurement timing remain calendar-dependent; hardware and sleep/wake are unverified.

### Next

- Review the phase report and outstanding hardware evidence before field use.

### Do not touch

- Physical operation, Cube/radio settings, command paths, persistent user data and unrelated work remain outside this phase.

## 2026-10-28 — Phase 98 Classic RC receipt timing

### Done

- Classic RC_CHANNELS receipt requires independent current-session elapsed times for the RC sample and accepted selected-autopilot observation. The RC input measurement label uses the same evidence. Other Classic measurement groups remain calendar-based. See [Phase 98](phase-98-report.md).

### In progress

- Phase 97 and 98 publication was requested; check Git for current commit and remote status. Fresh JVM run passed 449/449; debug builds and lint passed; offline emulator passed 4/4. Phase 97 was uncommitted when Phase 98 began; its temporary recovery copy is identified in the phase report.

### Broken or risky

- Five seconds is an unverified diagnostic threshold. Fresh RC receipt does not establish stick movement, SBUS wiring, calibration, physical safety or trusted identity. Other Classic measurement groups and separate RC/PWM screens retain calendar-time behavior; hardware and sleep/wake remain unverified.

### Next

- Review both uncommitted phases and outstanding hardware evidence before field use.

### Do not touch

- Physical operation, Cube/radio settings, command paths, persistent user data and unrelated work remain outside this phase.

## 2026-10-28 — Phase 97 Classic elapsed receive evidence

### Done

- Classic session, byte, decoded-message and selected-heartbeat checks now use volatile elapsed receipt times, including the Classic evidence capture. Measurement and RC freshness remain calendar-based and are labeled accordingly. See [Phase 97](phase-97-report.md).

### In progress

- Fresh JVM run passed 447/447; build and lint passed. After a test-only addition, the targeted Classic controller suite passed 4/4. Emulator retry passed 3/3 after an outdated exact-text expectation was corrected; the initial 2/3 run remains in the phase report. Changes are uncommitted.

### Broken or risky

- Five seconds is an unverified diagnostic window. Millisecond timing is not a unique session identity, authentication, vehicle health or physical-safety proof. Measurement and RC freshness, other reports, hardware telemetry and device sleep/wake remain unverified or clock-dependent.

### Next

- Review the phase report and outstanding hardware evidence before field use; consider separately migrating measurement and RC freshness from calendar time.

### Do not touch

- Physical operation, Cube/radio settings, command paths, persistent user data and unrelated work remain outside this phase.

## 2026-10-28 — Phase 96 battery report freshness

### Done

- Telemetry report snapshots include elapsed-based system-summary and bounded per-pack receipt freshness; no battery values are exported. Existing calendar ages are labeled as clock-dependent. See [Phase 96](phase-96-report.md).

### In progress

- Phase 96 publication was requested; check Git for current commit and remote status. Fresh JVM run passed 442/442; build and lint passed; offline emulator passed 3/3. See the phase report for exact commands and evidence.

### Broken or risky

- Ten seconds remains an unverified diagnostic window. Fresh receipt and protocol pack ID do not establish sensor health, physical safety or identity. Existing report calendar ages and Classic checks remain wall-clock based; hardware and device sleep/wake behavior remain unverified.

### Next

- Review the report and outstanding hardware integration evidence before field use.

### Do not touch

- Physical operation, Cube/radio settings, command paths, persistent user data and unrelated work remain outside this phase.

## 2026-10-28 — Phase 95 battery health evidence

### Done

- The health screen distinguishes latest retained battery evidence from independent aggregate and per-pack receipt freshness, and retains a reported issue as historical evidence through link loss. Later samples overwrite earlier ones; a new session clears the data. See [Phase 95](phase-95-report.md).

### In progress

- Phase 95 publication was requested; check Git for the current commit and remote status. Fresh JVM run passed 437/437; debug builds and lint passed; offline emulator passed 3/3. See the phase report for exact commands and evidence.

### Broken or risky

- Freshness is a ten-second diagnostic assumption, not proof of battery health, physical safety or source identity. Retained evidence is not a fault history. Hardware reporting rates, device sleep/wake, and physical integration remain unverified; other health evidence and report-age behavior are outside this change.

### Next

- Review the phase report and outstanding hardware integration evidence before field use.

### Do not touch

- Physical operation, Cube/radio settings, command paths, persistent user data and unrelated work remain outside this phase.

## 2026-10-28 — Phase 94 independent battery freshness

### Done

- Per-pack BATTERY_STATUS and aggregate SYS_STATUS now retain independent in-memory elapsed receipt times; stale/unavailable values are hidden in battery panels and aggregate dashboard instruments. A one-second UI ticker expires readings even when no data arrives. See [Phase 94](phase-94-report.md) and D-094-01.

### In progress

- Phase 94 publication was requested; check Git for current commit and remote status. Final-source JVM tests passed 433/433; build and lint passed. Corrected emulator fixture passed 2/2; the initial failed attempt is retained in the phase report.

### Broken or risky

- Ten seconds is an unverified display diagnostic, not a battery-health or operational safety limit. Physical reporting rates, sleep/wake and actual multi-pack behavior remain unverified. General health evidence can be historical; Classic check and report ages still use wall time. Other telemetry freshness is outside this phase.

### Next

- Review the phase report and changes, then address outstanding hardware integration evidence before any field use.

### Do not touch

- Physical operation, Cube/radio settings, command paths, persistent user data and unrelated work remain outside this phase.

## 2026-10-28 — Phase 93 monotonic heartbeat and map position

### Done

- Heartbeat expiry and map-position freshness now use Android elapsedRealtime; calendar timestamps remain for display. Missing/future elapsed position evidence fails closed, and new sessions clear old position. Fresh JVM run passed 428 tests; build/lint succeeded and targeted offline emulator checks passed 3/3. See [Phase 93 report](phase-93-report.md).

### In progress

- Phase 93 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- Other telemetry, HOME_POSITION and report age policies still use wall-clock timestamps. Five-second windows and scheduling delays are diagnostics, not validated telemetry rates or safety limits. Real device sleep/wake, physical position, hardware telemetry and authenticated peer identity remain unverified; the earlier Compose crash remains unexplained.

### Next

- Review the elapsed-clock data flow and tests. Consider separately scoped freshness work for other measurements; validate actual rates and link behavior with the hardware team before field use.

### Do not touch

- Keep hardware on hold; do not infer physical safety, device identity or worked soil from timing or modeled coverage.
## 2026-10-28 — Phase 92 independent map position freshness

### Done

- Added a five-second app diagnostic position window independent of heartbeat. Stale/unavailable position clears map marker, heading and track and disables center/follow; the operation workspace labels stale position and fresh updates restore it. Fresh JVM run passed 426 tests; build/lint succeeded, focused emulator checks passed 2/2 and map regressions 4/4. Screenshot-enabled label retry passed 1/1; lint predates that test-only screenshot addition. See [Phase 92 report](phase-92-report.md).

### In progress

- Phase 92 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- The five-second window is not validated against actual telemetry rates or physical safety; a one-second tick and UI scheduling add delay. Existing wall-clock timestamps can be affected by clock changes; other telemetry freshness and source authentication remain unresolved. Real basemap, representative devices, physical positioning and hardware telemetry are unverified.

### Next

- Review the position policy and scope; consider a separately approved monotonic freshness design and validate real telemetry rates with the hardware team.

### Do not touch

- Keep hardware on hold; do not infer physical safety or worked soil from map freshness or coverage estimates.
## 2026-10-28 — Phase 91 advisory minimum overlap

### Done

- Added the Phase 91 advisory minimum-overlap estimate and repaired the audit-discovered silent input truncation. Overlength entries produce an error and cannot be calculated as a shortened valid value. Fresh JVM run passed 424 tests; build/lint succeeded and targeted emulator checks passed 2/2. See [Phase 91 report](phase-91-report.md).

### In progress

- Phase 91 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- The result is an ideal-spacing estimate, not verified soil coverage. Real tracking error, implement behavior, field boundaries, turns and hardware telemetry remain unverified. The earlier Compose lifecycle crash did not recur in this run; its cause is unknown. The longer comparison requires scrolling.

### Next

- Review the correction and combined Phase 91 diff; validate representative devices, accessibility and physical assumptions independently before field decisions.

### Do not touch

- Keep hardware on hold; do not upload previews or infer worked soil from the advisory calculation.
## 2026-10-28 — Phase 90 cancellation and enlarged-text checks

### Done

- Added a deterministic state test holding an older non-cooperative comparison while the sideways assumption changes, then checking the newer result survives. The default calculator still runs the existing planner off the main thread. Fresh JVM run passed 420 tests; build and lint succeeded. Enlarged-text emulator test passed 1/1 and the former combined scenario passed 2/2, with Android health gates passing. See [Phase 90 report](phase-90-report.md).

### In progress

- Phase 90 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- The Phase 89 Compose lifecycle crash did not recur, but its cause is unknown. The direct-state test simulates a setting change while busy; the current UI disables its settings dialog during calculation. Enlarged local font testing is not full accessibility validation. Actual positioning, implement behavior, coverage and hardware telemetry remain unverified.

### Next

- Review the internal test seam and evidence. Independently validate representative devices, accessibility and real positioning/implement assumptions before physical field decisions.

### Do not touch

- Keep hardware on hold; do not upload previews or infer worked soil from modeled results.
## 2026-10-28 — Phase 89 assumed sideways-error margin

### Done

- Added optional blank-by-default per-pass sideways error and an ideal overlap/spacing-gap margin shared by direction comparisons. A fresh JVM run passed 419 tests, build and lint succeeded, and the new emulator test plus existing comparison regression passed separately. See [Phase 89 report](phase-89-report.md).

### In progress

- Phase 89 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- Initial combined emulator run crashed during activity destruction with a Compose lifecycle exception; independent retry passed but root cause remains unknown. Input changes during an in-flight comparison were not independently exercised. Estimates cannot guarantee worked soil or real positioning accuracy; actual implement behavior, turns, boundaries and hardware telemetry remain unresolved.

### Next

- Review the calculation, input validation, labels and scoped test diff. Validate accessibility and use independently measured tracking and implement data before any physical field decisions.

### Do not touch

- Keep hardware on hold; do not upload previews or infer worked soil from the margin or samples.
## 2026-10-28 — Phase 88 dense map interactions

### Done

- Added an offline emulator test for three cycles of pan, zoom and switching a 16,384-point sampled-gap source, then clearing it. Screen-level native gestures passed with healthy Android; build and lint succeeded with JVM tests and lint report up-to-date. See [Phase 88 report](phase-88-report.md) for timings and the first failed gesture attempt.

### In progress

- Phase 88 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- The initial Compose swipe timed out; native screen-level input succeeded, so the exact first failure cause remains unproven. Emulator timings and source queries do not establish all markers, sustained frame rate, real-device performance or physical field accuracy. Hardware telemetry remains unresolved.

### Next

- Review the scoped test and documentation diff; validate representative phones and independently verify field geometry and positioning before physical use.

### Do not touch

- Keep hardware on hold; do not upload previews or infer worked soil from sampled data.
## 2026-10-28 — Phase 87 dense sampled-gap tests

### Done

- Added offline emulator tests for a 16,384-point map source switch and clearing, and for an in-memory field edit clearing its selected triangle preview. Both passed, including both triangle directions; build and lint succeeded with unit tests and lint report up-to-date. Timings, screenshot and limitations are in [Phase 87 report](phase-87-report.md).

### In progress

- Phase 87 publication was requested; check Git for the current commit and remote status.

### Broken or risky

- Source queries do not establish that every marker rendered, and the checks do not measure sustained responsiveness, real-device behavior or physical coverage. Hardware telemetry remains unresolved. See earlier failed-run evidence in Phase 86.

### Next

- Review the test diff; validate on representative devices and independently verify field geometry, positioning and physical coverage before real use.

### Do not touch

- Keep hardware on hold; do not upload coverage previews or infer physical work from sampled data.
## 2026-10-28 — Phase 86 sampled coverage gaps

### Done

- Selected coverage maps show bounded magenta main-field gap sample centers from the existing estimator; the legend distinguishes zero and unavailable and warns about missed gaps and marker appearance. A fresh JVM run passed 416 tests. Final build/lint succeeded with the JVM task and lint report up-to-date; targeted emulator runs passed 3/3 and 2/2 for layout, sample rendering and clearing. See [Phase 86 report](phase-86-report.md) for the interrupted run, failed selector and failed compilations.

### In progress

- Phase 86 publication was requested; check Git for current commit and remote status.

### Broken or risky

- Samples are not exact gap boundaries or actual worked soil; small gaps can be missed, dots can merge or extend past the outline, and reserved headland is excluded. Maximum 16,384-point renderer load, real basemap, screen readers, actual positioning and physical coverage remain unverified. The first emulator run ended without a result during low host memory; its cause was not established. The longer legend requires extra scrolling.

### Next

- Review sampled-gap visualization with representative fields and device performance; independently validate geometry and physical hardware before field use. Commit/push only on request.

### Do not touch

- Keep hardware on hold; do not upload coverage previews or infer physical work from sampled data.

## 2026-10-28 — Phase 85 enlarged-text coverage map layout

### Done

- Moved the compact portrait coverage legend and collapsed control toggle outside the map, with more height for enlarged text. Emulator checks exercised triangle and concave fields at normal and enlarged local font scale; the initial suite had two failures that passed on independent retries. Build and lint succeeded, and a fresh initial JVM run passed 414 tests. See [Phase 85 report](phase-85-report.md).

### In progress

- Phase 85 publication was requested; check Git for current commit and remote status.

### Broken or risky

- Expanded controls temporarily cover the map, and the taller layout requires scrolling. Initial Compose layout and blank map-capture failures remain unexplained despite retries. System-wide accessibility, screen readers, actual basemap, physical coverage and hardware are not validated.

### Next

- Review screenshots and test with representative devices, especially system-wide font scaling; scope physical validation separately. Commit/push only on request.

### Do not touch

- Keep hardware on hold; do not upload previews, operate the rover or infer physical coverage from emulator results.

## 2026-10-28 — Phase 84 irregular coverage map tests

### Done

- Added offline triangle and concave U-field UI-to-map checks in both directions, including split concave segments, bounded geometric comparison, rendering, clearing and unchanged draft. An enlarged-text triangle verifies control access. The targeted emulator run passed 3/3; build and lint succeeded, with JVM test and lint report tasks up-to-date. See [Phase 84 report](phase-84-report.md).

### In progress

- Phase 84 publication was requested; check Git for current commit and remote status. No production app behavior changed.

### Broken or risky

- The enlarged-text screenshot shows the legend and controls covering a significant portion of the field. The fixture uses local font scaling and a synthetic field, not system-wide accessibility settings, a screen reader, a real map or physical equipment. Landscape irregular-field integration remains unverified.

### Next

- Scope an enlarged-text map layout improvement and verify it visually; independently validate field geometry and hardware before any field use. Commit/push only when requested.

### Do not touch

- Keep hardware on hold; do not upload coverage previews or infer physical soil coverage from emulator tests.

## 2026-10-28 — Phase 83 coverage map controls and direction labels

### Done

- Portrait coverage map controls now collapse; the single-preview setting and the comparison shown on the map are labeled separately. Build and lint succeeded (lint report up-to-date); 414 JVM tests passed. Targeted portrait, landscape and native-map checks passed, and a comparison regression passed on retry after Android returned a null screenshot. See [Phase 83 report](phase-83-report.md).

### In progress

- Phase 83 publication was requested; check Git for current commit and remote status.

### Broken or risky

- The collapsed map control still overlaps a small portion of the sample field; expanded controls occupy more space. The real basemap, other field layouts, accessibility at large font sizes and physical coverage remain unverified. Earlier screenshot failure is recorded.

### Next

- Review UI and test evidence with representative fields; scope physical validation separately. Commit/push only when requested.

### Do not touch

- Keep hardware on hold; do not upload previews, operate a rover or infer physical coverage from emulator checks.

## 2026-10-27 — Phase 82 coverage-map integration tests

### Done

- Added offline end-to-end coverage selection, native geometry, rendered pixel, switch and clear tests in portrait and landscape. Final emulator run passed 2/2; build and lint succeeded with JVM and lint report tasks up-to-date. See [Phase 82 report](phase-82-report.md) for both earlier failures and evidence.

### In progress

- Phase 82 publication was requested; check Git for current commit and remote status. No production app behavior changed.

### Broken or risky

- Portrait map controls obscure a small part of the field; the single-preview direction summary can differ from the comparison selected for the map. The integration test covers one synthetic rectangle and an offline style; real basemap, other shape integration and physical coverage remain unverified.

### Next

- Scope a UI improvement for map control obstruction and direction labeling, then validate against representative fields. Commit and push only on request.

### Do not touch

- Keep hardware on hold; do not upload previews, operate a rover or infer actual soil coverage from emulator tests.

## 2026-10-27 — Phase 81 selected coverage map preview

### Done

- Added an explicitly selected cyan pass-centerline map overlay for either direction, separate from the route and cleared by input or outline changes. Build and lint succeeded (lint report up-to-date); the rebuilt JVM suite passed 414 tests, the fixed coverage/planner emulator suite passed 7/7 and the offline native map test passed 1/1. See [Phase 81 report](phase-81-report.md) for initial failures and evidence.

### In progress

- Phase 81 publication was requested; check Git for the current commit and remote status. Preserve unrelated `desktop.ini`.

### Broken or risky

- The first map screenshot was blank after a rotation-heavy test; the standalone retry passed but the earlier cause remains uncertain. Selection on a real basemap and physical field accuracy are unverified. Date-line-crossing fields cannot use this overlay; it depicts centerlines, not turns, implement footprint or actual soil coverage.

### Next

- Review the diff and test with representative field data; independently validate positioning, headlands, turns and implement behavior before field use. Commit and push only on request.

### Do not touch

- Keep hardware on hold; do not upload a preview, command a rover or modify unrelated `desktop.ini`.

## 2026-10-27 — Phase 80 direction comparison

### Done

- Added an explicit local comparison of north/south and east/west coverage for the same field and tool settings, with independent cards, diagrams, pass counts, lengths, modeled-gap ranges and direction-specific errors. It does not choose or save a direction. 412 JVM tests passed; final build/lint passed and the final targeted emulator run passed 7/7. Portrait, landscape and enlarged-text captures were inspected.

### In progress

- Initial emulator and build failures are retained in [Phase 80 report](phase-80-report.md), including a later Compose renderer exception whose unchanged test passed on retry. Publication of Phases 76–80 was requested; check Git for the current commit and remote status. Preserve unrelated `desktop.ini`.

### Broken or risky

- Comparison ranges are modeled and potentially overlapping; neither turns, physical soil, GPS error nor implement behavior is validated. Narrow/large-text layouts require sideways and vertical scrolling; full-width/system-wide enlarged-text and screen-reader accessibility remain unverified. Hardware work and prior account/UDP gaps remain open.

### Next

- Review the comparison with representative field/implement data and plan turns/headland work separately before physical use. Future commits and pushes require a request.

### Do not touch

- Keep hardware on hold; do not send commands, upload comparisons, replace saved routes or modify unrelated `desktop.ini`.

## 2026-10-27 — Phase 79 modeled uncertainty ranges

### Done

- Added separate modeled headland and unplanned-main area ranges, using conservative whole-cell classification and outward display rounding. Ranges accompany the existing sample estimates and explicitly describe modeled geometry rather than physical soil or positioning accuracy. Build/lint succeeded, 409 JVM tests and 5 targeted emulator tests passed, and the range screen was visually inspected. Tests include analytical fields and sample-center aliasing that hides a large gap; lint report was up-to-date rather than freshly regenerated.

### In progress

- Phases 76–79 remain uncommitted and unpushed. Preserve unrelated `desktop.ini`. See [Phase 79 report](phase-79-report.md).

### Broken or risky

- Ranges may be wide, depend on numerical/model assumptions and are not independently certified. They do not include boundary-survey, tracking, implement or physical soil uncertainty. Headland work/turns and prior hardware/account/UDP acceptance gaps remain open.

### Next

- Review modeled ranges against representative field data; separately scope independent geometry review, headland/turn plans and physical validation before field operation. Commit/push only on request.

### Do not touch

- Keep hardware on hold; do not send commands, upload passes, replace saved routes or modify unrelated `desktop.ini`.

## 2026-10-27 — Phase 78 sampled coverage gaps

### Done

- Coverage preview estimates reserved headland and unplanned main area separately using a bounded 128 × 128 local grid. It displays sampling-cell dimensions and warns that estimates can be inaccurate and gaps can be missed. If no field samples are present the estimate is unavailable; zero gap samples mean none detected, not proven coverage. No saved route, networking or vehicle commands are changed.
- Final build and lint succeeded, 406 JVM tests passed, and the final emulator run passed 5/5 with healthy Android. Two initial test-only partial-text assertion failures and their correction are retained in the [Phase 78 report](phase-78-report.md). Final estimates/warning screenshot inspected; lint report was up-to-date, not a freshly regenerated warning inventory.

### In progress

- Phases 76–78 remain uncommitted and unpushed; preserve unrelated `desktop.ini`.

### Broken or risky

- Sampling has no guaranteed error bound and may miss narrow or regularly spaced gaps; it never establishes worked soil. Headland passes, turning paths, actual implement offset and tracking, physical validation, accessibility and prior hardware/account/UDP gaps remain open.

### Next

- Review with representative field/implement data and scope independently verified geometry and headland/turn planning before physical operation. Commit and push only on request.

### Do not touch

- Keep hardware on hold; do not send commands or replace saved routes with previews. Preserve `desktop.ini`.

## 2026-10-27 — Phase 77 headland preview

### Done

- Added a 0–100 m headland-width input to Coverage settings, defaulting to zero. A positive value reserves an amber boundary band and conservatively clips main-area working passes away from it. Invalid or too-large settings produce an error. It remains a volatile preview, not a route or headland/turn plan.
- 403/403 JVM tests and 5/5 targeted emulator tests passed; rectangular, triangular and concave diagrams were visually inspected. The real-app regression checked route preservation and portrait/landscape with the zero default. See [Phase 77 report](phase-77-report.md) and [decision](DECISIONS.md#d-077-01-reserve-an-interior-headland-in-the-local-coverage-preview).

### In progress

- Build and lint passed; the lint report was up-to-date rather than a fresh warning inventory. Phases 76 and 77 remain uncommitted and unpushed; base revision `847d891`. Preserve unrelated `desktop.ini`.

### Broken or risky

- Reserved headland is not a turn path or worked soil; conservative clearance can leave extra gaps. Width, vehicle dimensions, tool offset, GPS accuracy and true field coverage need physical validation. Positive-headland real-app layout, system-wide large text, other devices/IMEs/locales and accessibility remain unverified. Hardware and earlier account/external UDP gaps remain open.

### Next

- Review with a representative field and actual implement width; separately scope headland work, safe turning and boundary gaps before any machinery use. Commit/push only on request.

### Do not touch

- Keep hardware work on hold; do not send commands, upload passes, replace saved routes with previews, or modify unrelated `desktop.ini`.

## 2026-10-27 — Phase 76 field coverage preview

### Done

- Plan route → Coverage → Coverage settings now previews the current Field outline using tool working width, overlap and north/south or east/west passes. Displays spacing, field area, working length, direction arrows, ideal green tool strips and pink areas outside them. Preview is bounded, local and volatile; saved route/recovery data and vehicle commands are unaffected.
- 400/400 JVM tests passed. Both APKs and lint completed. All 4 new coverage tests and 30 related distinct Android tests passed across targeted runs, including one unchanged-test retry after Android returned a null screenshot. Final emulator health passed; portrait/landscape and narrow enlarged-planner captures inspected. Fixed landscape keyboard obstruction and diagram clipping found during acceptance. See [Phase 76 report](phase-76-report.md) for commands, retained failures, exact run boundaries and visual evidence.

### In progress

- Phase 76 is uncommitted and unpushed. Baseline `847d891` contains the previously pushed Phases 71–75 and full software test report. Preserve unrelated `desktop.ini`.

### Broken or risky

- No outstanding failure in the targeted coverage checks. This is not complete agricultural path planning: no headlands, turning paths, obstacles, tool offset, real position/implement tracking or proof of worked soil. Pink edge/corner gaps need extra planning. System-wide enlarged-dialog text, other phones/IMEs/locales and screen-reader acceptance remain unverified. Lint's existing 28 warnings remain; final warning report was up-to-date. Hardware heartbeat delivery and prior account/external UDP acceptance gaps remain open.

### Next

- Review the local preview using a representative field outline and actual tool width. Scope headland/turn and boundary-gap planning separately before considering a drivable route. Commit/push only on request.

### Do not touch

- Keep hardware work on hold. Do not upload/execute generated passes, send vehicle commands, replace saved drafts with previews, weaken checks, or modify `desktop.ini`.

## 2026-10-27 — Full non-hardware software test run

### Done

- Fresh Gradle build, Android test APK, 389/389 JVM tests and lint completed; lint reported 0 errors and 28 warnings. All 150 existing non-hardware Android tests passed in two batches (7 + 143) on the disposable API 34 emulator; both Android health gates passed with no new crash or ANR evidence. Online map and real Android document-picker flows were included. Representative full-display map, route-library and coordinate-keyboard captures were inspected. See [full software test report](test-report-2026-10-27-full-software.md).

### In progress

- Account-journey and external UDP acceptance remain open software coverage gaps. Hardware work remains on hold by user request. Preserve unrelated `desktop.ini`; check Git for the publication state of Phases 71–75 and this report.

### Broken or risky

- No failure remains in the existing non-hardware test inventory. Full account setup/login/logout through the real UI, a real external UDP peer, other devices/locales/IMEs, and physical Cube/radio acceptance remain unverified. Lint has 28 warnings; generated test evidence is in ignored build/temp directories.

### Next

- Review the combined Phase 71–75 diff and this test report. Add targeted account-journey and external UDP acceptance coverage if those integration gaps are required for release.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken validation, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-27 — Phase 75 signed decimal coordinate entry

### Done

- The shared waypoint/outline coordinate dialog requests a decimal keypad and offers a labelled `±` sign control per field. Negative coordinates remain enterable without relying on a keyboard's minus key; the existing parser, range limits and confirmation gate are unchanged. Fresh build, 389/389 JVM tests, lint and 11/11 targeted Android tests passed with a healthy emulator. Portrait and narrow-landscape full-display captures were inspected. See [Phase 75](phase-75-report.md) and [D-075-01](DECISIONS.md#d-075-01-offer-a-signed-decimal-keypad-for-local-coordinates).

### In progress

- Phases 71–75 remain uncommitted and unpushed. Preserve unrelated `desktop.ini`. Hardware work remains on hold by user request.

### Broken or risky

- The first Phase 75 build failed on a missing Android-test import; the corrected build passed and the failure remains recorded. In the narrow landscape fixture the dialog footer still requires Done to reveal it. Other IMEs/locales, physical-phone input, screen-reader acceptance, the whole Android suite and physical Cube/radio acceptance remain unverified. Lint's warning-count report was up-to-date, not regenerated.

### Next

- Review the combined Phase 71–75 diff and evidence. If an operator phone becomes available, scope a signed-coordinate keyboard check there; keep hardware setup separate.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken coordinate or safety validation, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-27 — Phase 74 normal-app coordinate check

### Done

- Added a real `MainActivity` portrait acceptance case for Mission → Add coordinates, invalid range guidance with IME open, corrected coordinates after Done, and Cancel. It passed 1/1 on the disposable Pixel emulator with a healthy Android gate. Both 1080×2220 full-display captures were inspected; saved draft and recovery copy were unchanged. See [Phase 74](phase-74-report.md) and [D-074-01](DECISIONS.md#d-074-01-verify-coordinate-guidance-in-the-real-app-window). No production app code changed in this phase.

### In progress

- Phases 71–74 remain uncommitted and unpushed. Preserve unrelated `desktop.ini`. Hardware work remains on hold by user request.

### Broken or risky

- Physical phone, other IMEs/locales, saving through the real app path, the whole Android suite, and physical Cube/radio acceptance are unverified. Phase 73's 389 JVM and lint results were not rerun in Phase 74.

### Next

- Review the combined Phase 71–74 diff and evidence. Scope any additional real-device check separately before release claims.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken coordinate or safety validation, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-27 — Phase 73 invalid coordinate guidance

### Done

- Added range guidance below invalid latitude/longitude fields in the shared local waypoint/outline dialog. The focused longitude error now scrolls above the IME in landscape. Final targeted Android checks passed 8/8 with a healthy emulator; 389/389 JVM tests passed and lint completed. Portrait and landscape full-display captures were inspected. See [Phase 73](phase-73-report.md) and [D-073-01](DECISIONS.md#d-073-01-explain-invalid-local-coordinate-entries).

### In progress

- Phases 71–73 remain uncommitted and unpushed. Preserve unrelated `desktop.ini`. Hardware work remains on hold by user request.

### Broken or risky

- The first Phase 73 test APK failed to compile from a wrong test import, then a passing landscape test visually hid the longitude error behind the keyboard. Both failures and the corrected evidence are retained in the report. The lint XML warning count is from an up-to-date report, and physical phone/other IMEs/locales/full Android suite are unverified.

### Next

- Review the combined Phase 71–73 diff and evidence. Scope any physical-phone or other UI acceptance separately before release claims.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken coordinate or safety validation, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-27 — Phase 72 portrait waypoint keyboard check

### Done

- Added portrait Add/Edit variants alongside the existing landscape tests, with portrait configuration and full-display dimensions asserted. All four passed on the disposable emulator; the four portrait captures measured 1080×2220 and were visually inspected. Add/Apply/Cancel and fields were visible above the IME, and Done plus exact local callbacks worked. See [Phase 72](phase-72-report.md) and [D-072-01](DECISIONS.md#d-072-01-verify-waypoint-keyboard-flow-in-portrait). No production code change this phase.

### In progress

- Phase 71 and Phase 72 remain uncommitted and unpushed. Preserve unrelated `desktop.ini`. Hardware remains on hold by user request.

### Broken or risky

- The first Phase 72 run passed two tests but captured landscape because the debug fixture is fixed landscape; it is retained as a failed portrait-evidence attempt. The corrected portrait tests passed. The runner could not identify the GPU launch option. Physical phone, other IMEs/locales and the whole Android suite remain unverified.

### Next

- Review the combined Phase 71–72 diff and evidence. A physical-phone portrait/IME check or other feature work should be scoped separately.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 71 waypoint keyboard path

### Done

- Added an explicit Done action to the Add/Edit waypoint longitude field, with the keyboard controller resolved inside its dialog window. Done only hides the IME; existing coordinate validation and local Add/Edit actions are unchanged. The focused 2/2 Android tests, 13/13 related Android regressions, 389/389 JVM tests and lint (0 errors/28 baseline warnings) passed. Final full-display keyboard-open/after-Done captures were inspected. See [Phase 71](phase-71-report.md) and [D-071-01](DECISIONS.md#d-071-01-verify-waypoint-entry-with-the-android-keyboard).

### In progress

- Phase 71 is uncommitted and unpushed. Preserve unrelated `desktop.ini`. Hardware work remains on hold by user request.

### Broken or risky

- At 320 dp / 2× in the landscape fixture, the open IME covers the dialog footer; pressing Done reveals it. The first two failing test runs and their causes are retained in the report. Other IMEs, phones and locales, the whole Android suite, and physical acceptance were not checked this phase.

### Next

- Review the Phase 71 diff and evidence. A separately scoped portrait-phone/IME check would add real-device layout evidence; do not infer it from this emulator fixture.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken validation, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — UI Phases 60–70 verification

### Done

- Targeted verification of the uncommitted UI phases passed: 389/389 JVM tests, 43/43 emulator Android tests in two healthy batches, and lint with 0 errors/28 baseline warnings. Fresh waypoint and route-library screenshots were visually inspected. Exact commands, evidence and limits: [UI Phases 60–70 test report](test-report-2026-10-26-ui-phases-60-70.md).

### In progress

- The Phase 60–70 changes and verification record form one delivery; check Git history and remote state for its commit/push result. Preserve unrelated `desktop.ini`. Hardware work remains on hold by user request.

### Broken or risky

- The Phase 70 keyboard-open landscape occlusion remains: pressing Done reveals the filtered result. This targeted run does not cover every Android test class, other phones/locales/IMEs, or physical BLE/Cube/receiver/remote acceptance. The 28 lint warnings remain.

### Next

- Scope any real-phone portrait/IME or hardware acceptance separately. Keep the Phase 60–70 test evidence with the delivery record.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, or weaken safety/accessibility checks. Preserve `desktop.ini`. The earlier delivery request authorized only its scoped commit and push.

## 2026-10-26 — Phase 70 route search keyboard path

### Done

- Added an explicit Done action to the saved-route search field that hides the keyboard. Moved Clear into the field's trailing area so a matching card and its actions fit after Done at 320 dp / 2× text. Query/filtering and stable route IDs are unchanged. See [Phase 70](phase-70-report.md) and [D-070-01](DECISIONS.md#d-070-01-check-route-search-while-the-android-keyboard-is-visible).
- Final debug app and test APKs built; the two route-search UI tests passed `OK (2 tests)` with a healthy Android gate. Full-display keyboard-open and after-Done screenshots were inspected. No saved user route or hardware was used.

### In progress

- Phases 60–70 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- At 320 dp / 2× in the landscape fixture, the open IME covers result cards. Pressing Done reveals the matching card and Close. Earlier semantic-only assertions falsely marked covered controls as displayed; the first visual pass and later failing Done test are retained in the Phase 70 report. Other IMEs/devices, full suite, lint, persistence and physical operation were not checked this phase.

### Next

- Review the accumulated diff before a separately requested commit, or select another bounded UI task. A real-phone portrait/IME check can be scoped separately if available; do not infer it from the landscape fixture.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 69 pinned route-library search

### Done

- Kept the saved-route search field, Clear search and result count visible while route cards scroll in a separate bounded list. The existing route order and ID-based Open/Delete confirmations are unchanged. See [Phase 69](phase-69-report.md) and [D-069-01](DECISIONS.md#d-069-01-keep-library-search-visible-while-saved-routes-scroll).
- Built both debug APKs. The focused search/pinned-layout test and existing enlarged-text library regression each passed `OK (1 test)` with healthy Android gates. The scrolled 320 dp / 2× screenshot was visually inspected. No repository data or hardware was used.

### In progress

- Phases 60–69 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- Fixed search controls reduce the route-list viewport; users may scroll farther to reach a card action at 2× text. Evidence covers one synthetic English fixture at 320 dp, not very narrow/other-language devices, persistence or physical operation. No full suite or lint ran this phase.

### Next

- Review the accumulated diff before a separately requested commit, or select another bounded UI task. Keep physical acceptance separate from emulator results.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 68 local route-name search

### Done

- Added an in-dialog, case-insensitive saved-route name filter with match count, clear and no-match states. It resets on reopening and preserves entry order and stable ID-based Open/Delete confirmations. See [Phase 68](phase-68-report.md) and [D-068-01](DECISIONS.md#d-068-01-filter-local-route-library-by-name-in-the-dialog).
- The new 320 dp / 2× emulator test and the existing large-text library regression each passed `OK (1 test)` against current APKs, with healthy Android gates. A screenshot of the filtered dialog was visually inspected. No repository data or hardware was used.

### In progress

- Phases 60–68 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- Search controls use dialog height and route cards may require scrolling at 2× text. Evidence covers one synthetic English fixture at 320 dp, not persistence, other devices/locales or physical operation. No full suite or lint was run in this phase. The last source edit after the build was indentation only.

### Next

- Review the accumulated diff before a separately requested commit, or select another bounded UI task. Keep physical acceptance separate from emulator evidence.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 67 enlarged-text route library

### Done

- Added a focused 320 dp / 2× UI check for the local route-library dialog. A long synthetic route name wraps without truncation, dialog bounds stay in the window, scrolling reaches later entries, and Open/Delete/Close are reachable. Confirmed actions dispatch only to an in-memory callback. The screenshot was visually checked; existing layout was sufficient, so no production UI change was needed. See [Phase 67](phase-67-report.md) and [D-067-01](DECISIONS.md#d-067-01-check-local-route-library-dialog-at-enlarged-text).
- Fresh test APK build succeeded; focused emulator test passed `OK (1 test)` with a healthy Android gate. No repository data or hardware was used.

### In progress

- Phases 60–67 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- Evidence covers one synthetic English library at 320 dp / 2× only. The library list requires scrolling at this scale. No full suite, lint, persistence check, or physical-device check was run. Early zero-test runs used the stale repository `app/build` APK instead of the configured temp build output; later test setup failures were corrected and retained in the [Phase 67 report](phase-67-report.md). Only the final fresh-APK run counts as a pass.

### Next

- Choose another bounded UI check or request a separate commit. The Phase 67 test did not change production UI; hardware remains parked unless separately requested.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 66 enlarged-text waypoint row actions

### Done

- Added a focused 320 dp / 2× text check for the route point Edit, Remove, Up and Down controls. Each action can be scrolled into view; labels remain on one line and within the window. First/middle/last move-button states match the route boundaries. Synthetic Move and Remove callbacks stay in memory. Visually inspected the final screenshot; existing FlowRow layout was sufficient, so no production UI change was needed. See [Phase 66](phase-66-report.md) and [D-066-01](DECISIONS.md#d-066-01-check-waypoint-row-actions-at-narrow-width-and-enlarged-text).
- Android test APK built and focused emulator test passed `OK (1 test)` with a healthy Android gate. No saved route or physical hardware was used.

### In progress

- Phases 60–66 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- Each action requires the route list to scroll to it; this test covers one 320 dp English fixture at 2× text, not other devices/locales or route persistence. The first overlap assertion compared screen bounds across different scroll positions and failed; it was removed as invalid. The corrected focused test passed. No full suite or lint was run.

### Next

- The accumulated Phase 60–66 diff has been reviewed: changes stay within the listed UI, instrumentation tests and phase records; no new dependency, credential, network destination or hardware command was introduced. Select another bounded UI check or request a separate commit.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 65 enlarged-text waypoint entry

### Done

- Added a focused check for the Add coordinates dialog at a 320 dp window and 2× text. Both fields can be scrolled fully into view; Add and Cancel remain in the dialog, and synthetic valid coordinates dispatch only through an in-memory callback. Visually inspected the captured scrolled state. Existing dialog scrolling was sufficient, so no production UI change was needed. See [Phase 65](phase-65-report.md) and [D-065-01](DECISIONS.md#d-065-01-check-waypoint-entry-at-narrow-width-and-enlarged-text).
- Android test APK built and the focused emulator test passed `OK (1 test)` with the Android health gate healthy. No saved route or physical hardware was used.

### In progress

- Phases 60–65 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- Evidence covers one synthetic 320 dp English dialog at 2× text; the coordinate form requires scrolling and this check does not cover all locales, narrower displays or a physical phone. The first build hit a test API mismatch and the first emulator attempt used an uncomposed lazy item; the corrected build/test passed. Full suite and lint were not run.

### Next

- Review the accumulated Phase 60–65 diff before selecting another bounded UI check or requesting a separate commit.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility checks, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 64 enlarged-text mission header

### Done

- Fixed the mission editor header at mobile widths below 680 dp when text scale is at least 1.8: File / Library and Save draft now use a wrapping action row, with the draft title and summary below at full width. The 320 dp / 2× test first reproduced the clipped title, then passed after the fix. Existing normal-text Save behavior also passed. See [Phase 64](phase-64-report.md) and [D-064-01](DECISIONS.md#d-064-01-check-route-editor-actions-at-enlarged-mobile-text).
- Both debug APKs built successfully. The focused emulator test passed `OK (1 test)` and reported a healthy Android gate. No app persistence or vehicle command was exercised.

### In progress

- Phases 60–64 remain uncommitted. Preserve unrelated `desktop.ini`. Physical hardware work remains on hold by user request.

### Broken or risky

- Evidence covers one synthetic 320 dp English layout at 2× text and one existing normal-text save-path test. No full suite, other locales/devices, real phone or hardware acceptance ran. The first test attempt used stale APKs and reported zero tests; this was corrected by installing Gradle's temp-output APKs, and the real assertion failure is retained in the phase report.

### Next

- Review the accumulated Phase 60–64 diff, then continue with another bounded mobile UI layout check or ask for a separate commit request.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken safety/accessibility assertions, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 63 enlarged mobile category tabs

### Done

- Extended the selected-tab regression to 320 dp / 2× text. Bluetooth / HC-05, Accounts & audit and RC & PWM remained fully inside the visible strip without truncation; exit and safety shortcuts stayed visible. Existing layout passed, so app UI code did not change. See [Phase 63](phase-63-report.md) and [D-063-01](DECISIONS.md#d-063-01-check-selected-mobile-tabs-at-enlarged-text).
- Built the Android test APK and passed the focused emulator test 1/1 with a healthy Android gate.

### In progress

- Physical hardware work remains on hold. Phases 60–63 remain uncommitted; Phase 63 added a test and records only.

### Broken or risky

- This test covers one emulator width and three English labels, not every device, language or larger accessibility scale. Phase 62 remains the last broader software-suite run.

### Next

- Review the Phase 60–63 worktree, then decide whether to request a focused commit or move to a distinct UI issue.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken accessibility/safety assertions, or commit/push without a separate request. Preserve `desktop.ini`.

## 2026-10-26 — Phase 62 software Android regression

### Done

- Ran the current 35-class software Android inventory in two disjoint batches against the uncommitted Phase 60/61 debug APKs, excluding the separate physical BLE class. Results: `OK (7 tests)` and `OK (127 tests)`, both with clean Android health gates (zero new crash/ANR events, boot complete, no error window). See [Phase 62](phase-62-report.md) and [D-062-01](DECISIONS.md#d-062-01-run-the-current-software-android-inventory-before-another-ui-change).
- The prior intermittent landscape screenshot test passed within batch two. Fresh landscape Operate and portrait Application settings screenshots were visually inspected; no new overlap was observed.

### In progress

- Physical hardware diagnosis remains on hold by user request. Phase 60/61 source and records remain uncommitted; Phase 62 added documentation only.

### Broken or risky

- The earlier screenshot timeout and emulator boot-service ANRs remain recorded. The full suite passed in two batches, not one uninterrupted run. Blank/neutral map screenshots are not evidence of live tile availability. No real phone, Cube, radio or rover acceptance was performed.

### Next

- Review the Phase 60/61 diff with Phase 62 JUnit/health evidence before deciding on another UI change or requesting a commit. Resume physical diagnosis only by separate user direction.

### Do not touch

- Do not change Cube/radio settings, send vehicle commands, weaken acceptance gates, or commit/push without a separate request. Preserve untracked `desktop.ini`.

## 2026-10-26 — Phase 61 enlarged mobile workspace text

### Done

- Expanded the mobile-header test at 320 dp / 2× text. The header passed, but a real Operate screenshot showed Plan/Drive splitting mid-word. The narrow, large-text map toolbar now widens, calls the third destination More, and places the status card beside it. Normal text keeps the original toolbar width and Systems label. See [Phase 61](phase-61-report.md) and [D-061-01](DECISIONS.md#d-061-01-check-enlarged-mobile-workspace-text-before-changing-layout).
- Both APKs built. The focused 2× toolbar test, 2× header test and normal portrait map/safety test each passed 1/1 with healthy Android state. Fresh JVM suite passed 389/389; lint had 0 errors and 28 warnings. Before/after emulator images were inspected and saved as ignored local evidence. Phase 60 test diagnostics remain separate uncommitted work.

### In progress

- Physical hardware diagnosis remains on hold by user request. The intermittent Phase 59/60 screenshot timeout remains unproven.

### Broken or risky

- Enlarged-text evidence is limited to this one emulator and 320 dp. The wider toolbar covers more map area; the full Android UI suite was not rerun and no physical hardware acceptance follows from these tests.

### Next

- Review Phase 61's UI/test/docs diff and before/after screenshots separately from Phase 60. Watch for overlay crowding on a supported narrower screen, another language or larger accessibility scale.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken UI/safety checks, or commit/push without a separate request. Preserve untracked `desktop.ini`.

## 2026-10-26 — Phase 60 landscape screenshot diagnostics

### Done

- Added diagnostic rejection counts to the existing landscape UI screenshot timeout without changing its nonblank/settled-frame gate. See [Phase 60](phase-60-report.md) and [D-060-01](DECISIONS.md#d-060-01-diagnose-landscape-screenshot-readiness-before-changing-its-gate).
- Built the Android test APK. The focused landscape test passed `OK (1 test)` twice; the settled disposable-emulator run also passed Android health. Visually inspected its real screenshot.

### In progress

- The Phase 59 timeout remains intermittent and its root cause is unproven. Physical hardware work remains on hold by user request.

### Broken or risky

- The first Phase 60 run failed overall because Android logged two boot-service ANRs despite a passing JUnit assertion. Its evidence is preserved. The full Android UI suite was not rerun.

### Next

- If the screenshot timeout recurs, inspect the new counts and Android health evidence before changing the capture gate. Review the Phase 60 test-only diff.

### Do not touch

- Do not change Cube/radio settings, send vehicle commands, weaken screenshot or safety checks, or commit/push without a separate request. Preserve untracked `desktop.ini`.

## 2026-10-26 — Phase 59 readable mobile header

### Done

- The phone header gives the workspace title a full row beside Menu and places the existing connection shortcut below it. The wide header retains its single-row layout. See [Phase 59](phase-59-report.md) and [D-059-01](DECISIONS.md#d-059-01-separate-mobile-workspace-title-from-link-shortcut).
- Fresh software checks passed 389 JVM tests, both APK builds and lint (0 errors, 28 warnings). Focused mobile-title, real-activity connection-shortcut and wide-header geometry tests each passed 1/1 with clean Android health. Normal and 1.3× text screenshots show the full Application settings title.

### In progress

- Physical hardware diagnosis remains on hold by user request. The Phase 59 UI change received a separate commit-and-push request after its initial review.

### Broken or risky

- The older screenshot-heavy landscape workspace test failed at its first screenshot stability wait before its category checks. A direct wide-header geometry test passed afterward, but the screenshot timeout remains unresolved. The taller mobile header reduces available content height. The full Android UI suite was not rerun.

### Next

- Review the Phase 59 UI and test diff. Investigate the separate landscape screenshot timeout if it repeats in a later targeted run; keep its failure evidence. Resume Cube/radio work only if the user requests it.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken screenshot or safety tests, or commit/push without a separate request. Preserve untracked `desktop.ini`.

## 2026-10-26 — Phase 58 mobile tab visibility

### Done

- Narrow-screen workspace navigation now brings the selected tab into view when its route changes, while preserving manual horizontal scrolling and the wide-screen drawer. See [Phase 58](phase-58-report.md) and [D-058-01](DECISIONS.md#d-058-01-reveal-the-selected-mobile-workspace-tab).
- Fresh software verification with temporary local Gradle outputs passed 389 JVM tests, both APK builds, lint (0 errors, 28 warnings), and the focused emulator UI test with a clean Android health gate. Normal and 1.3× text-size screenshots show the selected “Accounts & audit” tab fully visible.

### In progress

- Physical hardware diagnosis remains on hold by user request. The Phase 58 UI change received a separate commit-and-push request after its initial review.

### Broken or risky

- The first focused emulator run passed its UI assertion but failed the health gate because Android boot services logged four ANRs. A settled rerun was clean; both results are preserved. OneDrive cloud placeholders prevented Gradle from snapshotting generated kapt output in the normal build directory, so the complete software check used an untracked temporary build-output override. The full Android UI suite was not rerun.

### Next

- Review the narrow navigation diff and, during a future UI change, watch for distracting tab-strip movement or clipping on still narrower devices. Resume Cube/radio work only when the user requests it.

### Do not touch

- Do not alter Cube/radio settings, send vehicle commands, weaken tests, or commit/push without a separate request. Preserve untracked `desktop.ini`.

## 2026-10-24 — Phase 57 emulator acceptance health gate

### Done

- The software-only acceptance runner now records the matched AVD's GPU launch option and rejects a green JUnit result if post-run Android crash/ANR logs, boot or window health fail. It preserves ignored per-run evidence without clearing Android logs. See [Phase 57](phase-57-report.md) and [D-057-01](DECISIONS.md#d-057-01-gate-emulator-acceptance-on-junit-and-android-health).
- On the disposable SwiftShader AVD, the same 35-class/130-method software suite passed in one sequence, `OK (130 tests)`, with zero new crash/ANR evidence and healthy post-run boot/window checks. A final evidence-file-only correction passed a focused 5/5 smoke run. No physical class ran, and no app or APK code changed.
- Controlled local fake-ADB checks accepted a clean fixture and rejected fresh crash and ANR fixtures; they did not exercise a physical device.

### In progress

- Observe repeatability on future software runs. The full 130-method suite was not repeated after the final empty-log-file marker correction.

### Broken or risky

- The earlier host-GPU System UI crash remains unresolved for that renderer. A software-only SwiftShader pass does not verify a real phone, Cube-origin heartbeat/RC, rover safety, owner review or production release. Android log-buffer rollover can hide earlier events in unusually long/noisy runs.

### Next

- Keep SwiftShader and the health-gated runner for disposable-emulator acceptance; investigate any new failure with the saved JUnit and Android evidence. Resume physical link diagnosis only under separate authorization and a secured bench setup.

### Do not touch

- Do not alter Cube/radio settings, send rover commands, clear real app data, weaken assertions, or commit/push without a separate request. Preserve untracked `desktop.ini` and earlier documentation edits.

## 2026-10-24 — Phase 56 emulator graphics diagnosis

### Done

- Captured a monolithic software-only UI run with filtered Android logs. Under the existing host-GPU renderer, System UI crashed in `HardwareRenderer` context destruction at method 30 and instrumentation aborted. The exact 46-method sequence had passed immediately before that run. See the [Phase 55 diagnostic follow-up](phase-55-report.md#2026-10-24-follow-up--phase-56-emulator-graphics-comparison).
- Restarted only the disposable AVD without wiping data using its installed SwiftShader renderer. The same 35-class, 130-method software-only suite passed in one sequence (`OK (130 tests)`), followed by a booted/no-error-window check. No app, test, dependency or build code changed; the physical-hardware class remained excluded.

### In progress

- Confirm renderer stability on future emulator runs and keep the host-GPU crash visible as a test-environment failure. This comparison supports a graphics-backend issue but does not prove a specific driver root cause.

### Broken or risky

- The host-GPU emulator cannot currently be trusted for long-run UI acceptance on this machine. The SwiftShader pass is software-only and says nothing about the physical Cube/R12/T12 telemetry path, rover stopping, production readiness, or the release gate.

### Next

- Use the documented disposable-AVD SwiftShader procedure for subsequent full UI acceptance; preserve failed logs and stop on any new ANR/crash. Resume separately authorized hardware diagnosis only when its setup is available.

### Do not touch

- Do not alter Cube/radio settings, send rover commands, clear a real app installation, weaken assertions, or commit/push without a separate request. Preserve pre-existing `desktop.ini` and prior documentation edits.

## 2026-10-24 — Phase 55 software UI retest and emulator-state diagnosis

### Done

- The exact previously crashing 52-method sequence passed 52/52, including `BleReceiveConfirmationTest` teardown. The other initial groups passed 7/7 and 25/25. The final 46-method group completed with 41 passes and five failures; the failures are preserved in [Phase 55](phase-55-report.md).
- After a no-wipe restart of only the disposable emulator, the five failed methods passed in focused checks, and the 46-method portion passed in three disjoint groups (23/23, 17/17, 6/6). Thus all 130 inventoried software-only UI methods have a passing bounded run, **not** a clean long-sequence run. No app or test assertions were changed.

### In progress

- Reproduce and diagnose the long-sequence Compose idle, PixelCopy, RC-readiness and Android document-picker window failures on a controlled emulator before changing code or declaring a clean full regression. The prior ActivityScenario/system crash did not recur, but its root cause is unproven.

### Broken or risky

- The first 46-method run failed 5/46, including a recurrent picker `foreground=null` timeout. A focused run on the same emulator still failed three methods; all three passed after the no-wipe restart. Sequence/emulator-state sensitivity is supported, but app/test defects are not ruled out. Physical Cube heartbeat, RC and safety acceptance remain unverified.

### Next

- Capture lifecycle, graphics and window diagnostics during a reproducible failing sequence, then make only a scoped, evidence-backed repair and rerun the affected and full software inventory. Do not treat bounded green groups as a production release gate.

### Do not touch

- No physical rover/phone commands, Cube/radio settings, real app data wipe, assertion weakening, or commit/push without separate authorization. Preserve the pre-existing untracked `desktop.ini`.

## 2026-10-24 — bounded screenshot-test repair attempt

### Done

- Added one test-only bounded Android screenshot helper and applied it to three BLE fixture tests that had null one-shot captures. The affected methods passed together (3/3); after a no-wipe emulator restart, the four related BLE classes passed 17/17. The BLE/map batch passed 7/7 before helper consolidation. Exact failures, corrections and evidence are in [Phase 54 follow-up](phase-54-report.md#2026-10-24-follow-up--bounded-system-screenshot-capture).

### In progress

- Full software UI regression remains **not clean**. The 52-method rerun passed the formerly failing BLE connection screenshot but hit an unrelated ActivityScenario teardown failure, then aborted at method 9 when Android reported a system crash. Other software batches were not rerun after the helper change.

### Broken or risky

- The emulator produced ADB input/output errors after the system crash; a no-wipe restart recovered it. The two screenshots were then retrieved and visually inspected, and the four related BLE fixture classes passed 17/17. Do not treat this as a completed 52-method run. Earlier home-marker/picker batch failures and physical Cube-origin heartbeat/RC verification remain open.

### Next

- Diagnose the separate lifecycle/system-crash failure, then rerun the reviewed software-only inventory on the recovered disposable emulator.

### Do not touch

- Do not declare physical or production readiness, change Cube/radio settings or command availability, clear populated app data, or commit/push without a separate request. Preserve `desktop.ini` and unrelated edits.

## 2026-10-24 — Phase 54 test-only follow-up

### Done

- Rebuilt and installed the restored-source Android test APK on the disposable emulator. Both previously failing home-marker/picker methods passed together (2/2). Fresh JVM tests passed 389/389; lint had 0 errors, 28 warnings. Details and evidence are appended to [Phase 54](phase-54-report.md#2026-10-24-follow-up--test-only-rerun-on-restored-source).

### In progress

- The software UI suite is still **not clean**. The seven-method map/BLE batch had a null Android screenshot failure (6/7); that method passed alone. The remaining 33 software UI classes were not rerun in this follow-up. Diagnose screenshot/window synchronization without weakening assertions, then rerun the entire software inventory.

### Broken or risky

- Prior batch home-marker/picker failures and the new screenshot failure remain recorded. Isolated passes do not establish sequence reliability. Physical Cube-origin heartbeat/RC and owner/release gates remain unverified.

### Next

- Scope a test-environment/screenshot synchronization investigation, preserving visual evidence and non-green runs. Then rerun all reviewed software UI classes. Hardware acceptance stays separate.

### Do not touch

- Do not declare physical or production readiness, change Cube/radio settings or command availability, clear populated app data, or commit/push without a separate request. Preserve `desktop.ini` and prior documentation edits.

## 2026-10-24 — Phase 54 synthetic UI-test reliability investigation

### Done

- Investigated two intermittent test failures. A scroll-before-visibility edit was reverted because it weakened the original assertion; a Compose screenshot replacement was reverted after a new PixelCopy failure. Final test and production code match `edda04a`; hardware was untouched. On the provisional APK, focused UI 4/4, map 7/7, and software batch 1 52/52 passed. All 130 reviewed software UI methods completed across four disjoint batches; exact checks, failures and later correction are in [Phase 54](phase-54-report.md).

### In progress

- The software UI regression is **not clean**: batch 2 was 24/25 and batch 3 was 45/46, although both failed methods passed alone. The final restored test source was not rerun through the full inventory. Diagnose home-marker rendering/capture, screenshot reliability and document-picker foreground behavior. Physical Cube-origin heartbeat/RC acceptance and owner/release gates remain open.

### Broken or risky

- A saved synthetic map screenshot shows the purple home point with white border but no white H; the pixel test correctly failed. This contradicts any claim of consistent home-marker legibility from the earlier focused pass. The picker foreground became `null` after Save in a long batch. The replacement Compose screenshot also failed in PixelCopy and was not retained. The previous long-batch ActivityScenario teardown timeout remains unresolved. Emulator tests do not establish physical safety.

### Next

- Scope a separate renderer/timing investigation for the intermittent missing H and a picker lifecycle/accessibility investigation, then rerun the full software inventory without weakening assertions. Separately await the hardware team's secured Cube-heartbeat trace.

### Do not touch

- Do not declare production or physical readiness; do not enable movement, arming, stop or actuator commands; do not alter Cube/radio settings, dismiss ANRs, clear populated app data, or commit/push without a separate request. Preserve `desktop.ini` and the pre-existing 23 October report edits.

## 2026-10-23 — Pre-Phase 54 broad software retest

### Done

- At `edda04a` on `main`, fresh JVM tests passed 389/389 (64 suites); debug app and Android-test APKs built; lint had 0 errors and 28 warnings. The map/UI batch passed 7/7. The other 33 software-only Android classes ran 123 tests, with 121 passes and 2 failures; both failures passed in a focused rerun. Exact commands, failures and ignored evidence paths are in [today's test report](test-report-2026-10-23.md#pre-phase-54-broad-software-retest--23-october-2026). No code or hardware was changed.

### In progress

- Identify and stabilize the sequence-dependent Android test failures before calling the full suite clean. Physical Cube-origin heartbeat and RC acceptance, independent owner review and release gates remain open.

### Broken or risky

- The first large Android batch had one home-position assertion failure and then an Android system crash; the full rerun had an activity-cleanup timeout and a null screenshot capture. Focused reruns passed but do not erase those failures. This is a software regression exercise on a disposable emulator, not physical acceptance. Existing untracked `desktop.ini` was left untouched.

### Next

- Diagnose the test isolation/lifecycle and screenshot-capture issues in a bounded phase if approved; then rerun the full suite. Separately await a secured Cube-heartbeat trace through R12/T12 before live telemetry acceptance.

### Do not touch

- Do not infer hardware readiness from emulator tests, enable movement/arming/stop controls, change Cube/radio settings, dismiss ANRs, clear populated app data, or commit/push without a separate request.

## 2026-10-23 — Phase 53 home-marker visual gate accepted on disposable emulator

### Done

- The focused Phase 52 home-marker Android test passed `OK (1 test)` on the disposable Android 34 emulator from the moved Desktop checkout. Its synthetic screenshot was visually inspected: a white H is legible on the purple home marker, separate from the green vehicle point. Post-test Android had no ANR/error dialog. See [Phase 53](phase-53-report.md) for the exact command and ignored evidence paths.

### In progress

- Physical Cube-origin heartbeat localization and independent owner/release gates remain open. The Phase 52/53 changes are uncommitted; no commit or push was requested.

### Broken or risky

- Earlier Android System UI ANRs remain recorded. This one offline fixture at one emulator size does not prove appearance across devices, live telemetry or physical safety. The H nearly reaches the purple circle edge. The original checkout was moved to `C:\Users\swastik\OneDrive\Desktop\mama_gcs`; untracked `desktop.ini` was not touched.

### Next

- Keep the monitoring-only boundary. Await the hardware team's secured Cube-heartbeat trace; before any release, complete independent owner review, recovery and physical acceptance. If the home marker is revised further, rerun its pixel/expiry test and inspect a new screenshot.

### Do not touch

- Do not infer hardware acceptance from the emulator, change Cube/radio settings, enable vehicle commands, clear a populated app, or commit/push without a separate request.

## 2026-10-23 — Phase 52 visual-gate completion attempt, emulator blocked

### Done

- Retried the focused home-marker acceptance on the disposable Android 34 emulator. The first boot showed an Android System UI ANR; the second did not complete Android boot. Post-run file timestamps indicate the second boot's `-wipe-data` reset the **disposable AVD's** data despite a separate `-datadir` argument. Neither task-started emulator dismissed an ANR. See the [Phase 52 follow-up](phase-52-report.md#23-october-follow-up--requested-visual-gate-completion-attempt).

### In progress

- The post-change purple-plus-white pixel test and screenshot visual review remain unrun; the Phase 52 icon-size change is still provisional. Hardware-team Cube-heartbeat localization and owner/release gates remain open.

### Broken or risky

- The disposable emulator is currently not a healthy UI-test environment; its data may have been reset by the second boot. Existing JVM/build/lint results do not prove a rendered H, and the earlier weaker UI pass predates the change. No physical hardware or operator phone was tested.

### Next

- Restore a healthy disposable emulator, then run only the focused home-marker test and inspect its synthetic screenshot. If the H fails, investigate the MapLibre symbol path without relaxing assertions.

### Do not touch

- Do not dismiss Android ANRs, repeat the `-datadir`/`-wipe-data` combination without verifying its effect, clear a populated app, use a physical phone as a substitute, change hardware settings or enable controls. Do not commit/push without a separate request.

## 2026-10-23 — Phase 52 home-marker legibility, visual acceptance pending

### Done

- Enlarged the local in-memory H icon on the offline map and added a focused Android assertion for both purple marker and white center pixels. The prior Phase 51 screenshot showed a purple point but no discernible H. Fresh post-source-change JVM/build/lint checks passed: 389/389 JVM tests, both debug APKs built, lint 0 errors/28 warnings. See [Phase 52](phase-52-report.md).

### In progress

- Post-change pixel test and screenshot visual review remain unaccepted. The disposable emulator repeatedly showed an Android System UI ANR before that test could start; no dialog was dismissed. Hardware-team Cube-origin heartbeat localization and owner/release review remain open.

### Broken or risky

- The H-size adjustment is provisional until rendered on a healthy emulator. A pre-change, weaker white-pixel test passed once, but its screenshot was unavailable afterward and it did not verify purple pixels. It cannot establish post-change visual acceptance. The 28 lint warnings remain. No physical hardware was tested.

### Next

- Run the focused Phase 52 offline-map test on a healthy disposable emulator, inspect its screenshot for H legibility at the purple home point and verify freshness removal. If the icon is still absent, diagnose MapLibre symbol rendering without relaxing the test. Independently await the hardware team's secured heartbeat trace.

### Do not touch

- Do not bypass/dismiss an emulator ANR, use a populated phone as a test substitute, alter Cube/radio wiring or settings, or enable vehicle commands. Do not commit/push without a separate request.

## 2026-10-23 — Phase 51 software-only lint cleanup

### Done

- Audited the prior 32 lint warnings and removed four source-level warnings through Compose optional-`modifier` ordering and the existing KTX bitmap helper. Fresh lint: 0 errors/28 warnings; fresh JVM: 389/389 passed; debug and Android-test APKs built. Focused read-only-emulator UI batches passed 9/9, 23/23 and 1/1. See [Phase 51](phase-51-report.md) for exact commands, warning categories and ignored evidence paths.

### In progress

- Hardware-team Cube-origin heartbeat localization, remaining lint disposition and independent owner/release review remain open.

### Broken or risky

- The local-style map screenshot shows the purple home point, but the small white H glyph is not discernible, so that visual detail is not accepted. The 28 remaining warnings include dependency/toolchain version notices and two policy/configuration warnings. None was suppressed. No physical hardware was tested.

### Next

- If UI polish is pursued, investigate the H glyph with a targeted visual test; otherwise await the hardware team's secured read-only heartbeat trace before repeating a phone-side telemetry check.

### Do not touch

- Do not upgrade dependencies, change Bluetooth permission/orientation policy, touch Cube/radio settings or wiring, or enable vehicle commands as part of lint cleanup. Do not commit/push without a separate request.

## 2026-10-23 — Phase 50 radio-status diagnostics

### Done

- Added CRC-validated MAVLink `RADIO_STATUS` (ID 109) parsing and a separate, session-scoped radio diagnostic. The app now labels radio-only reception without treating it as a Cube heartbeat, RC data or vehicle admission. See [Phase 50](phase-50-report.md).
- Final fresh JVM run: 389 tests in 64 suites, 0 failures/errors/skips. Debug APK, Android-test APK and lint passed before a JVM-test-only export-boundary addition; final focused emulator run passed 5/5 UI tests, and a related screen batch passed 27/27. Synthetic radio screens were visually inspected. Exact commands and evidence locations are in the phase report.

### In progress

- The hardware team is localizing where the Cube-origin heartbeat stops. Independent human review and release gates remain open.

### Broken or risky

- Physical Cube/R12/T12/Bluetooth behavior was not retested in this phase. A valid radio frame is unauthenticated radio evidence, not proof of vehicle telemetry, RC reception or safe operation. Lint's 32 warnings were not individually dispositioned.

### Next

- Obtain a secured read-only trace at Cube TELEM2, R12 UART2 and the T12 phone-side stream; compare valid Cube heartbeats at each hop. Keep vehicle controls unavailable.

### Do not touch

- Do not change wiring or Cube/radio parameters, run actuators, or treat radio-only status as hardware acceptance. The user separately authorized committing and pushing this phase on 23 October.

## 2026-10-23 — blank draft persisted across app restart

### Done

- With operator approval, created a new two-point synthetic local route from an empty draft on the read-only disposable emulator, saved it, force-stopped only Mama GCS, relaunched it and reopened Plan. The app process ID changed `4406` → `5208`; the two-point count, 15,724 m estimate and **No unsaved changes** remained. Android showed no ANR/crash dialog. See the [23 October follow-up](test-report-2026-10-23.md#blank-draft-and-process-restart-follow-up--23-october-2026).

### In progress

- Independent human operator acceptance and hardware-team Cube-origin heartbeat localization remain open.

### Broken or risky

- Synthetic emulator persistence does not establish geospatial safety, Cube telemetry, physical control acceptance or production readiness. Waypoint 2 was not separately re-inspected after restart.

### Next

- Await the secured, read-only Cube heartbeat trace across TELEM2, R12 UART2 and T12 Bluetooth; keep the monitoring-only boundary. If release work resumes, obtain independent operator review and the remaining defense/recovery gates.

### Do not touch

- Do not change Cube/radio settings, wiring, actuators or populated phone data to advance this software check.

## 2026-10-23 — manual local-route walkthrough

### Done

- On the read-only disposable emulator, manually reordered the two points in the existing saved fixture, saved, navigated away and reopened Plan, exported GeoJSON to local Downloads, previewed and—after explicit operator approval—imported the same file, then saved again. The two coordinates and their order matched the export. Route review and dark/light layouts were visually inspected; upload/start remained unavailable. The final Android window check showed no ANR/crash dialog. See the [23 October test report](test-report-2026-10-23.md#manual-local-route-walkthrough--23-october-2026).

### In progress

- Hardware-team Cube-origin heartbeat localization and independent human operator acceptance remain open.

### Broken or risky

- This reused an existing two-point fixture, reopened the Plan screen rather than restarting the app process, and did not validate blank-draft creation or physical telemetry. The emulator export is local test data, not a vehicle mission.

### Next

- Await the secured read-only heartbeat trace at Cube TELEM2, R12 UART2 and phone-side T12 Bluetooth. If needed for release, separately have an operator complete a blank-draft and process-restart path.

### Do not touch

- Do not alter Cube/radio settings, wiring, actuators, populated phone data or the monitoring-only command boundary to advance this test.

## 2026-10-23 — broad software regression

### Done

- Fresh JVM run: 383/383 passed, 0 skipped. Debug/test APK builds and lint passed (0 errors, 32 warnings). On a read-only emulator, both software-only Android batches passed: 7/7 map/BLE-report and 121/121 other tests, with no ANR/crash dialog before or after. Original-resolution map captures and a disconnected app-launch screenshot were inspected. See the [23 October test report](test-report-2026-10-23.md).

### In progress

- Physical Cube-origin heartbeat localization and an independent manual operator path remain unverified.

### Broken or risky

- Four physical BLE-remote methods were excluded, and emulator tests do not verify Cube/R12/T12 telemetry or physical safety. The full software result is not production readiness.

### Next

- Have the hardware team trace Cube heartbeat read-only through TELEM2 → R12 UART2 → T12 Bluetooth on the identified setup; then compare Mama GCS. Keep physical controls unavailable.

### Do not touch

- No Cube/radio settings, wiring, actuators, populated phone data, production secrets or historical test evidence should be altered as a shortcut.

## 2026-10-23 — Phase 49 emulator acceptance completed

### Done

- On a read-only disposable emulator, the focused `ClassicConnectionCheckUiTest` passed all 3 tests after correcting a test-only Compose semantics assertion. Light/dark diagnosis-card screenshots were visually inspected; pre/post Android window checks showed no ANR/crash dialog. The earlier ADB block and first failed assertion remain in the [Phase 49 report](phase-49-report.md).

### In progress

- Physical Cube-origin heartbeat tracing remains separate; synthetic UI acceptance does not resolve the hardware telemetry path.

### Broken or risky

- The full Android suite, manual installed-app path and physical acceptance were not run in Phase 49. No rover-control capability is approved.

### Next

- Perform the hardware-team-secured read-only comparison at Cube TELEM2, R12 UART2 and the phone-side T12 Bluetooth link. Consider radio-only `RADIO_STATUS` diagnostics only after separate review.

### Do not touch

- Do not change Cube/radio parameters or wiring, run actuator commands, clear the populated phone, or interpret synthetic test data as physical proof.

## 2026-10-23 — T12 radio-status comparison

### Done

- Reconciled the 22 October QGroundControl and Mama GCS screenshots in the [hardware record](hardware-integration.md#23-october-2026--phone-side-comparison-and-next-isolation-test). QGC parsed `RADIO_STATUS (109)` from component 68 on the tested Bluetooth link; the operator did not see a Cube `HEARTBEAT (0)`. Mama GCS's separate Classic session had 126,757 bytes but zero supported decoded messages. Its parser intentionally does not decode `RADIO_STATUS`, so those results are compatible and do not identify a failed hardware hop.
- Recorded the operator's R12 UART2, crossed TX/RX, 57,600 baud and forwarding reports as reports, alongside the earlier live Cube SERIAL2 readback. No app or hardware behavior changed.

### In progress

- Localize where Cube-origin heartbeat stops using a secured read-only comparison at Cube TELEM2, R12 UART2 and the phone-side T12 Bluetooth link. Phase 49 emulator visual acceptance remains open separately.

### Broken or risky

- QGC radio-status reception establishes a radio message, not Cube liveness. Raw start-byte and checksum counters are not validated packet-loss or fault-location measurements. No physical telemetry or control acceptance is established.

### Next

- Ask the hardware team for a bounded same-setup heartbeat trace with source IDs at each hop. If QGC receives a Cube heartbeat on the same Bluetooth path while Mama GCS does not, inspect app transport/parser/source filtering. A later approved app phase may add validated, radio-only `RADIO_STATUS` visibility without satisfying Cube heartbeat gates.

### Do not touch

- Preserve existing Phase 49 documentation edits and historical evidence. Do not change Cube/radio parameters or wiring, run actuator commands, or treat a radio message as an authenticated vehicle.

## 2026-10-22 — Phase 49 visual acceptance attempt

### Done

- Attempted the approved disposable-emulator visual acceptance for the Phase 48 Classic stream diagnosis. Existing debug and Android-test APKs were available.
- ADB could not start its server and listed no emulator/device, so no APK was installed and no synthetic UI or physical-phone test was run. See [Phase 49](phase-49-report.md).

### In progress

- Phase 49 remains open pending a healthy disposable emulator and functioning ADB server.

### Broken or risky

- This is an environment block, not visual acceptance. Do not claim the diagnosis card passed screenshot review. Do not dismiss Android ANRs or use the populated phone as a software fixture.

### Next

- Repair/start the disposable emulator and ADB server, then run `ClassicConnectionCheckUiTest` with pre/post Android health checks and inspect light/dark captures.

### Do not touch

- Do not alter Cube/R12/T12 wiring or parameters, operate the rover, clear app data, or use the physical phone for instrumentation.

## 2026-10-22 — Phase 48 Classic telemetry-stream diagnosis

### Done

- Added a read-only diagnosis card to **Application settings → Bluetooth / HC-05** only for fresh Classic bytes with no supported validated MAVLink. Existing counters select one bounded category: no MAVLink start-byte candidates, rejected frame candidates, unverified unsupported-ID candidates or no more-specific validated-frame evidence. It names a safe next check but explicitly cannot determine wrong baud, R12 UART, TX/RX, noise or any physical cause. See [Phase 48](phase-48-report.md) and [decision D-048-01](DECISIONS.md#d-048-01-classify-undecoded-classic-receive-evidence-without-identifying-a-physical-fault).
- Fresh verification on 22 October: `:app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --no-daemon --max-workers=1 --console=plain` passed in 7m57s. XML reports 383 JVM tests across 63 suites, 0 failures/errors/skips; both APKs compiled; lint reports 0 errors/32 warnings. The synthetic Android UI test compiled but did not execute because no verified disposable device was available in this session.
- Updated the hardware record with a user-supplied 21 October Mission Planner live readback: current `SERIAL2_PROTOCOL=2` and `SERIAL2_BAUD=57` (MAVLink 2 / 57600). The older accepted `.param` file differs and must not be written to the Cube as a reconciliation step.

### In progress

- Hardware acceptance remains blocked on the receiver side: identify the R12 UART carrying the Cube TELEM2 route, TX/RX/GND continuity, and its serial forwarding configuration. Current Classic bytes have not produced a supported MAVLink message, Cube heartbeat or RC sample.

### Broken or risky

- The Phase 48 diagnosis is a UI interpretation of existing counters, not a test of wiring, receiver configuration, baud, electrical signal quality, radio forwarding, Cube identity or safe operation. Movement, arming and app emergency-stop commands remain unavailable.
- Android visual acceptance for this new card remains open. The known disposable-emulator/System UI ANR history is unchanged; do not use a populated phone as an instrumented test fixture or dismiss an ANR to obtain a pass.

### Next

- Run the focused `ClassicConnectionCheckUiTest` on a healthy verified disposable emulator, inspect the diagnosis card in light/dark themes and record post-run Android health. Separately, after the R12 details are established with a secured read-only procedure, repeat the Classic receive test and require supported decoded MAVLink, a selected-autopilot heartbeat and fresh `RC_CHANNELS`.

### Do not touch

- Do not write Cube parameters, infer receiver pinout from wire colors, disconnect/reconnect live wiring, move sticks, arm, or issue vehicle commands. Preserve the older parameter export and historical bench evidence.

## 2026-10-21 — physical Classic telemetry follow-up

### Done

- The operator confirms receiver telemetry is wired to Cube **TELEM2**, separately from **SBUS → RCIN**. The supplied photos show TELEM2 occupied and the R12 Multi Link V1.0 UART1/UART2/SBUS labels, but the connector hides which UART pair and exact signal pin order are used.
- Read-only phone inspection during an active Classic session (`T12_131`) found 202 chunks / 53,084 bytes, 2,392 MAVLink 1 start-byte candidates, 0 MAVLink 2 candidates, 0 supported decoded messages, 782 checksum failures and 1,597 unverified unsupported-ID candidates. Last input was 0 seconds ago. Mama GCS showed `Link lost · Setup` and `No sample received`.

### In progress

- Hardware person to identify whether the TELEM2 cable uses R12 UART1 or UART2 and verify TX↔RX, RX↔TX and GND wiring with power off. No physical pin order is inferred from wire color or the label.
- The live Cube `SERIAL2_PROTOCOL=2` / `SERIAL2_BAUD=57` readback is recorded in the current hardware record. Preserve the different older parameter file, but do not write it to the Cube.

### Broken or risky

- Current app receive is byte-active but has no validated supported MAVLink, heartbeat or RC sample. This is not Cube-link acceptance and does not authorize movement, arming or any other hardware command.
- The Phase 47 implementation-time note that hardware was unavailable is historical; this later same-day bench observation supersedes it for current status. It does not retroactively validate the telemetry stream.

### Next

- Obtain the R12 UART choice/pin map and a fresh read-only SERIAL2 parameter readback; then repeat the bounded Classic receive check and require supported decoded messages, a selected-autopilot heartbeat, and fresh RC_CHANNELS before claiming telemetry acceptance.

### Do not touch

- Do not change Cube parameters, disconnect/reconnect live wiring, move sticks, arm, or issue vehicle commands as part of this diagnosis. Preserve the populated phone and all historical test evidence.

## 2026-10-21 — Phase 47 plain-language Classic UI

### Done

- Added a short stage-derived explanation above the existing Bluetooth Classic/HC-05 technical checklist, without changing receive assessment, parser, transport, trust filtering, storage or command behavior. See [Phase 47](phase-47-report.md) and [decision D-047-01](DECISIONS.md#d-047-01-add-plain-language-classic-receive-status-without-changing-evidence).
- Fresh final Gradle run: 382 JVM tests/63 suites, 0 failures/errors/skips; app and Android-test APKs built; lint 0 errors/32 warnings. The new synthetic Android test compiled but did not execute.

### In progress

- Visual acceptance of the new text in light/dark themes is pending a healthy verified disposable emulator. Phase 46's targeted visual check is separately recorded; broader UI visual acceptance remains open.

### Broken or risky

- The disposable emulator showed a `com.android.systemui` ANR before Phase 47 APK installation/instrumentation; it was stopped without dismissing the dialog or clearing data. This repeats the environmental risk already recorded in Phase 46 and is not a passing visual check.
- At implementation time, hardware was unavailable. Earlier Classic bytes were not validated as supported MAVLink. A prior read-only Mission Planner observation was recorded as TELEM1/MAVLink2/57600, but later user-confirmed wiring is TELEM2 and the accepted parameter export disagrees with the recorded SERIAL2 settings; see the newer physical telemetry follow-up above. Neither Cube identity nor physical control readiness is established.

### Next

- On a healthy verified disposable emulator, run the focused `ClassicConnectionPlainLanguageUiTest`, inspect its two theme captures and Android health, then run the broader current UI inventory before any release claim. Keep the separate secured hardware diagnosis for when the identified setup is available.

### Do not touch

- Preserve Phase 46's existing dirty files and the operator's populated phone. Do not weaken safety wording, dismiss ANRs, modify hardware settings, enable vehicle commands or commit/push without authorization.

## 2026-10-21 — Phase 46 visual acceptance attempt

### Done

- Created a fresh disposable API 34 `MamaPhase46` AVD under ignored `app/build/` and installed the Phase 45 app/test APKs on that AVD only. See the [Phase 46 report](phase-46-report.md) for the test choice, legacy AVD-manager failure and exact scope.
- The first acceptance attempt stopped before instrumentation because Android System UI showed an ANR. A clean lower-memory retry then passed the original `ClassicConnectionCheckUiTest` **3/3** with no post-run Android error; synthetic light/dark top-of-panel captures were inspected and showed legible checklist rows. The safety guidance was below the captured viewport.
- Strengthened only that synthetic UI test to assert/record bottom-of-page visibility in both themes. Test APK rebuild and lint passed (0 errors/32 warnings). An ANR blocked the first attempt with the updated APK, but a final clean boot without reinstall passed the strengthened fixture **3/3**; four light/dark top/bottom captures were inspected and post-run Android health was clean. Evidence and both earlier ANRs remain in [Phase 46](phase-46-report.md). The verified disposable emulator was stopped without clearing data or dismissing dialogs. Production app and hardware code did not change.

### In progress

- Targeted Phase 45 Classic checklist visual acceptance is complete. No further Phase 46 test is running. Broader Android suite and physical acceptance remain separate open work.

### Broken or risky

- `com.android.systemui` ANR recurred after APK installs, including once with about 2.4 GB host RAM free. Clean-boot tests passed, but causation and broader emulator stability are not established. Do not dismiss ANRs or treat this targeted pass as a full UI/endurance qualification.
- The latest physical Classic stream still lacks validated supported MAVLink, heartbeat and RC evidence. The safety/release gaps below are unchanged.

### Next

- Before a release claim, run the complete current UI inventory on a healthy disposable emulator and complete the release gate. Keep the separate secured read-only Cube/R12/T12 bench observation for when that setup is available; the latest real stream is still undecoded.

### Do not touch

- Do not run synthetic UI fixtures on a populated phone, clear operator data, weaken the acceptance runner, change Cube/radio/VESC settings or enable vehicle commands. No commit/push was requested for this phase.

## 2026-10-21 — Phase 45 Classic RC receive evidence

### Done

- From clean `main` at `ced11d690dbdad392bdb4b9ab465266feb59c3d7`, Phase 45 added a separate, read-only fresh `RC_CHANNELS` indication to the Classic checklist and explicit evidence report. It requires current Classic session, fresh selected-autopilot heartbeat, accepted RC observation and fresh RC state. Parser, transport, source selection, storage, parameters and command paths did not change. See [Phase 45](phase-45-report.md) and [decision D-045-01](DECISIONS.md).
- Fresh Gradle run completed: 381 JVM tests/62 suites, no failures/errors/skips; debug and Android-test APK builds passed; lint 0 errors/32 warnings. Instrumentation compiled but did not run. The user subsequently authorized a focused Phase 45 commit and push; check Git history and remote status for their actual outcome.

### In progress

- Emulator visual execution is open: ADB had no attached device and existing AVDs were not established as disposable. The new UI test compiled but has no executed screenshot review.

### Broken or risky

- Latest supplied physical bench session still shows Classic bytes but zero validated supported MAVLink; no current Cube heartbeat or RC has been independently observed. The new RC indicator will remain `NOT CONFIRMED` until the existing receive chain validates such data. Its `FRESH` state would still not prove physical stick movement, SBUS wiring or safe control.
- The Phase 44 release, speed/failsafe, authenticated-source, recovery and ANR caveats below remain unresolved. Do not label the app rover-control-ready.

### Next

- On a verified disposable emulator with adequate resources, run `ClassicConnectionCheckUiTest`, inspect the captured checklist in both themes, and record device health after the run. Do not use a populated phone as a test fixture.
- If the identified Cube/R12/T12 setup is available under a hardware-team-secured read-only procedure with outputs isolated, compare current Classic byte counts, checksum-validated supported messages, fresh selected-autopilot heartbeat and RC_CHANNELS. Preserve a sanitized evidence report. No parameter changes, arming or actuator commands.

### Do not touch

- Preserve the accepted [hardware record](hardware-integration.md) and all historical failures. Keep vehicle commands unavailable; do not infer hardware safety or identity from a receive indicator. Do not clear app data, operate hardware, or commit/push without the corresponding authorization.

## 2026-10-19 - Phase 44 documentation baseline

### Done

- Phase 44 adds repository instructions, this handover, [decisions](DECISIONS.md), [testing](TESTING.md) and [rollback](ROLLBACK.md) guidance; see the [phase report](phase-44-report.md) for validation and scope. No app, build, dependency, test or hardware behavior is changed.
- Starting source baseline: `c0406127ec3e2c84af60c514531924dc777c0816` on `main`, clean and synchronized with `origin/main` at inspection. The implementation task left Phase 44 uncommitted; the user subsequently authorized committing and pushing this seven-document change. Use Git history and remote status for the resulting revision/synchronization, not the starting baseline.
- Implemented app scope: read-only supported MAVLink reception over Classic/BLE/UDP; diagnostics and explicit report exports; RC/PWM and local RC activity observation; online maps; local mission drafting/recovery/library/exchange; local parameter-file review; local accounts and encrypted account/audit storage. See [README](../README.md) for precise limits.
- Historical Phase 43 evidence: 380 JVM tests in 62 suites passed; the final targeted UI run passed 14 tests, including repaired PWM switching. Lint: 0 errors, 32 warnings. These tests are not rerun by Phase 44; [TESTING](TESTING.md) separates their scope from earlier full-suite evidence.
- Phase 44 documentation checks passed: seven-document scope, 112 relative links, one heading fragment, seven PowerShell examples parsed without execution, whitespace/conflict/fence checks and scoped obvious-secret-pattern review. These are documentation checks, not app or hardware tests.

### In progress

- Phase 44 documentation implementation and verification are complete. The commit/push follow-up is authorized; that request does not establish human diff review, release approval or hardware acceptance. No application implementation or hardware test is running. A subsequent technical phase needs its own bounded proposal and approval.

### Broken or risky

- Latest supplied physical bench screenshots show Classic bytes but no validated supported MAVLink messages; current Cube heartbeat/RC reception is not established. Root cause is unproven. Earlier user-reported reception and remote-only GATT continuity are not acceptance of this failing session.
- The final 14-test UI run passed its assertions, but a post-run Android system ANR was observed. Do not call it an error-free stability soak or a full current-suite run.
- Actual speed enforcement, physical stop, link-loss response, manual takeover and motor behavior remain unverified. Controls remain unavailable. Local accounts and CRC do not authenticate the vehicle.
- The accepted file's cruise target conflicts with the confirmed 8 km/h maximum and its failsafe settings do not establish a guaranteed stop. Preserve these recorded gaps; do not silently change parameters.
- No production-qualified artifact/recovery drill or owner teach-back is established. Deeper flow/data/threat/failure/defense records and release security/device testing remain future work, not completed by these documents.

### Next

- Propose a read-only bench diagnosis of the current serial stream: distinguish transport bytes, validated frames, selected-autopilot heartbeat and fresh RC_CHANNELS using existing diagnostics. First obtain current setup availability/authorization, not already-recorded model/baud/speed answers. No arming, parameter changes or actuator commands.
- Before a release claim, run the complete current software inventory on a healthy environment, complete scoped hardware acceptance, preserve evidence and complete the [release gate](TESTING.md).

### Do not touch

- Preserve the [accepted hardware/parameter record](hardware-integration.md). It retains Cube Orange family, Skydroid T12/R12 Multi Link V1.0, remote-name history, user-confirmed TELEM2 plus separate SBUS/RCIN, the parameter-file values and 8 km/h maximum. Exact R12 UART pins and the current live SERIAL2 configuration remain unresolved. These are not independently verified physical behavior. Do not repeat old questions without a new conflict.
- Keep command paths unavailable; protect auth, trust filtering, storage and safety boundaries under [security](security.md) and [project instructions](../AGENTS.md).
- No raw telemetry or user secrets in Git; no app-data clearing/uninstall, destructive rollback, automatic commit/push or hardware operation. Preserve old reports and unrelated changes.
