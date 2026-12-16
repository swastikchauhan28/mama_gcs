// Exercise the staged PlatformIO main.cpp through the shared fake-pin scenarios.
#define EXPECTED_BRIDGE_SYSID 1
#define EXPECTED_BRIDGE_COMPID 200
#define MOTOR_BRIDGE_SOURCE "../platformio/src/main.cpp"
#include "motor_bridge_host_test.cpp"
