# Hardware integration gates

## 23 December 2026 — Builder answers during the first app drive (relayed by the owner)

- CH5 values: high 1722 arms (needs > 1400), middle 1002 disarms and clears E-stop, low 282 is E-stop. CH8 low (282) is MANUAL, middle AUTO_GPS_DEPTH, high GUIDED.
- Arm checks `r12_only` lockout, E-stop, ESP32 connection and CH5 high. It does not check `app_ok`.
- `APP_LINK_LOST` (3 s) disarms only AUTO_DEPTH, AUTO_GPS_DEPTH and GUIDED, not MANUAL. The reported keepalive is `rover/v1/cmd/ping` with `token` and `req_id` at 1 Hz; the app does not send it.

## 22 December 2026 — Owner update on bench tests

After the builder report below, the owner said the remaining listed tests are already done. No results were supplied, so record them as **owner-reported done, results not supplied**, and do not ask again for app work that stays offline or receive-only. The owner also said that no command is needed after USB reconnect. This is read as motion resuming without a new operator action, which is an open safety gap.

Before any review of the Drive gate, obtain written builder results for: live R12 takeover from `app_only`; `arm` and `set_source` blocked under `r12_only`; a stop that stays latched after USB reconnect; and AUTO/GUIDED behavior on phone-link loss.

Correction to the report section below: it says an app must read the control owner from telemetry. The telemetry format the app parses today has no control-owner field, so the builder needs to add one.

## 22 December 2026 — Builder bench safety report

The owner supplied a builder report of tests with the wheels off the ground and the rover secured. These are **builder-reported results**, not independent readback. The supplied text is cut off partway through the neutral-stick interlock description. This supersedes the earlier same-day "not tested" status for phone-link loss and the earlier report of no valid SBUS frames.

| Test | Reported result | Reported timing | What it leaves open |
| --- | --- | --- | --- |
| Phone-link loss (manual commands stopped) | PASS, physical stop seen at 0.35 m/s | 408.2–424.0 ms command-to-zero; 0.4 s timeout configured | Wheel coast-down not measured. The report does not say whether the network link itself was broken as well as the command stream. AUTO/GUIDED link loss is not covered. |
| R12 E-stop (CH5 low) | PASS, latched until cycled middle then high with sticks centered | 14.8 ms command-to-zero | Wheel stop time not measured. |
| R12 RF loss while driving | PASS, latched off after reconnect | 14.6 ms command-to-zero | Wheel stop time not measured. |
| Jetson-to-ESP32 USB loss | PASS, wheels stopped on unplug | 350 ms ESP32 watchdog is a configured value | On replug it "resumed cleanly". Confirm that motion cannot restart without a new operator action. |
| R12 takeover from `app_only` | Not formally run live | None | Injected SBUS check only. CH7 toggling and `r12_only` driving were seen live. This gate stays open. |

Reported control contract: `rover/v1/cmd/manual` (or `rover/v1/cmd` with `"cmd":"manual"`) takes `token`, `vx`, `vy` in m/s, `omega` in rad/s and optional `req_id`, with no acknowledgement. Under `r12_only`, `set_mode` is rejected and manual commands are silently blocked, so an app must read the control owner from telemetry. **Known gap:** `r12_only` does not block `arm` or `set_source`; an authenticated command client could therefore change the control owner. Arming also needs CH5 high.

Reported deployment: new ESP32 firmware flashed and hash-verified, with a 100 Hz motor/watchdog task and minimum PWM duty raised from 8 to 60; 0.25 s serial reconnect; SBUS channels throttle 2, steering 4, arm/E-stop 5, takeover 7, mode 8.

The Drive gate stays locked. No app evidence flag changes because of this report.

## 22 December 2026 — Owner-reported manual-control bench test progress

The owner says tests 1, 4, 5 and 6 from the latest six-item manual-control bench checklist have been run; tests **2 (R12/app control handover and app-command rejection under R12 ownership)** and **3 (phone Zenoh link loss or command-stream silence while driving)** have **not** been run. The owner has not supplied pass/fail observations, measured motor-output or wheel-stop times, installed firmware identity, or test conditions for the reported completed tests. Record them as **owner-reported done, result unverified**, not accepted passes. The physical control gate remains closed.

Next builder bench work: with the rover secured, test R12 takeover in both directions and verify app commands are rejected during R12 ownership; separately stop manual commands while Zenoh remains connected, then break the phone link, measuring actual motor-output and wheel-stop times and confirming no unexpected restart. Preserve the independent physical stop path and record pass/fail for each. This status update supersedes earlier blanket "all untested" descriptions only as a report of claimed test execution; it does not supply acceptance evidence.

## 22 December 2026 — Builder-reported Jetson interface check

The owner relayed a builder's read-only Jetson check after Mama GCS showed a fresh, authenticated Zenoh session and `overall: DEGRADED`. These are **builder-reported hardware and source observations**, not independent app-side electrical or physical-stop verification. The app's disconnected/no-fix labels agree with the reported interfaces; no app connection fault is indicated by this report.

| Component | Builder-reported observation | Remaining work |
| --- | --- | --- |
| IMU | BNO-085 opened on `/dev/i2c-7` at `0x4A`, 100 Hz; app says OK. | Live sensor quality and safety use remain unverified. |
| ESP32 | CP2102 serial device `/dev/ttyUSB1` opened at 115200; app says OK. Motor outputs were not actuated. | A serial open is not a motor-output or stop test. |
| GPS | u-blox opened on `/dev/ttyACM0` at 115200; app says NO_FIX and `GPS_RTK_BELOW_THRESHOLD`. | Verify clear-sky satellite fix, then the separate RTCM3 delivery path and the configured minimum RTK fix type of 2. USB presence alone does not prove a fix. |
| SBUS | FTDI `/dev/ttyUSB0` opened at 100000 8E2; no valid SBUS frames observed. App says DISCONNECTED and `SBUS_UNAVAILABLE`. | Check R12/T12 power, binding, receiver wiring and actual frames; then bench-test physical E-stop, takeover and RF loss. |
| Depth camera | Orbbec Gemini 335L absent from USB. No driver launched in `rover_system.launch.py`; health/navigation reportedly still watch legacy `/ascamera/...` instead of `/camera/depth/image_raw`. App says DISCONNECTED and `DEPTH_UNHEALTHY`. | Connect the camera, launch its driver, align topic contracts and test health/navigation before depth-dependent modes. |
| Battery | Builder reports no voltage/current/SoC sensor or telemetry field in the inspected rover source or firmware. App says unavailable. | Add measurement hardware, calibrated acquisition and a versioned telemetry field before displaying battery health. |

The builder considers `DEGRADED` expected under these conditions. This resolves the immediate question of why the app reports those component labels, but it does not clear the command gate. The next read-only checks are actual SBUS frames, GPS fix and corrected camera topics. Physical motor-driver stop, link-loss, E-stop and control-handover tests remain untested; keep propulsion isolated during integration.

## 21 December 2026 — Builder reports protected stack running

