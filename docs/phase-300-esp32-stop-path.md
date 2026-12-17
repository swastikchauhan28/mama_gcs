# Phase 300: offline ESP32 stop-path verification

## Scope and baseline

The owner approved an offline review of the supplied motor-controller source, synthetic tests for stale or malformed commands, and a target build only if the toolchain is already available. This phase does not change firmware, build settings or a deployed rover. Baseline: clean isolated checkout at `a510891e8edab86d80fd344062461a0297bc6a4e`. Model: GPT-6; exact build unavailable. Decision D-300-01 was drafted before test edits.

The input is serial MAVLink decoded in `firmware/esp32_motor_bridge/platformio/src/main.cpp::loop`. Only system 1/component 1 HEARTBEAT and SERVO_OUTPUT_RAW change arm and motor inputs. The loop checks packet, heartbeat and servo freshness before PWM updates. Its latest-packet, arm-heartbeat and servo timestamps, target speeds and actual speeds are fixed-size, loop-local state; there is no command queue or persistence. The fake-pin harness compiles that actual source with fake Arduino pins and an already-decoded MAVLink message queue bounded below 256 frames. It has no serial device, Jetson, ESP32 or electrical motor output. The serial parser and the assumed SERVO1/left and SERVO3/right channels are trust boundaries; matching unsigned MAVLink IDs does not authenticate the source.

## Verification plan

- Add a corrupt-byte stream case that never yields a parsed message: packet count must not rise and the staged candidate must command zero PWM after the freshness window even if bytes continue to arrive. Test the boundary of the 300 ms servo window.
- Add an invalid servo-pulse case to document whether one out-of-range motor field can coexist with a moving other side. Treat any such partial output as a blocker for the next firmware-design review, not as a qualified safe behavior.
- Compile and run default physical-output-off and simulated-output-enabled host variants with warnings as errors. Check whether PlatformIO and required generated MAVLink headers already exist; do not download, change the unpinned platform, run `pio run -t upload`, connect to hardware or claim a target build from fake headers.
- Review changed files, tests and secret patterns. Record exact commands and results below. No Android build is needed because app source is unchanged.

## Evidence and outcome — 2026-12-17

The pre-edit C++11 baseline passed the existing heartbeat-identity and six motor-gate scenarios in both modes. The new tests exercise parser rejection at the 300 ms equality boundary and one millisecond afterward, plus an out-of-range right motor pulse in an otherwise decoded frame. The first invalid-pulse run printed zero left PWM because the test observed it before the 10 ms ramp tick; the harness was corrected to advance that tick and rerun. This was a test timing mistake, not evidence that the firmware rejected the pulse.

| Check | Actual result |
| --- | --- |
| Staged source, `ENABLE_PHYSICAL_MOTORS=false` | C++11 build with `-Wall -Wextra -Werror` and test executable passed. A corrupt byte did not refresh the accepted-packet time/count; PWM was zero after expiry. Invalid right pulse left both fake PWM outputs zero because the default build disables physical output. |
| Staged source, simulated `ENABLE_PHYSICAL_MOTORS=true` | Same build/test passed the existing gates and corrupt-byte expiry. With a decoded SERVO_OUTPUT_RAW carrying left `1900` and right `0`, the next ramp tick wrote left fake PWM duty **25**, right **0**. The invalid right field still refreshed servo freshness. |
| Opt-in fail-closed assertion in simulated-output mode | **Failed as expected**, exit 1: `pwm_left == 0 && pwm_right == 0` was false. This is an open defect in the staged source, not a passing safety gate. |
| Shared harness against the older standalone source | C++11 default-off and simulated-output variants both passed. The latter observed left fake PWM duty 6 for the same invalid right pulse; this does not change the staged-source finding. |
| Target-board build | **Not run.** `python -m platformio --version` reported no PlatformIO module, no `pio` executable was found, and the configured Jetson MAVLink `common/mavlink.h` path was absent from the local WSL environment. The repository's `platform = espressif32` is unpinned; no package was installed or version guessed. |

Exact host commands from the repository root (executables stay under ignored `app/build/phase300-esp32-host/`):

~~~powershell
g++ -std=c++11 -Wall -Wextra -Werror -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_platformio_host_test.cpp -o app/build/phase300-esp32-host/staged_default.exe
.\app\build\phase300-esp32-host\staged_default.exe
g++ -std=c++11 -Wall -Wextra -Werror -DENABLE_PHYSICAL_MOTORS=true -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_platformio_host_test.cpp -o app/build/phase300-esp32-host/staged_simulated_enabled.exe
.\app\build\phase300-esp32-host\staged_simulated_enabled.exe
g++ -std=c++11 -Wall -Wextra -Werror -DENABLE_PHYSICAL_MOTORS=true -DASSERT_INVALID_SERVO_FAIL_CLOSED -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_platformio_host_test.cpp -o app/build/phase300-esp32-host/staged_invalid_pulse_gate.exe
.\app\build\phase300-esp32-host\staged_invalid_pulse_gate.exe
~~~

The legacy check used the same options with `tests/motor_bridge_host_test.cpp` as input and `legacy_default.exe` / `legacy_simulated_enabled.exe` as outputs. The availability check used `Get-Command pio,platformio`, `python -m platformio --version`, and a local WSL `command -v pio` plus `test -e` of the configured MAVLink header path. No target build command was invoked because those prerequisites were absent.

Final review: `git diff --check` passed, the seven-file changed list and tracked diff contained only this test/record phase, the new report had no trailing whitespace or unresolved local links, and a scoped secret-assignment pattern scan of the new report and test found no matches. No production dependency, build configuration, firmware, external destination or Android behavior was changed. These scoped checks are not a full repository secret audit.

The output-mode test uses fake PWM writes, not a physical motor. The observation identifies a source-level partial-output risk if one required channel contains `0` while the other requests motion; whether the live ArduPilot stream can produce that pair, the installed firmware identity and actual wiring are unknown. The already-flashed owner-reported project has a separate stale-servo watchdog risk. A safety change should reject or neutralize the entire two-motor command on invalid required fields after the channel contract is confirmed; that design and any firmware edit require separate review.

## Limits and next gate

Even a passing host test cannot prove real MAVLink frame rejection, timing under a continuous serial backlog, which binary is flashed, motor direction, electrical zero, independent stop or RC/app arbitration. The Jetson runtime route remains unknown. A controlled target compile with reviewed platform/core/MAVLink versions and the hardware team's propulsion-isolated acceptance procedure are separate gates. Rollback of this repository-only phase is a reviewed inverse of its test and record changes; no device or app data is touched.
