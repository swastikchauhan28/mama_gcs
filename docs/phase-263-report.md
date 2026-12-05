# Phase 263 — Cube-free GGA-to-RTCM loopback regression

## Decision drafted before implementation — 2026-12-03

- Context: the owner approved a Cube-free regression for the GGA-triggered correction path after the physical Cube became unavailable. Baseline HEAD is `0208d672168e6e68d97b507a0ab23a968de9b0c5`; unrelated demo/recovery/output edits already exist and must be preserved. AI model: Codex based on GPT-6; exact build unavailable.
- Alternatives: wait for hardware; extend isolated GGA/framer unit tests only; or use a loopback caster plus existing fake Classic socket and real production client/framer/encoder/status classes. Choose the loopback contract because it checks the bytes crossing component boundaries without live credentials, external network destinations, Cube parameters, or an Android install.
- Scope: test code and records only. The fixture waits for a synthetic GGA sentence, then emits valid and corrupt RTCM and closes. The fixture presents a fresh synthetic selected Cube heartbeat before using the existing Classic correction write API. Assert only validated frames become MAVLink 233, counters distinguish caster input from forwarding/rejection, and the session log records a credential-free close. No production NTRIP, GGA, receiver, command, permission, dependency, or persistence change is planned.
- Cost and limits: loopback and fake socket cannot prove the Android ViewModel scheduling, radio reverse path, receiver correction acceptance, RTK FIX, or field accuracy. If the test exposes a production defect, stop and review a separate correction before changing production behavior. Revisit the physical check when the Cube is available.

## Planned verification

Run the focused loopback JVM test and the existing offline Gradle JVM/APK/lint gate. Review the exact changed-file diff, test result XML, lint result, and any credential-like strings. The synthetic check must never contact the private caster or operate hardware.

## Status at decision time

In progress. Actual results and remaining gaps are recorded below.


## 2026-12-03 implementation and verification

Added `ClassicNtripLoopbackIntegrationTest` in the existing Bluetooth test package. Its fake Classic socket receives a synthetic MAVLink heartbeat. A loopback-only NTRIP caster accepts the normal request, withholds all RTCM until a synthetic checksum-valid GGA is sent, then streams a split 400-byte type-1005 frame, one CRC-corrupt frame, and a type-1075 frame before closing. The test uses the production NTRIP client, RTCM framer, stream counter, MAVLink encoder, Classic correction write API and bounded RTK session log. It verifies two validated/forwarded frames, one rejection, exact caster-body byte total, four outgoing MAVLink packets all carrying message 233, reconstructed correction payloads, one GGA write, and a terminal CASTER_CLOSED log event. No production source, new dependency, destination, permission, persistence or command path changed.

The first focused compile failed on a missing test import for `ClassicConnectionCheck`; the import was added, and the rerun passed. Focused command: `.\gradlew.bat :app:testDebugUnitTest --tests com.mamadrones.gcs.data.transport.bluetooth.ClassicNtripLoopbackIntegrationTest --offline --no-daemon --max-workers=1 --console=plain`; BUILD SUCCESSFUL in 2m 13s. Its JUnit XML reports 1 test, 0 failures/errors/skips, 0.631 s execution.

Full offline gate: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain`; BUILD SUCCESSFUL in 6m 28s. JUnit XML reports 594 tests in 98 suites, 0 failures/errors/skips. The JVM test task and unit-test lint analysis executed; both APK assembly tasks were up-to-date. `app/build/reports/lint-results-debug.txt` reports 0 errors and 19 warnings. The current worktree contains pre-existing unrelated demo/recovery changes, so this is a local dirty-tree gate, not an isolated clean-source build.

Review: the scoped new files contain no known private caster host, user name or password pattern. `git diff --check` found no whitespace errors in tracked changes; it emitted only LF-to-CRLF notices for unrelated dirty files. The new test and report were inspected separately because untracked files are excluded from ordinary `git diff`. No Android UI test, phone update, real caster, Cube, radio or motor/ESC action was run. The fixture checks component interoperability and diagnostic data, but manually drives the bridge between those components; it does not execute the production Android ViewModel loop or demonstrate receiver acceptance.

Status: the approved Cube-free test is complete and uncommitted/unpushed. The physical selected-Cube receiver-message check remains open until hardware is available. Rollback is removal of the new test and this Phase 263 record (and the new handover entry after review); baseline HEAD is a source baseline, not a certified release. No rollback was executed.
