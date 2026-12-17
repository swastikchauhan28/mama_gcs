#include <climits>
#include <cstdint>
#include <cstdlib>
#include <iostream>
#include <vector>
#include "stubs/Arduino.h"
#include "stubs/common/mavlink.h"

// Compile the actual firmware with fake pins and a synthetic MAVLink decoder.
// This never opens a serial device or drives a physical pin.
#ifndef MOTOR_BRIDGE_SOURCE
#define MOTOR_BRIDGE_SOURCE "../esp32_bridge_node.cpp"
#endif
#ifndef EXPECTED_BRIDGE_SYSID
#define EXPECTED_BRIDGE_SYSID 2
#define EXPECTED_BRIDGE_COMPID 158
#endif
#include MOTOR_BRIDGE_SOURCE

FakeSerial Serial;
static unsigned long test_now = 0;
static int pwm_left = 0;
static int pwm_right = 0;
static std::vector<mavlink_message_t> frames;

unsigned long millis() { return test_now; }
void delay(unsigned long ms) { test_now += ms; }
void pinMode(int, int) {}
void digitalWrite(int, int) {}
void ledcSetup(int, int, int) {}
void ledcAttachPin(int, int) {}
void ledcWrite(int channel, int duty) {
    if (channel == PWM_CH_LEFT) pwm_left = duty;
    if (channel == PWM_CH_RIGHT) pwm_right = duty;
}
long map(long value, long fromLow, long fromHigh, long toLow, long toHigh) {
    return (value - fromLow) * (toHigh - toLow) / (fromHigh - fromLow) + toLow;
}
bool mavlink_parse_char(uint8_t, uint8_t byte, mavlink_message_t* message, mavlink_status_t*) {
    if (byte == 0 || byte > frames.size()) return false;
    *message = frames[byte - 1];
    return true;
}
#define CHECK(condition) do { if (!(condition)) { \
    std::cerr << "FAIL line " << __LINE__ << ": " #condition "\n"; std::exit(1); \
} } while (0)

