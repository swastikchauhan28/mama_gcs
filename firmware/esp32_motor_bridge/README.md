# ESP32 motor bridge: source-only safety candidate

## Confirmed PlatformIO project variant (16 December 2026)

The owner confirmed that the project supplied as `esp32_ardupilot_bridge` is the
source used to flash the small rover's ESP32. Its active `src/main.cpp` differs
from the earlier standalone file in motor dead zone, ramp, minimum duty, 50 Hz
stream request, MAVLink sender identity, and LED behavior. The staged copy at
`platformio/src/main.cpp` preserves those active values and adds only the
independent arm/servo freshness gate, strict system/component filter, immediate
zero PWM on disarm/expiry, and safe default `ENABLE_PHYSICAL_MOTORS=false`.
The Downloads original and the device are untouched.

`platformio/platformio.ini` retains the owner's `esp32dev`/Arduino environment
and Jetson MAVLink include path but omits upload settings. It is **not** a
reproducible target build yet: `espressif32` is unpinned, and this Windows host
has neither PlatformIO nor the Jetson MAVLink headers. Before a target compile,
record the actual Core, platform, framework and generated MAVLink header versions;
review and pin them rather than selecting a new version by guess. Only run
`pio run -d firmware/esp32_motor_bridge/platformio -e esp32dev` in a controlled
environment with that dependency path. Do not run an upload target or flash the
compile-only artifact. Default motor outputs are disabled even if it is flashed
accidentally, but the file is not a qualified release.

The confirmed deployed source advertises system 1/component 200 as a ground
rover with a generic autopilot. In the repository copy, the approved Phase 294
source-only correction keeps those IDs but advertises
`MAV_TYPE_ONBOARD_CONTROLLER` and `MAV_AUTOPILOT_INVALID`. This lets Mama GCS
ignore an ESP32-first heartbeat and select a later ArduPilot heartbeat in a
synthetic mixed-source test. The supplied Jetson bridge still accepts any first
heartbeat in `wait_heartbeat()`; its active route and behavior are unverified.
The deployed ESP32 has not been changed. SERVO1/left and SERVO3/right remain
unverified wiring assumptions, and no battery or encoder reading path appears
here. See [Phase 294](../../docs/phase-294-report.md).

The shared fake-pin test can compile this staged source through
`tests/motor_bridge_platformio_host_test.cpp`. It supplies decoded messages and
fake hardware only, so it cannot prove real MAVLink parsing, serial timing, PWM
electrical behavior or physical stopping.

The owner supplied esp32_bridge_node.cpp from the currently flashed ESP32
(source SHA-256 eec2665d66ae8cb03eda79bf5131bbb68f206d5b12ed75a722120004130c48f2).
This repository copy changes only the firmware source and its local synthetic tests.
It has **not** been built for the target board, flashed, or tested with motor power.

## Motor authority

The bridge reads ArduPilot HEARTBEAT and SERVO_OUTPUT_RAW on serial at 921600 baud.
It admits those two message types only from system 1, component 1. Motor PWM requires
an armed heartbeat no older than 2,500 ms and a servo output no older than 300 ms.
Other MAVLink packets may keep the link indicator alive but cannot refresh motor
authority. Disarm and either timeout write zero PWM immediately. A fresh arm
transition requires a new servo output. Unsigned MAVLink source IDs are filters,
not authentication.

The existing channel assumption is SERVO1 for left and SERVO3 for right. The code
limits PWM duty to 50% and ramps normal speed changes; that is not a verified rover
speed limit or a substitute for a physical stop. Confirm channel mapping, direction,
motor-driver behavior, independent emergency stop, and actual installed binary
before any powered bench test. Propulsion stays isolated for this source review.

Phase 300's [offline report](../../docs/phase-300-esp32-stop-path.md) found that
the then-staged code accepted a decoded servo frame with left 1900 and right 0 and,
with physical output simulated enabled, wrote left fake PWM duty 25 and right 0.
An invalid required motor field did not neutralize the whole frame. The opt-in
fail-closed assertion was red at that revision. This was source-level evidence,
not evidence of installed behavior; the staged project has not been target-built
or flashed.

Phase 301's approved [source-only gate](../../docs/phase-301-esp32-invalid-servo.md)
rejects a decoded servo frame as a whole if either assumed required motor pulse
is outside the existing inclusive 900–2100 us range. It writes zero fake PWM
immediately, invalidates servo freshness and waits for a new valid frame while
the independent arm heartbeat stays current. The Phase 300 red assertion now
passes in both staged-source host modes. Confirm that SERVO1 and SERVO3 are
both required motor outputs before a target build or deployment; an unavailable
channel value will stop both motors by design. No target build or flash occurred.

ENABLE_PHYSICAL_MOTORS defaults to false in this repository copy. Enabling it
requires a separate reviewed target build and hardware test procedure.

Phase 302 adds a [read-only build-input inventory](phase302_build_inventory.py)
and [report](../../docs/phase-302-esp32-build-inputs.md). The original project
does not pin `espressif32` or carry its generated MAVLink headers. Local Windows
and Ubuntu runs found no PlatformIO packages or headers, so this phase produced
no ESP32 target artifact. The inventory suppresses paths and upload settings and
flags a visible physical-output build override; the builder must review its
output and supply exact historical build versions before a reproducible compile.

## Synthetic host test

The test compiles the actual firmware file against local fake Arduino/MAVLink
headers and fake PWM pins. It exercises six scenarios in each build mode:
stale servo with other traffic, wrong source and arm order, disarm/rearm,
heartbeat timeout during servo traffic, link loss and recovery, and millis() rollover.

From the repository root:

~~~powershell
New-Item -ItemType Directory -Path app/build/phase291-esp32-host -Force | Out-Null
g++ -std=c++17 -Wall -Wextra -Werror -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_host_test.cpp -o app/build/phase291-esp32-host/motor_bridge_default.exe
g++ -std=c++17 -Wall -Wextra -Werror -DENABLE_PHYSICAL_MOTORS=true -I firmware/esp32_motor_bridge/tests/stubs firmware/esp32_motor_bridge/tests/motor_bridge_host_test.cpp -o app/build/phase291-esp32-host/motor_bridge_simulated_enabled.exe
./app/build/phase291-esp32-host/motor_bridge_default.exe
./app/build/phase291-esp32-host/motor_bridge_simulated_enabled.exe
~~~

The fake parser supplies already-decoded messages; this test does not validate
wire framing, electrical timing, the real MAVLink library, target-board compilation,
or physical stop behavior. The owner's Arduino/PlatformIO project and dependency
versions were not provided, so no target build claim is possible yet. No battery
or encoder measurement/publication is present in this firmware file.
