# Phase 313 — offline startup acceptance contract

## Goal and scope

The owner approved an offline, test-only contract for a future rover-stack Start path. This phase defines request correlation, intermediate acknowledgement, readiness and fail-closed outcomes with a fake loopback peer. It adds files under `app/src/test` only; no production app screen, command sender, manifest, dependency, permission, phone install or rover connection changes. Baseline `fae648b9cfed7e07a17aee12fc3c072d0690f069`, clean isolated checkout. Model GPT-6; exact build unavailable. Decision D-313-01 was drafted before code.

## Proposed state and trust boundary

The test gate starts BLOCKED. It may emit a test-only `PROPOSAL_START` line only when the caller supplies externally verified peer identity, explicit operator intent, disarmed state and motor inhibition. These inputs are assumptions in the fake test, **not** evidence from the current watchdog. A matching STARTING acknowledgement with a request ID and boot ID moves the gate to STARTING; it does not mean ready. A later READY report must match both IDs and report disarmed, motor inhibited and critical services ready. Any missing, malformed, mismatched, stale or unsafe report produces FAILED, never READY. A timeout or closed socket is a failure. The actual transport authentication and JSON schema must be supplied and validated by the builder before production integration.

The fake protocol runs only at `127.0.0.1` on a server-chosen ephemeral port and rejects the deployed watchdog port 5766. Its `PROPOSAL_*` labels deliberately do not match the builder's deployed JSON commands. No actual `stack_start`, `stack_stop`, `stack_restart`, arm, mode, steering or speed bytes are constructed. The line reader accepts printable ASCII, caps a line at 256 bytes and shares a 650 ms reply deadline across acknowledgement and readiness; connect timeout is 250 ms. Request/boot identifiers are 1–64 ASCII letters, digits, hyphens or underscores. The gate owns one phase and one boot ID, both in memory for the test call; on failure the boot ID is cleared. There is no persistence or external destination.

## Acceptance and risk

Run focused JVM tests for a complete STARTING → READY sequence and for blocked preflight, RUNNING-only status, wrong request/boot ID, unsafe state, oversized/malformed reply, EOF and silence. Review source diff and absence of production references or secrets. No physical or installed-service acceptance follows from a fake peer. Before an app Start path, the builder must provide deployed identity, authenticated protected transport, server-side admission and independent motor-stop evidence. Rollback is deletion of the test-only files and this record; no user data or migration is involved.

## Verification

From the isolated Phase 313 checkout, with process-local `ANDROID_HOME=C:\Users\swastik\AppData\Local\Android\Sdk`:

- `./gradlew.bat :app:testDebugUnitTest --tests "com.mamadrones.gcs.data.watchdog.ProposedStartupContractTest" --no-daemon --max-workers=1 --console=plain` — `BUILD SUCCESSFUL`; 35 tasks executed. The XML reports 7 tests, 0 failures, 0 errors, 0 skipped. It covers matching readiness, blocked preflight, acknowledgement replay, mismatched/unsafe reports, malformed or oversized replies, EOF, silence and invalid IDs/port.
- `./gradlew.bat :app:testDebugUnitTest --no-daemon --max-workers=1 --console=plain` — `BUILD SUCCESSFUL`; 1 executed task, 34 up-to-date. The XML inventory reports 658 tests in 107 suites, 0 failures, 0 errors and 1 skipped existing `SimulatorRoverSitlIntegrationTest` case. This full run reused the compiled sources but executed the JVM test task.
- `git diff --check` exited 0. Review of `git status` and the tracked diff found only the new test directory plus this report, handover, decision and security notes. The untracked test/report files were inspected separately. A search found no proposal references in `app/src/main`, and a credential-assignment scan found no matches in the added files. No emulator, phone, real watchdog, rover or physical-stop test was performed. APK assembly, Android instrumentation and lint were not run because this phase adds test-source and documentation only.

These results validate the proposed fake-client behavior only. The builder must still provide a versioned deployed request/reply and authenticated endpoint design, plus independent evidence for disarmed/inhibited state and motor stop. Neither the current port 5766 status nor these test booleans establish those facts. No known-good production artifact or physical rollback was established; reversing only this uncommitted test/doc change is a source-level recovery path, not a rover recovery procedure.
