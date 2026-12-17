# Phase 296: simulator-only rover control foundation

## Decision draft — 2026-12-17

- Goal: exercise a bounded app-control handshake against synthetic Rover telemetry before any motor-connected work. The user approved the simulator-only foundation, not live vehicle commands.
- Baseline: `9540fa85593838287acb93a936220ba07152e553`, clean isolated worktree. The main checkout has unrelated edits and is untouched. Model: GPT-6; exact build unavailable.
- Affected path: a test-only controller accepts synthetic target heartbeats and acknowledgements, emits MAVLink command frames to an injected simulator sink, and reports state. No Android UI, dependency injection, `VehicleTransport`, Bluetooth, TCP, Jetson or ESP32 code is connected to it.
- Choice: put the command sender in `app/src/test`, with a strict rover/autopilot/system/component selector, single lease, explicit command acknowledgements, mode confirmation from a later heartbeat, monotonic deadlines, and HOLD on simulated release when a fresh link exists. Loss of link invalidates the lease; it cannot prove that a real rover stopped.
- Alternatives: a production sender would create a path to physical motion before the ESP32 stale-output stop and control handover are validated. A mock with no MAVLink framing would miss protocol errors. This test-only implementation is intentionally disposable or promotable only through a separately reviewed integration.
- Limits and trust: unsigned MAVLink IDs and heartbeats are spoofable, ACK means command processing rather than physical motion, and a missing link cannot carry a stop command. Fixed bounds are one session, one target, one lease and one pending command; no persistence or credentials. No steering, speed, mission execution or live arming in this phase.
- Verification plan: synthetic tests for target rejection, exclusivity, encoded command/ACK matching, timeout, release/HOLD, stale link and replay; offline JVM test/build. Run local SITL only with existing tooling and loopback. No live hardware or phone install.
- Rollback: remove this test-only harness and record; production app behavior and stored data are unchanged. No known-good physical release is inferred from the baseline revision.

## Outcome

- Added a test-source-only `SimulatorRoverControl` and ten focused JUnit cases. Its injected sink receives MAVLink 2 `COMMAND_LONG` mode/arm frames; no Android UI, dependency injection or live transport references it. One lease, fresh selected Rover heartbeat, matching ACK and post-command mode/arm heartbeat govern progress. Release/background/timeout revoke the lease and request HOLD only with a fresh link; lost and unconfirmed stop are explicit. A complete GUIDED command frame matched an independent PyMAVLink 2.4.50 vector.
- The final full offline JVM suite passed on 2026-12-17: 628 tests in 102 suites, zero failures/errors/skips. Command: `$env:ANDROID_HOME = 'C:\Users\swastik\AppData\Local\Android\Sdk'; .\gradlew.bat :app:testDebugUnitTest --offline --no-daemon --max-workers=1 --console=plain`. The first attempt without an SDK path failed before compilation; setting the installed path resolved it. The first focused run compiled main/test code; the final full run reused up-to-date production compilation.
- Existing WSL system `python3` cannot import PyMAVLink, but the already installed ArduPilot virtual environment contains PyMAVLink `2.4.50`. An isolated Rover SITL instance 37 (ArduPilot checkout `ecf1a0cc90`) accepted HOLD, GUIDED and HOLD requests on `127.0.0.1:6130`; each had an accepted command response and subsequent mode heartbeat. The independent smoke script is `scripts/phase296_sitl_smoke.py`. Port 6130 was confirmed closed afterward. This validates the simulator protocol flow, not the Kotlin harness end to end.
- No phone install, Jetson/ESP32 command or physical test occurred. The smoke script uses the preexisting virtual environment only; it adds no Gradle or production dependency. Its only network destination is loopback TCP port 6130.
- Review: verify both Kotlin files remain under `src/test`; check target IDs, mode values, ACK handling and post-command heartbeat requirement. `STOP_CONFIRMED` means a simulated HOLD heartbeat was seen, not that a motor stopped.

## Open gates

- A CRC-validated Kotlin wire receive adapter and a Kotlin-harness-to-SITL loopback run remain open. MAVLink ACKs have no transaction nonce, so a stale ACK for the same command is ambiguous. Heartbeats and IDs are neither authentication nor actuator feedback.
- Steering/speed, mission execution, live app connection, RC/app authority arbitration and physical-stop behavior remain out of scope. Before motor-connected app operation, validate the ESP32 stale-servo stop on the actual board, Jetson/ROS 2 routing and independent physical stop with propulsion isolated, followed by separately approved supervised acceptance.
