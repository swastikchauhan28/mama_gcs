# Phase 306 — Two-session Zenoh loopback lifecycle

## Goal, path and limits

Owner-approved test-only extension of Phase 305. Baseline `fac52f42504b5d36097e860a2d32ebb7ee9bd929`, clean isolated checkout. The test input is a fixed synthetic string under `probe/zenoh/two-peer`; the listener and connector are two distinct Zenoh sessions in the standalone Android probe. The callback writes only to a four-element in-memory queue; the test reads it with bounded waits. No payload is stored or exported.

One peer listens only on `127.0.0.1`; the other connects only to that address. Multicast and gossip discovery are disabled. Closing the sender must reject a subsequent put; opening a new sender must restore delivery to the still-running subscriber. The chosen manual reopen checks lifecycle behavior, not automatic reconnection. The fixed port can collide with another process. `INTERNET` permission is present only in the separate probe package, inherited from Phase 305. No production app, rover, phone, caster, command path or remote address is involved.

The alternative of waiting for the rover bridge contract would leave the separate-peer SDK behavior untested. A live endpoint is outside this phase. Success cannot prove that traffic traversed TCP or that the running rover accepts these messages; no packet capture or deployed schema is available. Revisit when the builder supplies the reviewed bridge keys, payloads, identity/security and lifecycle contract.

## Verification

- `./gradlew.bat -p tools/zenoh_sdk_probe :probe:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` succeeded: 47 tasks, 4 executed and 43 up-to-date. The new Kotlin instrumentation source compiled; this did not rerun the production app suite or lint because no production files changed.
- The already-running `Swastik_phone` AVD reported `Application Not Responding: com.android.systemui` in `dumpsys window`. No test was run there and the dialog was not dismissed. That emulator was shut down without a data reset. The existing Pixel 3a AVD was then started; `sys.boot_completed=1`, Android API 34 and no `Application Not Responding:` or `Application Error:` window were observed before installation. Host free RAM was approximately 1.25 GB after boot, so the result is a focused run rather than an endurance test.
- Installed only the separate `com.mamagcs.zenohprobe` and instrumentation APKs. `adb -s emulator-5554 shell am instrument -w -r com.mamagcs.zenohprobe.test/androidx.test.runner.AndroidJUnitRunner` returned `OK (2 tests)` in 0.672 seconds: the Phase 305 single-session test and the new two-session close/reopen test both passed. The new test asserted the first distinct sender's payload arrived, its post-close put failed, no callback arrived during the bounded quiet interval, and a new sender's fresh payload arrived. This does not independently prove TCP packets traversed the loopback socket; no capture was taken.
- The post-test Pixel 3a check still showed boot complete and no Android ANR/application-error window. Both probe packages were uninstalled successfully and the Pixel 3a instance started for this test was shut down. No Mama GCS package, physical phone, rover, credentials or customer data were touched.
- Final `git status --short --untracked-files=all` showed only the new test and three phase records; `git diff --check` had no whitespace errors, `git diff -- app` was empty, and a scoped secret-pattern scan returned no matches. The two new untracked files were read directly because ordinary `git diff` does not include them. This is a human review guide, not a claim of owner review.

## Recovery

No production state or app data changes. Remove only this phase's test and documentation after review if the sample needs to be reverted. Do not infer physical safety or deploy a command path from this test.