void reset() {
    test_now = 0;
    pwm_left = pwm_right = 0;
    Serial.clear();
    frames.clear();
    fake_heartbeat_pack = {};
    last_packet_time = last_arm_heartbeat_time = last_servo_output_time = 0;
    last_hb_time = last_telemetry_time = last_ramp_time = 0;
    total_packets_received = 0;
    have_arm_heartbeat = have_servo_output = false;
    is_connected = is_armed = joystick_active = motors_active = false;
    dynamic_step_start = 0;
    dynamic_interval = 100;
    dynamic_led_state = false;
    current_left_us = current_right_us = 1500;
    target_left_speed = target_right_speed = actual_left_speed = actual_right_speed = 0;
    setup();
}
void send(uint32_t id, uint8_t sysid = 1, uint8_t compid = 1,
          uint8_t baseMode = 0, uint16_t left = 1500, uint16_t right = 1500) {
    mavlink_message_t message;
    message.msgid = id;
    message.sysid = sysid;
    message.compid = compid;
    message.base_mode = baseMode;
    message.servo1_raw = left;
    message.servo3_raw = right;
    frames.push_back(message);
    CHECK(frames.size() < 256);
    Serial.push(static_cast<uint8_t>(frames.size()));
    loop();
}
void advance(unsigned long ms) { test_now += ms; loop(); }
void armedHeartbeat() {
    send(MAVLINK_MSG_ID_HEARTBEAT, 1, 1, MAV_MODE_FLAG_SAFETY_ARMED);
}
void movingServo() {
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 1900, 1900);
    advance(10); // The firmware applies the normal ramp on its 10 ms tick.
}
void expectMovingIfEnabled() {
    CHECK(motor_input_fresh(test_now));
#if ENABLE_PHYSICAL_MOTORS
    CHECK(pwm_left > 0 && pwm_right > 0);
#else
    CHECK(pwm_left == 0 && pwm_right == 0);
#endif
}
void test_stale_servo_during_other_traffic() {
    reset();
    armedHeartbeat();
    advance(10);
    movingServo();
    expectMovingIfEnabled();
    for (int i = 0; i < 8; ++i) {
        test_now += 50;
        send(99, 2, 158); // unrelated packets keep the link alive
    }
    CHECK(is_connected);
    CHECK(!servo_output_fresh(test_now));
    CHECK(pwm_left == 0 && pwm_right == 0);
    CHECK(target_left_speed == 0 && target_right_speed == 0);
}
void test_source_filter_and_arm_order() {
    reset();
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 1900, 1900);
    CHECK(!motor_input_fresh(test_now));
    send(MAVLINK_MSG_ID_HEARTBEAT, 1, 100, MAV_MODE_FLAG_SAFETY_ARMED);
    send(MAVLINK_MSG_ID_HEARTBEAT, 2, 1, MAV_MODE_FLAG_SAFETY_ARMED);
    CHECK(!is_armed);
    armedHeartbeat();
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 2, 1, 0, 1900, 1900);
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 100, 0, 1900, 1900);
    CHECK(!have_servo_output);
    CHECK(pwm_left == 0 && pwm_right == 0);
    advance(10);
    movingServo();
    expectMovingIfEnabled();
}
void test_disarm_is_immediate_and_rearm_needs_new_servo() {
    reset();
    armedHeartbeat();
    advance(10);
    movingServo();
    expectMovingIfEnabled();
    send(MAVLINK_MSG_ID_HEARTBEAT, 1, 1, 0);
    CHECK(!is_armed && !have_servo_output);
    CHECK(pwm_left == 0 && pwm_right == 0);
    CHECK(actual_left_speed == 0 && actual_right_speed == 0);
    armedHeartbeat();
    CHECK(!motor_input_fresh(test_now));
    CHECK(pwm_left == 0 && pwm_right == 0);
    advance(10);
    movingServo();
    expectMovingIfEnabled();
}
void test_stale_heartbeat_during_servo_stream() {
    reset();
    armedHeartbeat();
    advance(10);
    movingServo();
    for (int i = 0; i < 55; ++i) {
        test_now += 50;
        movingServo(); // current servo stream cannot replace an expired arm heartbeat
    }
    CHECK(!is_armed);
    CHECK(!motor_input_fresh(test_now));
    CHECK(pwm_left == 0 && pwm_right == 0);
    armedHeartbeat();
    CHECK(!have_servo_output);
    CHECK(pwm_left == 0 && pwm_right == 0);
    advance(10);
    movingServo();
    expectMovingIfEnabled();
}
void test_link_loss_requires_new_arm_and_servo() {
    reset();
    armedHeartbeat();
    advance(10);
    movingServo();
    expectMovingIfEnabled();
    advance(LINK_TIMEOUT_MS + 1);
    CHECK(!is_connected && !is_armed);
    CHECK(pwm_left == 0 && pwm_right == 0);
    send(99, 2, 158); // unrelated traffic alone cannot restore authority
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 1900, 1900);
    CHECK(!motor_input_fresh(test_now));
    CHECK(pwm_left == 0 && pwm_right == 0);
    armedHeartbeat();
    CHECK(!motor_input_fresh(test_now));
    advance(10);
    movingServo();
    expectMovingIfEnabled();
}
void test_millis_rollover() {
    reset();
    test_now = ULONG_MAX - 100;
    armedHeartbeat();
    advance(10);
    movingServo();
    test_now += 150; // wraps the 32-bit clock used by ESP32 millis()
    send(99, 2, 158);
    CHECK(motor_input_fresh(test_now));
    test_now += 301;
    send(99, 2, 158);
    CHECK(!motor_input_fresh(test_now));
    CHECK(pwm_left == 0 && pwm_right == 0);
}
void test_unparsed_bytes_do_not_refresh_motor_authority() {
    reset();
    armedHeartbeat();
    advance(10);
    movingServo();
    expectMovingIfEnabled();
    const unsigned long accepted_packets = total_packets_received;
    const unsigned long accepted_at = last_packet_time;

    // Fake parser rejects 0 and 255. This tests the firmware's response to a
    // parser rejection, not the real MAVLink library's CRC or framing rules.
    test_now = last_servo_output_time + SERVO_TIMEOUT_MS;
    Serial.push(0);
    loop();
    CHECK(total_packets_received == accepted_packets);
    CHECK(last_packet_time == accepted_at);
    CHECK(servo_output_fresh(test_now)); // Equality is still inside the window.
    CHECK(is_connected);

    ++test_now;
    Serial.push(255);
    loop();
    CHECK(total_packets_received == accepted_packets);
    CHECK(!servo_output_fresh(test_now));
    CHECK(!is_connected);
    CHECK(pwm_left == 0 && pwm_right == 0);
    CHECK(target_left_speed == 0 && target_right_speed == 0);
}
void test_invalid_motor_pulse_observation() {
    reset();
    armedHeartbeat();
    advance(10);
    // This is a decoded SERVO_OUTPUT_RAW with one valid assumed motor channel
    // and one out-of-range channel. The parser stub does not validate fields.
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 1900, 0);
    advance(10); // Apply the next scheduled ramp update before checking PWM.
