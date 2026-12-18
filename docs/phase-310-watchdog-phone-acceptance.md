# Phase 310 — synthetic watchdog acceptance on the owner's phone

## Goal and boundary

After Phase 309's emulator System UI ANR, the owner approved a healthy-phone check of the status-only app screen. Baseline was clean commit `1bf5354a415f87568904d3dceb9905769ca1a3d6`, already pushed to `origin/main`. Model GPT-6; exact build unavailable. This phase changes no production code, dependencies, permissions or rover protocol. It does not contact the rover, watchdog port 5766, caster or Cube, and it does not send a startup or movement command.

## Test path and results

ADB initially reported the phone unauthorized. After the owner allowed USB debugging, restarting the local ADB server produced an authorized connection. Before installing, Mama GCS was not running, and the test screenshot path did not exist. The owner was asked to keep rover and NTRIP sessions stopped. The existing Phase 309 debug app and matching Android test APK were installed with `adb install -r`; both installations returned `Success` and did not request a data wipe.

On the authorized phone, `adb shell am instrument -w -e class com.mamadrones.gcs.RoverWatchdogStatusProtocolTest com.mamadrones.gcs.test/androidx.test.runner.AndroidJUnitRunner` returned `OK (6 tests)`. These tests use fake loopback peers or reject an invalid public address before connecting; the sixth test confirms cancellation prevents socket connection. The focused `RoverWorkspaceUiTest#landscapeWatchdogScreenIsStatusOnlyAndRejectsPublicHost` run returned `OK (1 test)`. It opened Systems → Rover software status in landscape, entered an invalid public address and confirmed the local validation message without opening a rover socket.

The raw screenshot was pulled to ignored local QA output at `app/build/phase310-watchdog-phone-raw.png` and visually inspected. It shows the status heading, No recent status, unverified-report warning, local IPv4 field, Check status button and physical-stop footer without a system error dialog or clipped primary control. The synthetic screenshot created on the phone was removed after the local copy was obtained. System rotation values remained `accelerometer_rotation=1`, `user_rotation=0` before and after. Mama GCS was not running after instrumentation ended.

## Interpretation and next gate

The Phase 309 emulator visual blocker is closed for this synthetic phone path. This establishes the app's local screen layout and test protocol on one phone; it does not establish live port 5766 compatibility, authenticated rover identity, ROS 2 readiness, physical motor stop, or safe startup. The builder-supplied watchdog source still describes an unauthenticated plain TCP listener with process-control commands. A reported RUNNING value is only a process report. Before an app Start control, obtain installed-service identity, authenticated transport, server-side armed/stop gates, readiness semantics and a secured physical test procedure. Owner diff review and the customer release gate remain open.

At phase completion, no commit or push had been requested. The Phase 309 production code remains at `1bf5354`.

2026-12-18 follow-up: the owner requested that this documentation-only phase be committed and pushed. See Git history for the resulting revision; the recorded phone test results are unchanged.
