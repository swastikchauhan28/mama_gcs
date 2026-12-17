# Phase 301: staged ESP32 whole-frame invalid-servo gate

## Approved scope and design

The owner approved a source-only fix after Phase 300's synthetic partial-output finding. Baseline is clean isolated checkout `d061967de586745fed01f9d24711e0e7046cb2d0`. Decision D-301-01 was drafted before source/test edits. Model GPT-6; exact build unavailable. This changes only the repository's staged ESP32 PlatformIO motor bridge and its fake-pin tests; it does not flash the rover or enable app movement.

The expected autopilot's serial MAVLink SERVO_OUTPUT_RAW enters `platformio/src/main.cpp::loop`, where SERVO1 and SERVO3 are assumed required motor channels. The existing `us_to_target_speed` treats pulses outside inclusive 900–2100 microseconds as invalid. The new gate will apply that range to **both** required fields before accepting either. On a bad field it will invalidate the latest servo input, clear targets and write zero to both fake PWM outputs immediately. On a valid frame, the existing armed-heartbeat, 300 ms servo expiry, 300 ms link expiry and normal 10 ms ramp still apply. A fresh valid frame may restore motion while the heartbeat is armed and current. The state remains fixed-size timestamps, booleans and two motor speeds in one loop, with no queue, persistence or network output.

Acceptance: promote the Phase 300 opt-in red assertion into the ordinary staged-source test; add a case where an invalid frame arrives after motion and stops both outputs immediately; check invalid `899`/`2101` and inclusive `900`/`2100` boundaries and recovery on a fresh valid frame; rerun default-off and simulated-output host variants with warnings as errors. Keep the older standalone source's observational test separate because it is historical, not the staged candidate. No target build is claimed while PlatformIO and configured generated MAVLink headers are unavailable.

Risk and rollback: a legitimate zero or out-of-range value on either assumed required channel will stop both outputs, potentially interrupting operation. The physical channel contract, installed image, parser behavior, electrical stop and RC/app arbitration remain unverified. The change is limited to a repository candidate; a reviewed inverse of this phase's diff restores the prior source, but is not a rover rollback. No physical acceptance or customer release follows from fake-pin tests.

## Verification and outcome — 2026-12-17

Before the source edit, the promoted simulated-output test failed at `pwm_left == 0 && pwm_right == 0` (exit 1). The code now uses one `motor_pulse_valid` range for admission and conversion. After decoding an expected-source servo message, it checks both assumed required fields before refreshing servo time. An invalid field clears `have_servo_output`, resets displayed raw pulse state to neutral, clears joystick activity, and calls `stop_motors_immediately()`. The independent armed heartbeat remains intact; only a later valid servo frame can restore motor input. No new buffer, persistent state, dependency, destination or app command path was added.

Fresh C++11 fake-pin checks compiled with `-Wall -Wextra -Werror` and passed in all four variants: staged source default-off, staged source simulated-output-enabled, historical standalone source default-off, and historical standalone simulated-output-enabled. The staged gate now passes the formerly red left `1900`/right `0` case, immediate stop from a previously moving state, unchanged accepted-servo timestamp after rejection, no movement until fresh valid servo, `899`/`2101` rejection, and inclusive `900`/`2100` admission. The earlier heartbeat, disarm, stale-servo, stale-link, sender-filter and timer-wrap cases also remain in the shared harness. The historical source still prints left fake PWM duty 6 for the invalid-right observation; it was not changed or qualified by this phase.

Exact focused commands from the repository root, writing only ignored test executables:

~~~powershell
New-Item -ItemType Directory -Path app/build/phase301-esp32-host -Force | Out-Null
g++ -std=c++11 -Wall -Wextra -Werror -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_platformio_host_test.cpp -o app/build/phase301-esp32-host/staged_default.exe
.\app\build\phase301-esp32-host\staged_default.exe
g++ -std=c++11 -Wall -Wextra -Werror -DENABLE_PHYSICAL_MOTORS=true -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_platformio_host_test.cpp -o app/build/phase301-esp32-host/staged_simulated_enabled.exe
.\app\build\phase301-esp32-host\staged_simulated_enabled.exe
g++ -std=c++11 -Wall -Wextra -Werror -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_host_test.cpp -o app/build/phase301-esp32-host/legacy_default.exe
.\app\build\phase301-esp32-host\legacy_default.exe
g++ -std=c++11 -Wall -Wextra -Werror -DENABLE_PHYSICAL_MOTORS=true -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_host_test.cpp -o app/build/phase301-esp32-host/legacy_simulated_enabled.exe
.\app\build\phase301-esp32-host\legacy_simulated_enabled.exe
~~~

The PlatformIO target build remains blocked by the absent PlatformIO executable/module, absent configured generated MAVLink headers, and unpinned `espressif32` platform. No target package was installed, build configuration changed or upload attempted. No Jetson, ESP32, serial port, motor, phone, caster or live ROS 2 domain was contacted. The app's production movement path remains unavailable. Fake parser acceptance, sender IDs and pin writes cannot establish a physical stop. The source does not emit a specific invalid-frame fault counter, and no independent stop signal is proven; this is still an operational detection/recovery gap.

Final review: `git diff --check` passed; all nine changed paths were scoped to this source, test and record phase, with no removed safety test or relaxed assertion. The new report and changed files had no trailing whitespace; all seven local Markdown links in changed records resolved. A scoped secret-assignment pattern scan of changed files found no matches. This is not a full repository secret audit. The only executable behavior change is the staged ESP32 servo admission gate; build configuration, dependencies and Android app code are unchanged. The owner has not reviewed the diff or accepted physical behavior on the rover.