The owner supplied a redacted builder report that the updated mTLS launcher on 5766 is active, the protected Zenoh/ROS 2 stack is running on 7447, plaintext 5765 is disabled, authentication negatives passed, and 13 `rover/v1/telemetry` samples advanced. The builder reported mode 0 and `armed=false`; those fields are not an electrical motor-off measurement. This supersedes the 19 December *reported* stopped/plaintext runtime condition below, without altering the historical record. See the [Phase 320 dated intake](phase-320-builder-control-reply.md#2026-12-21-follow-up--builder-reports-protected-stack-running) for the exact redacted checks and file-hash prefixes. MAMA GCS has not independently received the stream, its secure Zenoh entry remains blocked, and physical stop/R12 authority trials remain untested. Keep Drive locked.

## 19 December 2026 — Builder control-path and physical-stop reply

The owner supplied a redacted builder reply to the Phase 317 acceptance request. The builder identifies the shared ROS 2 bridge behind plain TCP 5765 and Zenoh 7447, the known `rover/v1/cmd`/typed command keys, telemetry and ack keys, and the already recorded `set_source`, arm, mode, manual, goal and restart formats. This confirms the **reported protocol**, not the installed revision, authenticated origin, command acceptance or physical motion. Do not ask the owner for those same keys or formats again. See [Phase 320](phase-320-builder-control-reply.md).

The builder now gives a more precise ownership rule: `auto` permits SBUS mode/stick override; `r12_only` rejects app mode/manual commands; `app_only` ignores RC sticks and mode switches, leaving physical CH5 E-stop/failsafe as the RC stop path. No dedicated physical SBUS switch changes `control_source` back. The physical E-stop has **not** been tested because the R12 was reported non-working. Treat app-only handover as unverified on the installed rover; do not assume an operator can take over steering with RC in that state.

The builder says manual commands time out after 0.4 seconds in the arbiter and ESP32 bridge, with a software PTY observation of neutral output after a 0.6-second stream stop. That is not a measured motor-driver or wheel stop. An ESP32 350 ms link cutoff is present in source and compiled but **not flashed or bench-tested**; USB/Jetson loss tests on physical hardware are also outstanding. AUTO/GUIDED continue after the phone disconnects unless an onboard stop/sensor watchdog applies. The builder reports that ports 5765, 7447 and 5766 bind on all interfaces in plaintext without authentication, TLS, token or allowlist; the host firewall was not read back. These are blockers for a production app command sender and any powered trial.

## 18 December 2026 — Consolidated rover operation answers; do not re-ask

The owner has already supplied the builder's remote connection/startup specifications, a later redacted `bridge_core.py` and `zenoh_json_bridge_node.py` listing with claimed deployed file hashes, and the RC/app behavior. Treat these as **builder-supplied descriptions**, not independently observed installed behavior. Use this section before requesting rover information again; ask only about a specific conflict or genuinely new evidence.

| Already answered | Recorded answer and evidence status |
| --- | --- |
| Small test rover hardware | Owner reports **no Cube** on the small rover. A Jetson Orin Nano runs the rover software/ArduPilot Rover 4.7.3 with ROS 2 sensor bridges; an ESP32 handles motor control, encoders and reported battery percentage. GPS attaches to the Jetson, which handles RTCM. This is the small rover, distinct from earlier Cube-based checks. |
| Small rover power | Owner reports a four-cell battery at about 16 V feeding the Jetson barrel input directly and a distribution PCB for other loads. Whether the PCB measures voltage/current was not established; do not infer battery telemetry accuracy or power protection from this wiring description. |
| Intended GCS path | Owner-selected CAN between machines, ROS 2 DDS inside the rover, and Zenoh over IP to MAMA GCS. MAVLink is an optional compatibility adapter. |
| Startup | Builder says only the port 5766 watchdog starts on power-up. A separate `stack_start` launches the ROS 2 stack; 5765 JSON and 7447 Zenoh then become available. The app currently has only a bounded `stack_status` query. |
| Control transport and schema | The later startup spec and supplied Zenoh bridge listing identify native JSON on 7447: subscribe `rover/v1/telemetry` (5 Hz) and `rover/v1/ack`; publish full JSON to `rover/v1/cmd` or typed `rover/v1/cmd/{arm,set_mode,set_source,manual,goal}`. The bridge listing also subscribes to `restart_stack`. Port 5765 uses the same JSON over newline-delimited TCP. An earlier spec described 7447 as ROS 2 CDR-only; the later description and source listing supersede that claim, subject to installed-runtime verification. |
| Commands and acknowledgement | Builder supplied `set_source` values `auto`, `app_only`, `r12_only`; arm/disarm; modes 0 disarmed, 1 manual, 2 auto GPS/depth, 3 auto depth, 4 guided, 255 E-stop; and guided goal fields. Arm/source/mode/goal return acknowledgements, but a mode acknowledgement is not proof of the later active mode. Manual `vx`, `vy`, `omega` has **no reply**. The supplied bridge code publishes manual input to `/nav/manual/cmd_vel`. |
| Drive timing | Builder reports a 0.4-second manual-command watchdog in the arbiter and ESP32 bridge, with manual commands streamed at 10–20 Hz. This is a claimed software timeout, not measured motor-stop time. |
| RC/app ownership | Builder describes RC priority and an app-only option: `r12_only` blocks app mode/manual commands; `app_only` reportedly ignores RC sticks/mode while retaining the R12 E-stop; `auto` permits RC takeover. The earlier description says any live SBUS sticks override app manual input, which conflicts with the later `app_only` wording. Do not assume exclusive app authority until the installed arbiter behavior resolves this conflict. |
| Stop path | Builder says powered R12 CH5 E-stop/failsafe latches E-stop and disarms. With R12 offline, the described alternatives are disarm, cease the manual stream, stop the stack or cut hardware power. None is independent proof that propulsion stops under every link/process failure; port 5766 stop/restart has no stated armed-state guard. |
| Network protection | Supplied configuration says 7447, 5765 and 5766 currently have no authentication or TLS. Fixed keys and a local IPv4 address do not authenticate a rover or protect commands. |

Current MAMA GCS state: the manually opened Zenoh telemetry subscription is shared across foreground app navigation and shown as an unverified receipt-age chip on Operate; it closes on app background/exit and remains receive-only. The 5765 screen is receive-only; 5766 sends status only. The simulator-only control foundation is test-source MAVLink work and is not a live Zenoh sender. No phone-to-rover arm, manual drive, goal, process start or app emergency-stop path is enabled. The provided bridge text and hashes are enough to design an **offline fake-peer Zenoh contract test**; they do not require another request for key names, command fields or the reported 0.4-second watchdog. Before a production command path or propulsion-powered trial, obtain independent readback of the installed bridge/arbiter and active Jetson-to-ESP32 route, protected command transport, resolved RC/app arbitration, and a propulsion-isolated physical stop/fault test. These are verification gates, not unanswered protocol questions.

## 18 December 2026 — Status-only app route to boot watchdog

Phase 309 adds a manual `stack_status` screen for local port 5766. A reply is deliberately labelled unverified and does not indicate ROS 2 node readiness, motor stop, physical disarm or rover identity. No real Jetson was contacted in this phase. The installed service and its safety configuration still need readback before any process-start integration. See [Phase 309](phase-309-watchdog-status-screen.md).

## 18 December 2026 — Builder-described boot watchdog

The builder's supplied startup specification and owner's clarification say that power-on starts only a watchdog listening on plain TCP port 5766. The ROS 2 stack must be started separately; port 5765 JSON telemetry and port 7447 Zenoh reportedly start with that stack. The newer description also claims native `rover/v1/*` JSON keys alongside ROS 2 Zenoh topics on 7447; neither format has been verified on the installed rover. The described 5766 service accepts status, start, stop and restart requests without OS login or a stated network authentication mechanism. This is a user-supplied protocol claim, not readback of the installed systemd unit, running process or safety interlock. Phase 308 tests only a synthetic `stack_status` exchange on emulator loopback. Do not infer motor disarm, physical stop, RC availability or rover identity from a `RUNNING` status or open port. See [Phase 308](phase-308-watchdog-status-probe.md).

## 18 December 2026 — Pehelwan target communication layers

The owner now specifies CAN Bus between machines, ROS 2 DDS inside the rover, and Zenoh over IP from rover to MAMA GCS, with MAVLink only as an optional compatibility adapter in the target architecture. This is a design direction, not verified readback of running Jetson/ESP32 processes. Existing app telemetry and RTCM paths remain MAVLink-based, and supplied ESP32/Jetson source contains MAVLink paths. The subsequently supplied rover description identifies port 5765 as a separate plain TCP JSON bridge and port 7447 as ROS 2 Zenoh/CDR; installed source and runtime identity remain unverified. Phase 307 adds a receive-only JSON diagnostic screen without changing the MAVLink or command paths. See [Phase 303](phase-303-zenoh-migration-boundary.md) and [Phase 307](phase-307-rover-json-telemetry.md). Preserve the live command gate before integration.

## 17 December 2026 — ESP32 target-build inputs still missing

Phase 302's [read-only inventory](phase-302-esp32-build-inputs.md) found the supplied PlatformIO project's `espressif32` platform unpinned, its include folder empty, and no local PlatformIO/Core/framework/toolchain packages or generated MAVLink headers. The staged Phase 301 source defaults physical output off under the visible config and has a recorded SHA-256; a build flag or hidden extension on another workstation could change that and must be reviewed. No target compile, artifact hash, flash or physical check occurred. The builder's exact historical build versions, full header provenance, channel mapping and Jetson route remain open before any powered acceptance.

## 17 December 2026 — Staged ESP32 whole-frame servo gate

The owner-approved [Phase 301](phase-301-esp32-invalid-servo.md) source candidate now rejects both assumed motor channels together if either decoded pulse is outside inclusive 900–2100 us. Fake-pin tests passed immediate zero after an invalid frame during simulated motion, unchanged servo freshness on rejection, valid-frame recovery and boundary cases. No ESP32 target build, install, motor power or physical stop was tested. The installed owner-reported firmware still carries the earlier stale-servo risk; this repository change does not repair that device. Both motor channel assignments, live serial route and independent physical stop remain unverified.

## 17 December 2026 — ESP32 offline invalid-pulse finding

The [Phase 300 fake-pin check](phase-300-esp32-stop-path.md) confirmed that malformed/unparsed synthetic serial bytes do not refresh motor authority in the staged source, but a decoded SERVO_OUTPUT_RAW with assumed motor values left 1900/right 0 yields left fake PWM duty 25 in the simulated-output build. The optional fail-closed assertion failed. The default-off build wrote zero. This is a source-level partial-output risk, not a measured electrical output or known live packet. No target build, firmware edit, flash or physical test occurred. Keep the firmware and live app command gate unchanged until a reviewed two-channel validity contract, target build and propulsion-isolated acceptance procedure exist.

## 17 December 2026 — Read-only authority-route inventory prepared

The [Phase 299 pack and map](phase-299-route-inventory.md) separate supplied source from active Jetson behavior. The archived `device_router_node.py` publishes teleop input to `/cmd_vel_esp32` without checking its `control_mode`, while the staged ESP32 PlatformIO source consumes serial MAVLink, not ROS 2 `Twist`. The repository bridge can send MAVLink velocity/manual control from `/cmd_vel` if it is running. None of those paths is confirmed active. A metadata-only Jetson command pack has passed local Bash syntax review but has not been run on the rover. The builder should review/redact its output and identify active publishers/subscribers, running source hashes, the Jetson-to-ESP32 transport and independent stop behavior before any app command route or motor-powered test.

## 16 December 2026 — Jetson heartbeat selector source candidate

The supplied ROS 2 bridge formerly accepted the first HEARTBEAT and replaced its configured target with that sender. A repository-only copy now requires configured target system/component and ArduPilot Rover heartbeat fields, with a bounded five-second discovery window; later foreign heartbeats cannot change bridge arm/mode state. Seven fake-message tests passed. This has not been installed on the Jetson, whose running file, launch graph and MAVLink routes remain unknown. The copied source still contains the original motor/mode/arm command paths, which were not executed or accepted. Keep propulsion isolated and resolve source routing, physical stop and control arbitration before any motor-powered acceptance. See [Phase 295](phase-295-report.md).

## 16 December 2026 — Repository-only ESP32 heartbeat identity correction

The owner approved changing the staged PlatformIO ESP32 heartbeat from ground-rover/generic-autopilot to onboard-controller/invalid-autopilot while retaining system 1/component 200 and the motor safety gate. This addresses Mama GCS's first-heartbeat selection risk only when that repository source is actually built and deployed; the currently flashed source is unchanged. The supplied Jetson `ardupilot_bridge_node.py` calls `wait_heartbeat()` without a component/autopilot filter, so it could still select an ESP32-first heartbeat if the streams mix. Runtime routes and physical identity remain unverified. No target build, flash, motor power or motion is part of this phase. See [Phase 294](phase-294-report.md).

## 16 December 2026 — Confirmed active ESP32 PlatformIO project

The owner identifies `esp32_ardupilot_bridge` as the exact project currently flashed on the small rover ESP32. The active `src/main.cpp` enables physical PWM, uses SERVO1 for left and SERVO3 for right, and refreshes a 300 ms connection watchdog on any parsed MAVLink packet. A stale nonzero servo target can therefore remain active while unrelated traffic continues. The repository's staged PlatformIO copy merges the previously tested arm/servo freshness gate into this variant without changing its pin map, motor tuning, 50 Hz request, MAVLink identity or LED behavior; its physical output defaults off. This is source and fake-pin evidence, not an installed-image readback, target build or motor-stop check. The target build is blocked by unavailable PlatformIO/MAVLink headers and unknown deployed package versions. Keep propulsion electrically isolated and require target compilation plus separately approved physical-stop, channel/direction and control-source arbitration checks before motion. See [Phase 291](phase-291-report.md).

## 16 December 2026 — Jetson ROS 2 archive is not ESP32 build input

The supplied Jetson archive contains four Python ROS 2 nodes but no ESP32 sketch/PlatformIO configuration or ROS 2 launch file. Static code maps ArduPilot SYS_STATUS to a ROS 2 battery topic and then to Wi-Fi telemetry, without an ESP32 battery measurement path. Its device router references ROS 2 ESP32 odometry and motor-command topics, while the owner-confirmed ESP32 motor source uses serial MAVLink. The archive defines motor, mode and arm/disarm command entry points; their runtime status is unknown. Keep propulsion isolated and confirm active launch graph, actual ESP32 build and independent control arbitration before motion. See [Phase 291](phase-291-report.md).

## 16 December 2026 — ESP32 source-only safety candidate

The owner approved a source-only patch and synthetic tests for the reportedly deployed motor bridge. The repository candidate separates armed-heartbeat freshness (2,500 ms) from servo-output freshness (300 ms), filters both to ArduPilot system/component 1/1, writes zero PWM immediately on disarm/expiry, and defaults physical outputs off. Six host scenarios passed in each of two fake-pin builds. No actual ESP32 build, flash, output-channel verification or powered stop check occurred; the owner-reported deployed image still has the stale-servo risk. Keep propulsion isolated. A 50% PWM cap is not a proven physical speed limit, and unsigned MAVLink source IDs do not authenticate the sender. See [Phase 291](phase-291-report.md) and the firmware README.

## 15 December 2026 — Jetson / ROS 2 / ESP32 owner clarification

The owner reports ArduPilot Rover running on the Jetson Orin Nano, with ROS 2 nodes bridging sensors to it. ESP32 is the motor controller and can read battery percentage and encoder signals. This supersedes the earlier physical-host uncertainty below, but no on-device process/version or ROS 2 package mapping has been independently checked. Rover 4.7.3 is owner-reported, not installed readback. The ESP32 battery reading may remain local to ESP32; its route into ROS 2, ArduPilot and MAVLink is unknown. Mama GCS saw no BATTERY_STATUS (147) and a zero SYS_STATUS voltage, so Health 0.0 V is not established pack voltage. App RTCM send counts and FLOAT remain insufficient to prove correction receipt by ArduPilot or the GNSS receiver. Prior 'Cube' labels are historical app terminology, not rover hardware identity. Keep propulsion isolated and trace the battery and correction paths read-only before any control or field acceptance. See [Phase 291](phase-291-report.md).

## 15 December 2026 — firmware version and host clarification

The owner reports ArduPilot Rover 4.7.3 on the small rover, no custom Jetson GPS/RTCM program, and uncertainty about which physical device runs the firmware. The published [Rover 4.7.3 release](https://github.com/ArduPilot/ardupilot/releases/tag/Rover-4.7.3) is not an installed-version or board readback. A read-only Mission Planner startup message or existing onboard `VER` record can help identify the host; after that, sanitized `RTCM` and `GPS` log evidence may help separate app-side forwarding from ArduPilot receipt. The earlier proposed Jetson bridge-source inspection is superseded. No Cube is installed, and battery sensing still must be traced to the actual firmware host and four-cell PCB. No firmware or wiring change is authorized. See [Phase 291](phase-291-report.md).

## 15 December 2026 — corrected small-rover controller identity

The owner states that **no Cube is installed in the small rover**. ESP32 controls the motors, and the owner earlier identified Jetson as the GPS/RTCM interface, but now reports ArduPilot Rover firmware with an unknown physical host; the MAVLink-to-GNSS path remains untraced. Prior “Cube” descriptions in the Phase 291 observation and this file are historical assumptions/app labels, not verified rover hardware. The GPS/RTK readings, NTRIP counts, zero `SYS_STATUS` voltage and absent `BATTERY_STATUS` describe the selected source and app forwarding only. They do not establish actual rover battery voltage, GNSS correction acceptance, sensor health, or a Cube power-monitor fault. The 4-cell battery/PCB/Jetson path is owner-reported; PCB sensing, GPS attachment and RTCM destination remain unverified. Suspend Cube-specific parameter/wiring follow-ups for this rover. The earlier Jetson-bridge-source check is superseded. Identify the ArduPilot host first, then use read-only firmware/log evidence and trace the PCB battery-sensing path. The owner does not know of existing RTCM counters or logs. See [Phase 291](phase-291-report.md).

## 15 December 2026 — owner-described 4-cell power distribution

The owner reports that a four-cell battery supplies approximately 16 V to a distribution PCB feeding encoders, ESP32 and Jetson Orin Nano, with the Jetson fed directly from the battery path through its barrel input and no intervening regulator or power module, according to the owner. The owner states the Jetson input requirement as 12–19 V; the specific carrier-board model, measured voltage range and input rating have not been independently verified. This describes distribution and Jetson power, not a demonstrated battery-voltage/current sensing path into the Jetson MAVLink feed. The owner now states that no Cube is installed in the rover; the earlier separate-Cube-bench-supply report does not establish a rover power path. The owner is unsure whether the PCB measures voltage/current or only distributes power. No wiring or parameter change is implied. App source maps Cube MAVLink `SYS_STATUS` and `BATTERY_STATUS` into Health; no Jetson/ESP32 battery measurement was observed in the current selected-source session. See [Phase 291](phase-291-report.md).

## 15 December 2026 — stopped correction session and battery telemetry gap

A later NEAR/GGA-on session was confirmed Stopped at 12:26:39 IST with Bluetooth still Connected. That session retained 463,726 caster bytes, 1,785 validated/forwarded RTCM frames and zero rejected; Cube GPS reported RTK FLOAT. Its counters reset relative to the earlier 2,391-frame observation and must remain separate. The read-only Message inspector showed `BATTERY_STATUS` ID 147 not observed and zero decoded messages in the current Classic session. The Health 0.0 V derives from a zero aggregate `SYS_STATUS` value when no per-pack report is available; it is not a verified physical battery measurement. A hardware-team read-only check of power-monitor wiring/current configuration and an independent bench-supply measurement is next. No Cube settings or propulsion state changed. See [Phase 291](phase-291-report.md).

## 15 December 2026 — outdoor small-rover GPS observation

The owner confirms outdoor clear-sky antenna placement, secured small rover, electrically isolated propulsion and Cube power from a separate bench supply. At 12:09:10 IST Mama GCS Health reported fresh FIX 3D, 20 satellites and HDOP 0.7 (GPS age 0 s), superseding the previous indoor NO FIX observation for this session. Earlier fresh link input sampled at 619 B/s. Battery reports still read 0.0 V with charge/current/temperature unavailable; bench-supply use alone does not confirm a connected/calibrated power monitor. No hardware configuration was changed. The owner then started NEAR with GGA on. Three complete RTK samples from 12:12:01 to 12:13:26 showed cumulative caster bytes increasing from 34,073 to 184,847, validated/forwarded frames from 128 to 707, zero rejected frames, and GGA writes from 2 to 10. Cube GPS remained fresh RTK FLOAT, ending at 31 satellites and HDOP 0.55. App-side correction flow is observed; RTK FIX, surveyed accuracy and tractor qualification are not established. At that snapshot, final totals/stop outcome were unknown after the UI moved to Operate; the later session above has separate counters and a confirmed stop. See [Phase 291](phase-291-report.md).

Later observation, 12:17:33 IST: the RTK panel was visible again and showed forwarding, 2,391 RTCM sent, 0 rejected, GGA on, Mama GCS request profile and RTK FLOAT. Bluetooth remained Connected. At 12:17:33 the assistant had not stopped NTRIP; a later separate session above was stopped manually with Bluetooth connected. The intervening off-panel period is an observation gap, not evidence of either continuity or failure.

## 14 December 2026 — small-rover stationary passive baseline

The owner identified this as the small test rover and confirmed propulsion electrically isolated with Cube/GPS/T12/R12 powered. A USB A059 observation of the installed Mama GCS app from approximately 17:14–17:24 IST showed a fresh selected Classic heartbeat and supported MAVLink 2 measurements across repeated samples. Health input rates sampled at 548 and 523 B/s; these discrete readings are not proof of uninterrupted delivery or physical identity. No firmware, parameters, actuator commands, RC-stick or link-loss test was performed. See [Phase 291](phase-291-report.md) for artifact checksum, exact times and sanitized evidence.

Fresh GPS reports said NO FIX, zero satellites and unavailable HDOP; the owner confirmed the antenna was indoors/under a roof. NTRIP stayed stopped, so no new correction/GGA or RTK acceptance is established. GPS_RTK/GPS2_RTK and AUTOPILOT_VERSION were not received in the observed session; absence does not diagnose a failed receiver or firmware. Battery reports were fresh but read 0.0 V with charge/current/temperature unavailable; Cube power-source/power-monitor confirmation and independent voltage comparison remain outstanding. Cube system status reported no enabled-sensor faults, CPU 0.4% and zero communication errors; these are reported observations, not sensor calibration or physical safety verification. Existing Health History displayed timestamped fixed categories; restart durability was not retested.

The small rover's present firmware, RC/output mapping, failsafes and speed limits still need a current read-only record. Historical configurations below must not be assumed current, loaded onto this rover, or copied onto the tractor. Next is an outdoor stationary GPS check with the same isolation and, only after fresh 3D-or-better GPS, an operator-started approved GGA-on RTK trial. Tractor braking, steering, mass/load and physical stop remain separate acceptance work.

The [RTK bench observation checklist](rtk-bench-checklist.md) prepared on 5 December 2026 separates a future passive selected-Cube report check from any later NTRIP/GGA correction trial. It is a plan only: no live receiver acceptance or field accuracy has been established by the checklist.

## 27 November 2026 — Bluetooth RTK reverse path remains unverified

The operator clarified that the intended Cube telemetry link for RTK is phone → paired T12 Bluetooth Classic remote → R12 → Cube TELEM1, rather than the app's direct TCP link. Phase 240 adds software-only MAVLink `GPS_RTCM_DATA` (233) forwarding over the selected Classic socket. The Cube/bridge was unavailable for the current check. Prior phone-side T12 heartbeats show a receive path for those sessions, but do not prove that outbound RTCM passes from T12 through R12 UART to Cube TELEM1 or reaches the RTK-capable GPS. A separate secured bench check must compare phone sent counts with Cube-reported GPS fix and, if needed, isolate the reverse hop without changing parameters or motor outputs. See [Phase 240](phase-240-report.md).

## 20 November 2026 — RC2/RC3 option readback and low-side throttle input

Connected Mission Planner screens show `RC2_OPTION=0`, `RC3_OPTION=0`, `RC2/RC3_MIN=1100`, `TRIM=1500`, `MAX=1900`, `REVERSED=0`; RC2 dead zone 0, RC3 dead zone 30. The operator-labelled forward stick capture showed RC2 1051 µs, below displayed RC2 minimum and below trim, while configured `RCMAP_THROTTLE=3` selects unchanged RC3. This remains an input mapping/direction/calibration diagnosis, not a confirmed rover movement or permission to change settings. A proposed mapping to RC2 must account for the current `RCMAP_PITCH=2` and be reviewed with the hardware owner. See [Phase 208](phase-208-report.md).

## 20 November 2026 — labelled steering and throttle RC inputs

Operator-labelled connected Mission Planner captures show RC1–RC8 at 1501 µs with both sticks centred; steering-left then shows RC1 1051 µs with RC2/RC3 centred; throttle-forward shows RC2 1051 µs with RC1/RC3 centred. This supports steering stick → RC1 and throttle stick → RC2 at the Cube input for those moments. The current displayed `RCMAP_ROLL=1` agrees with the steering input; `RCMAP_THROTTLE=3` points to a different channel than the reported throttle stick. Check `RC2_OPTION`/`RC3_OPTION` and repeat the isolated throttle return/range check before any setting decision. No motor output, failsafe or rover safety was verified. See [Phase 208](phase-208-report.md).

## 20 November 2026 — direct Cube RC input captures

Connected Mission Planner Radio Calibration screenshots show RC1 1926 µs at 10:35:42; RC2 1951 µs and RC4 1273 µs at 10:35:52; and RC5/RC8 1951 µs at 10:36:26. RC3 is 1501 µs in all three static captures. The supplied images do not label which physical stick, switch or knob was moved at each moment. RC1 is demonstrably variable in this direct Cube session, but no steering/throttle assignment is established. Preserve the earlier Mama GCS observation as a separate session; do not reconcile by guessing or writing parameters. See [Phase 208](phase-208-report.md).

## 20 November 2026 — current Cube RCMAP screenshot

An operator-supplied Mission Planner Full Parameter List screenshot shows a connected CubeOrangePlus reporting ArduRover V4.7.2 and `RCMAP_ROLL=1`, `RCMAP_PITCH=2`, `RCMAP_THROTTLE=3`, `RCMAP_YAW=4`. These current displayed values agree with the older accepted file on roll/throttle. The screenshot does not show current `RCx_OPTION`, Radio Calibration movement or physical steering/throttle assignment. Phase 208's phone-side steering sweep did not show RC1 movement and showed several other channel changes. Keep that mismatch open; do not infer a corrected setting or write parameters. See [Phase 208 follow-up](phase-208-report.md).

## 20 November 2026 — correction to Phase 207 channel inference

The 19 November Phase 208 receive-only activity check recorded variation on RC3, RC6, RC7 and RC8 during an operator-reported steering sweep; a separate held-left capture showed RC5 and RC7 high while RC8 stayed centred. Therefore Phase 207's RC8 and RC2 snapshots confirm that those values changed during the reported actions but do not establish unique steering/throttle channel assignments. Current Cube `RCMAP_` and relevant `RCx_OPTION` readback remains missing; the accepted file values are historical. See [Phase 208](phase-208-report.md). No physical movement, output, setting or parameter change was made.

## 19 November 2026 — Phase 207 live RC display observation

After a data-preserving phone update and T12_485 Classic reconnect, Mama GCS showed 16 recently received RC channels from its selected autopilot. The operator confirmed disconnected motor/ESC outputs and a secured rover. With one stick held at a time, steering-left coincided with RC8 1951 µs and its return to centre with RC8 1501 µs; throttle-forward coincided with RC2 1051 µs and its return with RC2 1501 µs. This verifies live reported channel changes on the phone for that session. It does not establish actual RCIN wiring, vehicle-control mapping, actuator movement, failsafe or physical safety. The accepted older parameter file's `RCMAP_ROLL=1` and `RCMAP_THROTTLE=3` are not a current live readback and differ from the observed movement channels. Read current Cube and T12 mapping before assigning vehicle functions; do not change parameters from this observation alone. See [Phase 207](phase-207-report.md).

## 19 November 2026 — Phase 206 live Classic decoder observation

On the USB-debugged phone, Mama GCS showed a connected Bluetooth Classic session on the T12_485 tab, increasing accepted MAVLink 2 messages and a recent accepted autopilot heartbeat. An operator-started 30-second decoder observation completed in 30,072 ms with 232 accepted selected-autopilot messages, 70 CRC candidates inside parser rescan spans and 0 outside. A subsequent heartbeat panel showed age 68 ms, latest completed interval 1,012 ms, longest completed interval 4,018 ms and zero completed gaps over five seconds in that session at capture. The retained `PreArm: Hardware safety switch` warning was visible; no arm, mission, motor, wiring or parameter change was made. See [Phase 206 live follow-up](phase-206-report.md). This confirms one short phone-side Classic receive window, not physical source authentication, RCIN behavior, packet loss, a failed hardware hop or sustained/safe operation.

## 17 November 2026 — live T12_485 Classic receive observation

USB debugging on the physical phone allowed a read-only Mama GCS check. Android listed `T12_485` as previously paired; the operator selected it, and Mama GCS later identified it as the active Classic serial peer. Supported MAVLink and accepted autopilot heartbeats were observed. One earlier session subsequently appeared disconnected for an unknown reason. A later session had a conflicting Classic checklist (`heartbeat NOT CONFIRMED`) and Link & messages timing (`ACCEPTED HEARTBEAT RECENT`); this is a software-display investigation, not proof the Cube stopped sending. See [dated live check](bluetooth-live-check-2026-11-17.md). No RC movement or physical command was tested. This does not establish sustained Bluetooth reliability or rover readiness.

## 14 November 2026 — operator-confirmed sustained direct TCP link

The operator confirms they have proved sustained live Cube → TCP → Mama GCS connection reliability. Record the direct TCP path as user-verified for their setup. This statement does not provide a measured duration, heartbeat timing trace, bridge identity or independent release acceptance record. It does not validate the distinct T12/R12 Bluetooth path, SBUS/RCIN behavior, vehicle commands or physical safety. Earlier brief Link lost observations remain historical and should not be described as a currently reproduced problem without new evidence.

## 3 November 2026 — historical Mission Planner version observation

The operator-supplied Mission Planner screenshot dated 21 October 2026 shows the title `ArduRover V4.7.1` on `CubeOrangePlus` while Mission Planner displayed a connected vehicle. This is evidence of the version reported in that session, superseding the earlier 4.7.0-only description for that historical observation. It does not establish the installed version today or validate the T12/R12 Bluetooth telemetry path. No firmware or settings were changed during this review.

## 2 November 2026 — current TELEM1 connection

The operator now confirms the R12 telemetry lead is plugged into Cube **TELEM1**. This supersedes the 21 October TELEM2 report for the current setup; the earlier photo and `SERIAL2_PROTOCOL=2`, `SERIAL2_BAUD=57` Mission Planner readback remain historical evidence for that earlier configuration. The current Cube serial settings to read are **`SERIAL1_PROTOCOL`, `SERIAL1_BAUD`, and applicable flow-control/options settings**. The accepted older parameter file lists `SERIAL1_PROTOCOL=2` and `SERIAL1_BAUD=57`, but no live SERIAL1 readback or physical continuity check has yet verified the present setup. The separate **R12 SBUS → Cube RCIN** lead remains user-reported. Do not copy old SERIAL2 settings, write the older file to the Cube, or infer a valid Cube-to-phone MAVLink path from the port name alone.

## 23 October 2026 — Phase 50 software-only correction

After the comparison below was written, Phase 50 added a separate checksum-validated `RADIO_STATUS (109)` radio-only diagnostic. The statement below that Mama GCS has no CRC-extra/decoder entry for ID 109 was correct for the earlier app build, not the current working tree. The original 22 October screenshot counts remain historical and must not be reinterpreted as a new live test. No current phone/R12/Cube path was tested in this software phase; the read-only heartbeat isolation below remains required. See [Phase 50](phase-50-report.md).

## 23 October 2026 — phone-side comparison and next isolation test

The operator reports that QGroundControl connected to the T12 Bluetooth link and its MAVLink Inspector displayed `RADIO_STATUS (109)` from component 68, with counts/rates changing (screenshots supplied 22 October). The operator then reports that `HEARTBEAT (0)` did not appear; the supplied Inspector screenshots show only the `RADIO_STATUS` row in the visible list. This establishes that QGC parsed at least a radio-status message on its tested link. It does **not** establish Cube telemetry, identify which hop loses it, or prove that QGC and Mama GCS used identical remote/device/session settings. QGC's received `RADIO_STATUS` is distinct from its own heartbeat emission.

A separate Mama GCS Classic-session screenshot supplied 22 October shows 482 chunks / 126,757 input bytes, 6,570 raw `0xFE` candidates, zero raw `0xFD` candidates, zero decoded supported messages, 2,577 checksum failures and 3,981 unverified unsupported-ID candidates; the app had recent bytes but no accepted Cube heartbeat or RC sample. These are session totals, not error rates. The screenshots do not establish the same stream bytes as QGC's session. The app parser deliberately supports a bounded message subset and has **no CRC-extra/decoder entry for `RADIO_STATUS (109)`** (`MavlinkParser.crcExtraFor`), so its zero supported count cannot by itself refute QGC's radio-status observation. Raw magic-byte and unsupported-ID counts are unvalidated candidates; checksum failures may include false starts while resynchronizing. Do not conclude baud or electrical corruption from these totals alone.

The operator additionally reports that Mission Planner displays a live Cube and changing RC channels on the laptop connection. The current Cube readback remains `SERIAL2_PROTOCOL=2`, `SERIAL2_BAUD=57`. The operator later reports R12 `RX2`, `TX2`, GND, 5V and SBUS are used, with `TX2 → Cube TELEM2 RX` and `RX2 → Cube TELEM2 TX`; R12 UART2 at 57,600 and forwarding enabled were answered “yes.” Treat this as operator-reported configuration and wiring, not an independent continuity or forwarding measurement. It supersedes the older request to ask which UART is used, but does not prove valid Cube frames reach the phone.

**Next isolated, read-only comparison:** with the same identified T12 Bluetooth device and no laptop USB/other vehicle link feeding QGC, have the hardware team confirm whether a Cube-origin `HEARTBEAT (0)` appears at the Cube TELEM2 output and at the R12 UART2 input/phone side, using their documented safe bench method. Record link/device, source system/component, wire version, and a short count/rate at each point without storing raw packets or device addresses in Git. If valid heartbeat exists at TELEM2 but not R12 UART2, investigate the cable/connector and electrical interface with power off before handling wiring; if R12 receives it but QGC on Bluetooth does not, investigate R12/T12 forwarding; if QGC sees it but Mama GCS still does not, compare the same phone-side session and investigate parser/transport/source filtering. If TELEM2 itself lacks heartbeat, review current Cube stream configuration read-only. No parameters or wiring should be changed based on these screenshots alone.

Software follow-up, if separately approved: support checksum-validated `RADIO_STATUS` as a clearly labelled **radio-only** observation, without allowing it to select an autopilot or satisfy heartbeat/RC gates. This would improve diagnosis, not repair a missing Cube heartbeat. Phase 49 disposable-emulator visual acceptance remains separate.

## Current hardware record — updated 21 October 2026

Latest bench follow-up: **21 October 2026** — the operator confirms the receiver telemetry cable is on Cube **TELEM2** and the separate receiver SBUS lead is on **RCIN**. Supplied photos show a plug in TELEM2 and the Multi Link V1.0 receiver's UART1 (RX1/TX1), UART2 (RX2/TX2), and SBUS labels. The connector obscures its pin order, so the selected UART pair, TX/RX crossover and ground continuity remain unverified. Do not infer them from wire colors or the cable tag.

The same-day physical-phone Classic session (`T12_131`) was actively receiving bytes: 202 chunks, 53,084 bytes, 2,392 MAVLink-1 start-byte candidates, 0 MAVLink-2 start-byte candidates, 0 supported messages decoded, 782 checksum failures, 1,597 unverified unsupported-ID candidates, and input received 0 seconds ago. The app showed `Link lost · Setup` and `No sample received`. This proves only a live byte stream reached the app; it does not validate Cube telemetry, heartbeat or RC values.

Latest live configuration evidence: a user-supplied **21 October 2026** Mission Planner Full Parameter List screenshot shows `SERIAL2_PROTOCOL=2` and `SERIAL2_BAUD=57`. ArduPilot's parameter codes mean MAVLink 2 at 57,600 baud. This is a read-only current Cube readback for TELEM2; the Mission Planner connection selector (`COM10 / 9600`) is a separate laptop-to-Cube connection and does not change the TELEM2 value.

The supplied and user-accepted `Current_Parameters_16_07_2026.param` instead has `SERIAL2_PROTOCOL=11` and `SERIAL2_BAUD=256`. Preserve it as an older accepted file baseline, but do not use those two SERIAL2 values as current live configuration and do not load/write it to reconcile the difference. The remaining unknown is the receiver side: selected R12 UART, TX/RX/GND mapping and its serial forwarding configuration. The file's `SERIAL1_PROTOCOL=2`, `SERIAL1_BAUD=57` values remain for SERIAL1/TELEM1, not the operator-confirmed TELEM2 cable.

Latest operator confirmation: **13 October 2026** — live Cube telemetry reception in Mama GCS through HC-05 → T12 → R12 → Cube is user-confirmed. This is not an independently observed hardware test or proof of command transmission, stopping behaviour or speed-limit enforcement.

Latest supplied bench evidence: **19 October 2026** — a Classic session screenshot shows 120,221 input bytes, 455 chunks, zero decoded supported messages, 419 checksum failures and 643 unsupported-ID candidates. RC values are not received. This does not confirm usable current Cube telemetry or identify the cause; arbitrary or corrupted data can produce parser candidates. A separate screenshot shows an open socket waiting for recent bytes, so do not combine those moments into a single live result. Retain the earlier reception report as historical, not as acceptance of this failing session. Current work must first establish valid supported MAVLink and a selected Cube heartbeat, then fresh RC_CHANNELS.

Use this record before requesting hardware information. The operator explicitly asked that already supplied answers not be requested repeatedly. Older phase reports describe evidence available at the time; their requests for a remote model, parameter file or maximum speed are superseded by this record. Do not ask the operator to repeat these facts unless they report a change or genuinely new evidence conflicts with them. User-reported configuration and photo observations are not physical safety certification.

### Supplied information — retain as the baseline

| Item | Current record and evidence |
| --- | --- |
| Cube configuration | The operator explicitly confirms `Current_Parameters_16_07_2026.param` is correct and instructs us to follow it. Use it as the accepted file baseline despite its filename date; do not keep requesting a new export or reconfirmation. The original export is not bundled in the repository. |
| Autopilot | Cube Orange family with ArduPilot Rover. The operator previously reported version **4.7.0**, then described it as “latest.” Exact currently installed build remains unverified. The CubeOrangePlus upload-selection screenshot is not installed-board/version evidence. Prefer passive `AUTOPILOT_VERSION` or a connected Mission Planner observation when hardware becomes available, rather than repeatedly asking for the version. |
| Remote | **Skydroid T12**. This supersedes the earlier FlySky i6 description of the current phone/remote path. |
| Receiver | **Skydroid R12, Multi Link V1.0**. |
| Phone-facing Bluetooth name | Initially **HC-05**, later **T12_485** confirmed as the T12 remote (seen in both Classic paired devices and BLE discovery), then the operator identified **t12_131** for the later bench test. Use the device identified for the current setup; do not assume all names are the same physical remote or that a name proves protocol. Keep these separate from the VESC adapter. |
| Intended communication route | Phone → HC-05/T12 remote → R12 receiver → Cube. MAVLink is the reported telemetry protocol. On 13 October 2026 the operator confirmed live Cube telemetry reaches Mama GCS through this route. Retain as user-confirmed reception, not an independently observed acceptance test or proof of commands reaching the Cube. |
| Cube telemetry connector | On 2 November the operator confirms the current R12 telemetry lead is on **TELEM1**; the 21 October TELEM2 photo/report is historical. **SBUS → RCIN** is separate. Current TELEM1 pin mapping, crossover and ground continuity have not been independently checked. |
| Remote-control lead | **SBUS → Cube RCIN**, user-confirmed and consistent with the separate yellow/black lead in the photos. |
| Motor driver | **Flipsky Dual 75100 with aluminum PCB**, reported hardware version **“48”**. PWM is the reported control connection from the Cube. Exact firmware and hardware-version identification are not independently verified. |
| Motor-data adapter/path | Operator identifies **Flipsky Bluetooth 2.4G wireless V6 NRF51** and reports motor data comes through Cube MAVLink. Retain those reports; actual VESC feedback wiring, message mapping and live motor measurements have not been demonstrated. PWM control alone does not establish feedback. |
| Maximum permitted speed | **8 km/h (approximately 2.22 m/s)**, explicitly reconfirmed by the operator. Do not ask for this number again. Enforcement remains unverified. |

### Accepted parameter values

These replace conflicting earlier verbal output assignments and calibration numbers for software review. They are file configuration, not proof of the physical motor direction or stop response.

- `SERVO1_FUNCTION=73`: configured left throttle; `SERVO2_FUNCTION=74`: configured right throttle.
- Both outputs: `MIN=1100`, `TRIM=1500`, `MAX=1900`, `REVERSED=1`. Do not relabel minimum/maximum as physically verified forward/reverse commands.
- `RCMAP_ROLL=1`, `RCMAP_THROTTLE=3`.
- The supplied file has `SERIAL1_PROTOCOL=2`, `SERIAL1_BAUD=57` (**57600 baud**), `SERIAL2_PROTOCOL=11`, and `SERIAL2_BAUD=256`. The current user-reported cable is on TELEM1/SERIAL1, so read back live SERIAL1 settings before treating the file values as current. A 21 October Mission Planner screenshot showed `SERIAL2_PROTOCOL=2` and `SERIAL2_BAUD=57` for the then-reported TELEM2 setup; it does not verify the present TELEM1 setup. Preserve the accepted file as history and do not write it to the Cube. Receiver-side UART baud and framing remain unverified.
- `FS_GCS_ENABLE=0`, `FS_THR_ENABLE=0`, `RC_OVERRIDE_TIME=3`. These do not demonstrate a guaranteed stop after phone or radio loss.
- `CRUISE_SPEED=4` (4 m/s, 14.4 km/h) conflicts with the confirmed **8 km/h maximum**. `SPEED_MAX=0` does not establish enforcement of that maximum. Record this as unresolved safety/configuration work, not permission to exceed 8 km/h or silently alter the Cube file.

### Still unanswered or awaiting tests — ask only when needed

1. No additional baud-rate answer is requested: use the accepted **57600 baud** baseline. Investigate receiver/remote settings only if an actual connection failure or new contradictory evidence makes that diagnostic necessary.
2. Earlier telemetry reception was user-confirmed, but the latest supplied bench session has no validated supported messages. Diagnose that specific receive path with read-only evidence rather than repeating model, parameter-file or speed questions. Record actual current-session heartbeat and RC_CHANNELS when available. Neither an open Bluetooth socket nor a BLE stability pass validates Cube reception, outbound commands or safety behaviour.
3. Neutral brake/coast response; phone/app loss and radio-loss behavior; operator manual-takeover switch and procedure; physical emergency-stop presence and effect. These require hardware-team evidence from a secured setup, not a moving-rover disconnect experiment.
4. How the confirmed 8 km/h maximum will be enforced and the accepted file's higher cruise target reconciled. The numerical maximum is already answered.
5. For later motor monitoring: actual VESC feedback connection, controller firmware/identities and demonstrated telemetry fields. Do not ask again for the reported controller or adapter model.

This record is project memory only. It changes no firmware, parameters, vehicle profile, command permissions or safety-gate evidence. Movement and app emergency-stop functionality remain unavailable pending validated integration.

## General integration checklist

Phase 2 adds an optional, manually configured fixed-peer UDP socket. The app starts without an endpoint, vehicle selection, MAVLink session, or assumed controller inventory. Opening this socket only receives raw bytes; it cannot operate the UGV.

## Facts needed before adapters or commands

| Subsystem | Information required |
| --- | --- |
| ArduPilot Rover | Autopilot/firmware version, MAVLink dialect/version, system/component IDs, telemetry rates, supported modes and commands, signing policy, radio/network topology |
| UDP / Bluetooth | Actual endpoint and local ports, trusted network boundary, reconnect expectations; Bluetooth module model, BLE vs Classic transport, service/characteristic or serial profile, framing and pairing policy |
| VESC | Controller model/firmware, number and identity of controllers, CAN/UART wiring, protocol version, baud/bitrate, direct vs gateway vs autopilot telemetry route, documented message mapping |
| Motor measurements | Sensor availability, temperature sources, RPM vs electrical RPM, motor pole pairs before conversion, gearing and wheel dimensions before speed conversion, fault definitions |
| Spray | Pump/output/controller mapping, nozzle count and addressing, normally-open/closed behavior, pressure/flow sensor availability and units, priming/dry-run protection, interlocks and confirmed-off feedback |
| Hydraulics | Controller/protocol, valve and pump mapping, pressure/temperature feedback, neutral/de-energized behavior, limits, mechanical interlocks and emergency-stop behavior |
| Battery / sensors | Telemetry source, pack configuration, available measurements, calibration, units and machine-specific thresholds |
| Safety | Physical emergency stop, motor/brake response, link-loss failsafe, deadman timeout, spray/hydraulic safe behavior, authority arbitration and a controlled test procedure |

VESC telemetry is **not presumed to exist in MAVLink**. It may arrive through an independently authenticated transport, a documented controller gateway, or a supported autopilot mapping. `VescRepository` is separate from `MavlinkRepository` for this reason. No CAN frames, UART packets, relay/servo numbers, nozzle count or hardware thresholds have been invented.

### Candidate VESC hardware supplied by the operator

The paragraphs below preserve the earlier reference basis. The current record above now includes the operator's V6 NRF51 adapter identification; do not interpret the older “module model not verified” wording as a reason to ask for the model again. Independent protocol/path validation is still pending.

The operator supplied a [manual page for the Flipsky Dual 75100](https://manuals.plus/ae/1005004267433267) and reports the installed controller is the **Dual 75100 with aluminum PCB**, hardware version **"48"**, and is connected by Bluetooth. These are operator-reported identifiers; the exact meaning/format of "48" still needs confirmation from a VESC Tool identification screen or board label. Flipsky's [Dual 75100 product page](https://flipsky.net/products/flipsky-dual-75100-with-aluminum-pcb-based-on-vesc-for-electric-skateboard-electric-scooter-ebike-speed-controller) lists USB, CAN and UART interfaces and two motor channels. The installed Bluetooth module model, BLE vs Classic protocol, and pairing behavior are not yet verified. This does not establish firmware, controller/CAN IDs, telemetry format or a phone-reachable data path for this app. Flipsky describes its [nRF51 module](https://flipsky.net/products/bluetooth-module-2-4g-wireless-based-upon-the-nrf51_vesc-project) as BLE over a VESC UART configured at 115200 baud; do not assume this is the installed module.

The operator reports that the hardware team uses a VESC mobile app to view controller data. This indicates that data is available through their existing tool, but does not by itself identify the app/version, all visible fields, the Bluetooth module/protocol, or a data interface Mama GCS can use. VESC Tool is a separate client; Mama GCS will need its own compatible, documented receive connection and must not infer controller state from the other app.

Before implementing a live read-only VESC adapter, obtain: (1) photos of the installed board label, Bluetooth module label and connector wiring; (2) VESC Tool screenshots showing the exact hardware-version string (to clarify "48"), firmware identification for each side, and any CAN/controller IDs; (3) confirmation that VESC Tool on this Android phone can connect to this module and read both controllers, plus the Bluetooth device name and module type; and (4) an example telemetry capture from both sides with field definitions and update rates. The app now has a bounded BLE-only discovery screen under Systems → VESC Bluetooth; run it while VESC Tool is disconnected and report a likely device name and advertised service UUIDs. An empty result does not exclude Bluetooth Classic / SPP or a non-advertising/connected BLE module. See [Phase 8a](phase-8a-report.md). The Flipsky page warns that phase filtering is unsupported on this model and cautions against upgrading factory firmware; do not change ESC firmware or configuration as part of app integration without hardware-team validation.

## Future command acceptance gates

Before any phase enables commands, require a trusted authenticated session, backend/use-case authorization, provisioned vehicle identity, supported capability and verified hardware mapping, fresh relevant telemetry, correct mode/interlocks, explicit command outcome handling, and confirmation of resulting state. A write/send or ACK alone must not be described as a physically confirmed stop or actuator state.

Link health is not subsystem health. Every telemetry adapter will need per-source timestamps, units/range validation and freshness policies. The current screen projection hides all values when the selected vehicle connection is not `CONNECTED`; this conservative Phase 1 behavior is not a substitute for per-subsystem freshness later.

The disabled emergency-stop UI cannot replace the independent physical safety system. No field operation is supported by this build.

## Phase 7 drive gate foundation

`DriveSafetyGate` now expresses the minimum evidence categories as a pure deny-by-default policy. Its default snapshot satisfies no checks, and the Control screen only renders the checklist. There is still no trusted identity provider, permission-bearing command use case, signed MAVLink verifier, approved vehicle profile, command route, deadman lease owner, or actuator/stop command sender. The checklist is not a readiness verdict, does not grant authority, and must not be populated from operator-editable UI state. Continue to keep all movement, arming, and stop controls unavailable until the facts above are verified for the actual installed UGV.

2026-12-19 Phase 323 correction: the proposed command route is now Zenoh, so the pure gate names authenticated command-peer/writer policy and fresh state from the pinned vehicle instead of MAVLink signing and heartbeat. These are still unsatisfied evidence categories, not Zenoh SDK claims or a live verifier. The app has no trusted command-session provider or sender. Received telemetry, a local account and an open Zenoh session cannot satisfy these checks by themselves.
