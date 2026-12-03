# Phase 262 — read-only receiver RTK telemetry

## Goal and baseline

The owner approved a bounded, passive display of selected-Cube GPS_RTK and GPS2_RTK reports beside the current-session RTK log. Baseline HEAD: f2975f4db4f82e891480e2a450a0e62874c6f797; Phase 261 and unrelated work were already dirty and must be preserved. See D-262-01 for alternatives, limits and rollback. The physical Cube's message availability is unverified.

## Execution path and trust boundary

Transport bytes → MAVLink parser CRC/length checks → selected-autopilot admission in MavlinkSession → router → volatile VehicleState → read-only Bluetooth/TCP receiver panel. No NTRIP, GGA, correction sender, command path or Cube configuration changes are authorized.

## Verification and evidence

- Focused parser/session/model tests and both APK assemblies passed after correcting a test-only reflection assertion to ignore Kotlin's static compiler metadata. The full offline gate then found two catalog expectations still describing 12 messages; they were updated to exercise GPS_RTK and GPS2_RTK rather than suppress failures.
- Final full offline command: .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain. BUILD SUCCESSFUL in 7m 5s. The JVM task executed: 593 tests in 97 suites, zero failures/errors/skips. Both APK assemblies completed (most tasks up-to-date); lint reported 0 errors and 19 warnings.
- Synthetic tests cover V1/V2 message decoding, wire CRC/length rejection, selected system/component admission, pre-heartbeat and other-source filtering, session reset, and five-second monotonic aging. The Android-test APK compiled with a primary/secondary panel test and a disconnected TCP empty-state test. Neither Android method ran.
- Existing Swastik_phone and Pixel 3a AVDs each completed boot, but their required 30-second preflight found a System UI ANR dialog before app installation. No dialog was dismissed, no APK was installed, and no UI result or screenshot is claimed. Read-only evidence: app/build/phase262-swastik-preflight-20261203 and app/build/phase262-pixel-preflight-20261203. Both AVDs were stopped.
- Git diff --check found no whitespace errors. A scoped review found no new dependency, destination, credential storage, GGA path, RTCM sender or vehicle command. The broad worktree also contains pre-existing Phase 261 and unrelated demo/recovery/output changes; they remain uncommitted.

## Status, limitations and rollback

The passive code and host checks are complete; final-source Android visual acceptance remains open because both existing AVDs failed platform health before testing. No live Cube, caster, phone or motor/ESC system was operated. Physical message availability is unknown. An absent GPS_RTK/GPS2_RTK report does not diagnose the receiver, and a report or app-side RTCM write does not establish RTK accuracy. The health code remains uninterpreted.

The operator can later run the two synthetic Android methods on a healthy approved device, then compare a secured, operator-started live session if separately authorized. To reverse this change, review a scoped inverse of the parser, state and panel changes, build and test a compatible debug artifact, and install it without clearing app data. HEAD is only a source baseline, not a verified good release. At verification time, no rollback, commit, push or customer release had been performed.

## 2026-12-03 clean-source correction and USB phone acceptance

A clean isolated checkout of the pushed RTK commit 73af0b3 failed Kotlin compilation: MamaGcsApp still declared a three-argument Classic NTRIP callback while MainActivity and ClassicBluetoothViewModel use four arguments. The earlier full gate had compiled the matching fourth argument from an unrelated uncommitted navigation edit. The missing one-line callback correction was isolated from that edit, tested, and committed/pushed as a7c342d. No NTRIP request, GGA, RTCM or vehicle-command behavior changed.

The isolated source with this correction passed .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain (BUILD SUCCESSFUL in 8m 4s): 593 JVM tests in 97 suites, zero failures/errors/skips; both APKs assembled. A separate :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain passed in 6m 39s with 0 errors and 9 warnings. The original local.properties was accessed through a temporary hard link for the isolated build; the link was removed after each run without displaying or changing the values.

On USB phone A059, the isolated debug and Android-test APKs both installed with adb install -r, without clearing app data. Only syntheticSelectedCubeReceiverReportsShowAgeAndRawHealth and tcpRtkPanelStartsWithNoStreamEvidence ran: OK (2 tests) in 5.913 s. The post-test Android window check found no error dialog. The pulled screenshot shows legible primary fresh and secondary stale report labels, counts, raw health codes, baseline rates and satellites, with no real Cube or caster connection. Evidence is under ignored app/build/phase262-phone-acceptance-20261203, including instrumentation.txt, window-after.txt and phase262-rtk-receiver-synthetic.png. The screenshot and test runner use synthetic state; no physical receiver-message availability or RTK accuracy was established. The earlier emulator ANRs remain historical failures.
