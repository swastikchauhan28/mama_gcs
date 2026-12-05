# Phase 265 — Bluetooth NTRIP failure-path regression without a Cube

## Decision drafted before test changes — 2026-12-05

- Approval and baseline: the owner approved a test-only, Cube-free follow-up for repeated GGA, stale GPS, caster input limit and cancellation. Baseline HEAD is `2f81378ea1104f21e91149fc82ade4271f37f7d3`. Existing unrelated demo/recovery/output edits and handover changes are dirty and must be preserved. AI model/version: GPT-6 family; exact build unavailable.
- Flow and trust boundaries: synthetic localhost NTRIP caster → production `NtripCasterClient` → production `ClassicNtripWorker` → typed `BluetoothTransport.sendCorrection` → fake Classic socket MAVLink 233 writes. A synthetic fresh heartbeat gates the selected link. Caster bytes and fake radio telemetry are untrusted test inputs. No live caster, phone, Cube, T12/R12, motor output or field location is used.
- Alternatives: wait for Cube, rely on the two Phase 264 happy/heartbeat tests, or add bounded failure-path tests against the production worker. Choose the last option because it checks safety stops without changing production code or claiming physical acceptance. The user approved this bounded test-only plan after the required proposal.
- Cases and expected outcome: a synthetic clock advances past ten seconds to verify a second GGA write; a missing fresh GGA before a correction prevents the typed send and records GPS_UNAVAILABLE; more than 256 KiB of caster body bytes inside one minute stops before a violating chunk can be framed or forwarded and records INPUT_LIMIT; coroutine cancellation stops the worker, closes the caster and publishes inactive without a subsequent correction write. Keep each fixture bounded with timeouts and assert terminal state and zero or exact fake-socket writes. No runtime behavior, permission, dependency, destination, credential handling, UI, storage or generic command change is authorized.
- Test data and limits: use synthetic NMEA position and credentials only. The local caster is bound to 127.0.0.1; messages are generated in memory and discarded. Fake clock offset and at most one in-process worker state list are session-local. The existing 2048-byte read, RTCM3 CRC and 256 KiB/min production cap remain. Revisit the plan if a test exposes a production defect: report the failure and seek separate review before changing the send boundary.
- Risks and rollback: socket scheduling can make a timing test flaky; use explicit latch/future and bounded waits, not long arbitrary sleeps. A false test pass can hide a path not exercised, so assert both output packets and terminal log/state. Rollback is removing this test-only delta and report while retaining unrelated dirty files. HEAD is a source baseline, not a certified physical release. No rollback or hardware action is authorized.

## Verification plan

Run the focused JVM class and inspect its XML. Run the offline full JVM/APK/lint gate in `docs/TESTING.md`, inspect exact results and scoped diff/secret patterns. An isolated exact-source focused check may be used if dirty-tree edits could mask a build mismatch. Android visual checks are unnecessary because UI is unchanged. This phase cannot prove the T12/R12 reverse path, Cube acceptance, RTK FIX or field accuracy.

## Status at decision time

In progress. Actual results and gaps will be appended below.

## Implementation and verification — 2026-12-05

- Extended only `ClassicNtripLoopbackIntegrationTest` and its localhost fixture. No production source, UI, permission, dependency, destination, credential handling, persistence, transport command or hardware setting changed. The fixture retains a bounded synthetic request/GGA parser and fake Classic socket. A scripted caster waits for GGA before any correction data.
- Repeated GGA: a synthetic elapsed-clock jump crosses the ten-second worker cadence; the caster sees two checksum-valid synthetic GGA lines before releasing one valid RTCM frame, and the bounded log counts two writes. This checks the worker scheduling branch; it does not validate real Cube GPS freshness or wall-clock timing.
- Stale position: the fixture makes the current-GGA callback unavailable after the first forwarded frame. A second CRC-valid frame is classified as validated but never written to Bluetooth; the worker records GPS_UNAVAILABLE and ends. This isolates the per-correction freshness gate.
- Input cap: 256 KiB of non-RTCM body data followed by a valid frame crosses the worker's minute budget. The worker records INPUT_LIMIT before framing/forwarding the violating chunk; the fake socket has no correction writes.
- Cancellation: a caster holds its accepted connection open without RTCM. Cancelling the worker coroutine closes the socket, publishes inactive after cleanup and yields no correction write. A bounded future observes caster-side EOF. This checks worker cancellation, not Android background lifecycle wiring.
- Focused command: `.\gradlew.bat :app:testDebugUnitTest --tests com.mamadrones.gcs.data.transport.bluetooth.ClassicNtripLoopbackIntegrationTest --offline --no-daemon --max-workers=1 --console=plain` — BUILD SUCCESSFUL in 1m 13s; JUnit XML: 6 tests, 0 failures/errors/skips. The prior two cases remained intact.
- Full dirty-tree gate: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` — BUILD SUCCESSFUL in 6m 44s; JUnit XML: 599 tests in 98 suites, 0 failures/errors/skips. Both APK assembly tasks completed; the Android test APK was up-to-date and was not run on a device. Lint report: 0 errors, 9 warnings. This full run executed the six-test class again with no failures.
- Evidence: `app/build/test-results/testDebugUnitTest/`, `app/build/reports/lint-results-debug.txt`, and ignored `app/build/phase265-evidence-20261205/classic-ntrip-worker-junit.xml`. The prior Phase 264 isolated exact-source check covers the unchanged production worker; this phase changed only the JVM fixture. No visual test was needed because UI is unchanged.

## Status and remaining checks

Approved test-only phase complete. At the original verification time it was uncommitted/unpushed; the owner subsequently authorized a scoped commit and push. Check Git history for delivery status. The synthetic callback, fake elapsed clock, localhost caster and fake radio establish app-side failure stops only. They cannot prove the phone lifecycle, T12/R12 reverse radio path, Cube correction acceptance, reason for RTK FLOAT, RTK FIX or field accuracy. The actual selected Cube's GPS_RTK/GPS2_RTK report presence and age remain for a separately secured read-only observation when hardware is available. Do not use these tests as physical release acceptance.

## Delivery review — 2026-12-05

The saved focused JUnit XML was reopened: six tests, zero failures/errors/skips. The lint report remains present. These are prior Phase 265 results, not fresh reruns in this delivery review. The test diff remains limited to the localhost/fake-radio fixture; `git diff --check` found no whitespace errors. No live service, phone, Cube or radio was used during delivery review.