#ifdef ASSERT_INVALID_SERVO_FAIL_CLOSED
    CHECK(pwm_left == 0 && pwm_right == 0);
    CHECK(!have_servo_output);
    CHECK(!motor_input_fresh(test_now));
    CHECK(target_left_speed == 0 && target_right_speed == 0);
#else
    CHECK(have_servo_output);
    CHECK(current_left_us == 1900 && current_right_us == 0);
    CHECK(pwm_right == 0);
#if ENABLE_PHYSICAL_MOTORS
    std::cout << "OBSERVED: invalid right motor pulse; simulated left PWM=" << pwm_left << "\n";
#else
    CHECK(pwm_left == 0);
#endif
#endif
}
#ifdef ASSERT_INVALID_SERVO_FAIL_CLOSED
void test_invalid_frame_stops_active_motion_and_needs_fresh_servo() {
    reset();
    armedHeartbeat();
    advance(10);
    movingServo();
    expectMovingIfEnabled();
    const unsigned long accepted_servo_at = last_servo_output_time;
    advance(10);
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 1900, 0);
    CHECK(pwm_left == 0 && pwm_right == 0); // No ramp delay on rejection.
    CHECK(!have_servo_output);
    CHECK(last_servo_output_time == accepted_servo_at);
    CHECK(!motor_input_fresh(test_now));
    CHECK(current_left_us == PWM_NEUTRAL && current_right_us == PWM_NEUTRAL);
    CHECK(actual_left_speed == 0 && actual_right_speed == 0);
    CHECK(target_left_speed == 0 && target_right_speed == 0);
    CHECK(is_armed); // Arm state stays with the independently fresh heartbeat.
    advance(10);
    CHECK(pwm_left == 0 && pwm_right == 0);
    movingServo();
    expectMovingIfEnabled();
}
void test_required_servo_pulse_bounds() {
    reset();
    armedHeartbeat();
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 900, 2100);
    CHECK(have_servo_output); // Inclusive bounds match the existing converter.
    const unsigned long accepted_servo_at = last_servo_output_time;
    advance(1);
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 899, 1500);
    CHECK(!have_servo_output);
    CHECK(last_servo_output_time == accepted_servo_at);
    CHECK(pwm_left == 0 && pwm_right == 0);
    send(MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, 1, 1, 0, 1500, 2101);
    CHECK(!have_servo_output);
    CHECK(pwm_left == 0 && pwm_right == 0);
}
#endif
void test_heartbeat_identifies_motor_bridge_as_non_autopilot() {
    reset();
    send_heartbeat();
    CHECK(fake_heartbeat_pack.called);
    CHECK(fake_heartbeat_pack.system_id == EXPECTED_BRIDGE_SYSID &&
          fake_heartbeat_pack.component_id == EXPECTED_BRIDGE_COMPID);
    CHECK(fake_heartbeat_pack.type == MAV_TYPE_ONBOARD_CONTROLLER);
    CHECK(fake_heartbeat_pack.autopilot == MAV_AUTOPILOT_INVALID);
    CHECK(fake_heartbeat_pack.base_mode == 0);
    armedHeartbeat();
    send_heartbeat();
    CHECK(fake_heartbeat_pack.base_mode == MAV_MODE_FLAG_SAFETY_ARMED);
}
int main() {
    test_heartbeat_identifies_motor_bridge_as_non_autopilot();
    test_stale_servo_during_other_traffic();
    test_source_filter_and_arm_order();
    test_disarm_is_immediate_and_rearm_needs_new_servo();
    test_stale_heartbeat_during_servo_stream();
    test_millis_rollover();
    test_link_loss_requires_new_arm_and_servo();
    test_unparsed_bytes_do_not_refresh_motor_authority();
    test_invalid_motor_pulse_observation();
#ifdef ASSERT_INVALID_SERVO_FAIL_CLOSED
    test_invalid_frame_stops_active_motion_and_needs_fresh_servo();
    test_required_servo_pulse_bounds();
#endif
    std::cout << "PASS: heartbeat identity, motor-gate and invalid-pulse cases"
#if ENABLE_PHYSICAL_MOTORS
              << " (simulated PWM enabled)\n";
#else
              << " (default physical output disabled)\n";
#endif
}
