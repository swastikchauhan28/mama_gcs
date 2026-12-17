#include <Arduino.h>
#include <common/mavlink.h>

// ============================================================================
// Rover Configuration & Safety Options
// ============================================================================
// A physical-output build requires a separately reviewed, explicit opt-in.
#ifndef ENABLE_PHYSICAL_MOTORS
#define ENABLE_PHYSICAL_MOTORS false
#endif

// Motor Power & Speed Caps
const float MAX_SPEED_PERCENT = 0.50f;                     // 50% max speed cap for safety
const int   MAX_PWM_DUTY      = (int)(255 * MAX_SPEED_PERCENT); // 127 duty max (out of 255)
const int   MIN_PWM_DUTY      = 15;                        // Kickstart floor to prevent stall/hum

// Motor Direction Inversion Flags (Cytron MDD20A / MDD10A)
// If a motor drives backward when stick is pushed forward, flip to true.
const bool INVERT_LEFT_DIR  = false;
const bool INVERT_RIGHT_DIR = false;

// Slew Rate Limiter (Protects MOSFETs, gears, and battery from sudden current surges)
const int SLEW_STEP = 25; // Snappy acceleration: ~50ms 0-to-50% while protecting H-bridge MOSFETs

// ============================================================================
// Pin Definitions (Jetson / Rover Chassis Hardware)
// ============================================================================
const int PIN_FL_PWM = 23;  // Left Motor PWM  (Cytron PWM1)
const int PIN_FL_DIR = 22;  // Left Motor DIR  (Cytron DIR1)
const int PIN_FR_PWM = 21;  // Right Motor PWM (Cytron PWM2)
const int PIN_FR_DIR = 19;  // Right Motor DIR (Cytron DIR2)
const int PIN_LED    = 2;   // Onboard Status LED

// PWM Channels (ESP32 LEDC peripheral)
const int PWM_CH_LEFT  = 0;
const int PWM_CH_RIGHT = 1;
const int PWM_FREQ     = 20000; // 20 kHz ultrasonic PWM (completely silent motor drive)
const int PWM_RES_BITS = 8;     // 8-bit resolution (0 - 255)

// Control Constants
const int PWM_NEUTRAL = 1500;
const int DEAD_ZONE   = 35;    // 1465 - 1535 us deadband
const unsigned long LINK_TIMEOUT_MS = 300; // Packet traffic is an indicator, not motor authority.
const unsigned long SERVO_TIMEOUT_MS = 300; // Stale servo output must stop PWM despite other traffic.
const unsigned long ARM_HEARTBEAT_TIMEOUT_MS = 2500; // 1 Hz heartbeat plus bounded jitter.

// ============================================================================
// State Variables
// ============================================================================
unsigned long last_packet_time    = 0;
unsigned long last_arm_heartbeat_time = 0;
unsigned long last_servo_output_time = 0;
unsigned long last_hb_time        = 0;
unsigned long last_telemetry_time = 0;
unsigned long last_ramp_time      = 0;
unsigned long total_packets_received = 0;

bool is_connected    = false;
bool is_armed        = false;
bool joystick_active = false;
bool motors_active   = false;
bool have_arm_heartbeat = false;
bool have_servo_output = false;

int current_left_us  = 1500;
int current_right_us = 1500;

// Speed variables: signed -MAX_PWM_DUTY to +MAX_PWM_DUTY (positive = forward, negative = reverse)
int target_left_speed  = 0;
int target_right_speed = 0;
int actual_left_speed  = 0;
int actual_right_speed = 0;

// Dynamic progressive blink state (for joystick movement)
unsigned long dynamic_step_start = 0;
unsigned long dynamic_interval   = 100; // Starts at 100ms
bool dynamic_led_state           = false;

// ============================================================================
// Motor Output Functions
// ============================================================================
void stop_motors_immediately() {
    ledcWrite(PWM_CH_LEFT, 0);
    ledcWrite(PWM_CH_RIGHT, 0);
    digitalWrite(PIN_FL_DIR, LOW);
    digitalWrite(PIN_FR_DIR, LOW);
    actual_left_speed  = 0;
    actual_right_speed = 0;
    target_left_speed  = 0;
    target_right_speed = 0;
    motors_active      = false;
}

// Keep the two-channel admission gate and the converter on the same pulse range.
bool motor_pulse_valid(int us) {
    return us >= 900 && us <= 2100;
}

// Convert an admitted ArduPilot pulse to target signed speed (-MAX_PWM_DUTY to +MAX_PWM_DUTY)
int us_to_target_speed(int us) {
    if (!motor_pulse_valid(us)) return 0;
    int diff = us - PWM_NEUTRAL;
    if (abs(diff) <= DEAD_ZONE) return 0;

    if (diff > 0) {
        // Forward
        int duty = map(diff, DEAD_ZONE, 500, MIN_PWM_DUTY, MAX_PWM_DUTY);
        return constrain(duty, MIN_PWM_DUTY, MAX_PWM_DUTY);
    } else {
        // Reverse
        int duty = map(-diff, DEAD_ZONE, 500, MIN_PWM_DUTY, MAX_PWM_DUTY);
        return -constrain(duty, MIN_PWM_DUTY, MAX_PWM_DUTY);
    }
}

// Updates physical Cytron pins with direction protection and smooth ramping
void update_motor_hardware() {
#if !ENABLE_PHYSICAL_MOTORS
    stop_motors_immediately();
    return;
#endif

    // If disarmed, force target speeds to zero
    if (!is_armed) {
        target_left_speed  = 0;
        target_right_speed = 0;
    }

    // 1. Slew rate ramp for Left Motor
    if (actual_left_speed < target_left_speed) {
        actual_left_speed += SLEW_STEP;
        if (actual_left_speed > target_left_speed) actual_left_speed = target_left_speed;
    } else if (actual_left_speed > target_left_speed) {
        actual_left_speed -= SLEW_STEP;
        if (actual_left_speed < target_left_speed) actual_left_speed = target_left_speed;
    }

    // 2. Slew rate ramp for Right Motor
    if (actual_right_speed < target_right_speed) {
        actual_right_speed += SLEW_STEP;
        if (actual_right_speed > target_right_speed) actual_right_speed = target_right_speed;
    } else if (actual_right_speed > target_right_speed) {
        actual_right_speed -= SLEW_STEP;
        if (actual_right_speed < target_right_speed) actual_right_speed = target_right_speed;
    }

    // 3. Apply Left Motor to Hardware
    if (actual_left_speed == 0) {
        ledcWrite(PWM_CH_LEFT, 0);
    } else {
        bool forward = (actual_left_speed > 0);
        bool dir_pin_state = INVERT_LEFT_DIR ? !forward : forward;
        digitalWrite(PIN_FL_DIR, dir_pin_state ? HIGH : LOW);
        ledcWrite(PWM_CH_LEFT, abs(actual_left_speed));
    }

    // 4. Apply Right Motor to Hardware
    if (actual_right_speed == 0) {
        ledcWrite(PWM_CH_RIGHT, 0);
    } else {
        bool forward = (actual_right_speed > 0);
        bool dir_pin_state = INVERT_RIGHT_DIR ? !forward : forward;
        digitalWrite(PIN_FR_DIR, dir_pin_state ? HIGH : LOW);
        ledcWrite(PWM_CH_RIGHT, abs(actual_right_speed));
    }

    motors_active = (actual_left_speed != 0 || actual_right_speed != 0);
}

// ============================================================================
// MAVLink Communication
// ============================================================================
mavlink_message_t rx_msg;
mavlink_status_t  rx_status;

const uint8_t AUTOPILOT_SYSID = 1;
const uint8_t AUTOPILOT_COMPID = MAV_COMP_ID_AUTOPILOT1;

// Sender IDs filter unrelated components; unsigned MAVLink does not authenticate them.
bool from_expected_autopilot(const mavlink_message_t& message) {
    return message.sysid == AUTOPILOT_SYSID && message.compid == AUTOPILOT_COMPID;
}

// Unsigned subtraction keeps short freshness windows valid across millis() rollover.
bool arm_heartbeat_fresh(unsigned long now) {
    return is_armed && have_arm_heartbeat &&
           now - last_arm_heartbeat_time <= ARM_HEARTBEAT_TIMEOUT_MS;
}

bool servo_output_fresh(unsigned long now) {
    return have_servo_output && now - last_servo_output_time <= SERVO_TIMEOUT_MS;
}

bool motor_input_fresh(unsigned long now) {
    return arm_heartbeat_fresh(now) && servo_output_fresh(now);
}

void send_named_value(const char* name, int32_t val) {
    mavlink_message_t msg;
    uint8_t buf[MAVLINK_MAX_PACKET_LEN];
    mavlink_msg_named_value_int_pack(1, 200, &msg, millis(), name, val);
    uint16_t len = mavlink_msg_to_send_buffer(buf, &msg);
    Serial.write(buf, len);
}

void send_heartbeat() {
    mavlink_message_t hb_msg;
    uint8_t buf[MAVLINK_MAX_PACKET_LEN];
    // The motor bridge is a companion component; GCS source selection must stay with ArduPilot.
    mavlink_msg_heartbeat_pack(
        1, 200, &hb_msg,
        MAV_TYPE_ONBOARD_CONTROLLER,
        MAV_AUTOPILOT_INVALID,
        is_armed ? MAV_MODE_FLAG_SAFETY_ARMED : 0,
        0,
        MAV_STATE_ACTIVE
    );
    uint16_t len = mavlink_msg_to_send_buffer(buf, &hb_msg);
    Serial.write(buf, len);
}

void send_statustext(const char* text) {
    mavlink_message_t st_msg;
    uint8_t buf[MAVLINK_MAX_PACKET_LEN];
    mavlink_msg_statustext_pack(1, 200, &st_msg, MAV_SEVERITY_INFO, text, 0, 0);
    uint16_t len = mavlink_msg_to_send_buffer(buf, &st_msg);
    Serial.write(buf, len);
}

#ifndef MAV_CMD_SET_MESSAGE_INTERVAL
#define MAV_CMD_SET_MESSAGE_INTERVAL 511
#endif

void request_servo_stream() {
    mavlink_message_t msg;
    uint8_t buf[MAVLINK_MAX_PACKET_LEN];
    mavlink_msg_command_long_pack(
        1, 200, &msg,
        1, 1, // Target Sys 1, Comp 1
        MAV_CMD_SET_MESSAGE_INTERVAL,
        0, // confirmation
        MAVLINK_MSG_ID_SERVO_OUTPUT_RAW, // Message ID (36)
        20000,                           // Interval in microseconds (20ms = 50Hz ultra-low latency)
        0, 0, 0, 0, 0
    );
    uint16_t len = mavlink_msg_to_send_buffer(buf, &msg);
    Serial.write(buf, len);
}

// ============================================================================
// Setup
// ============================================================================
void setup() {
    Serial.begin(921600); // High-speed 921,600 baud (8x faster than 115200)

    // Setup Direction Pins & Status LED
    pinMode(PIN_FL_DIR, OUTPUT);
    pinMode(PIN_FR_DIR, OUTPUT);
    pinMode(PIN_LED, OUTPUT);
    digitalWrite(PIN_FL_DIR, LOW);
    digitalWrite(PIN_FR_DIR, LOW);
    digitalWrite(PIN_LED, LOW); // Start with LED OFF (disconnected)

    // Setup LEDC PWM Channels at 20 kHz ultrasonic frequency
    ledcSetup(PWM_CH_LEFT, PWM_FREQ, PWM_RES_BITS);
    ledcAttachPin(PIN_FL_PWM, PWM_CH_LEFT);
    ledcWrite(PWM_CH_LEFT, 0);

    ledcSetup(PWM_CH_RIGHT, PWM_FREQ, PWM_RES_BITS);
    ledcAttachPin(PIN_FR_PWM, PWM_CH_RIGHT);
    ledcWrite(PWM_CH_RIGHT, 0);

    delay(200);
    send_heartbeat();
    send_statustext("ESP32 Motor Bridge Active (921600 Baud, 50Hz, Cytron 20kHz)");
    request_servo_stream();
}

// ============================================================================
// Main Loop
// ============================================================================
void loop() {
    unsigned long now = millis();

    // 1. Process Incoming Serial Data from Jetson (MAVLink v1 / v2)
    while (Serial.available()) {
        uint8_t c = Serial.read();
        if (mavlink_parse_char(MAVLINK_COMM_0, c, &rx_msg, &rx_status)) {
            last_packet_time = now;
            total_packets_received++;

            // Only the configured autopilot can arm or supply actuator outputs.
            if (rx_msg.msgid == MAVLINK_MSG_ID_HEARTBEAT && from_expected_autopilot(rx_msg)) {
                mavlink_heartbeat_t hb;
                mavlink_msg_heartbeat_decode(&rx_msg, &hb);
                const bool armed = (hb.base_mode & MAV_MODE_FLAG_SAFETY_ARMED) != 0;
                const bool previously_fresh = arm_heartbeat_fresh(now);
                last_arm_heartbeat_time = now;
                have_arm_heartbeat = true;
                if (!armed || !previously_fresh) {
                    // Disarm or a new arm epoch invalidates all earlier servo targets.
                    have_servo_output = false;
                    joystick_active = false;
                    stop_motors_immediately();
                }
                is_armed = armed;
            }

            if (rx_msg.msgid == MAVLINK_MSG_ID_SERVO_OUTPUT_RAW &&
                from_expected_autopilot(rx_msg) && arm_heartbeat_fresh(now)) {
                mavlink_servo_output_raw_t servo;
                mavlink_msg_servo_output_raw_decode(&rx_msg, &servo);
                // Both assumed motor channels form one command. An unavailable
                // or corrupt field must not leave the other motor driving.
                if (!motor_pulse_valid(servo.servo1_raw) ||
                    !motor_pulse_valid(servo.servo3_raw)) {
                    have_servo_output = false;
                    current_left_us = current_right_us = PWM_NEUTRAL;
                    joystick_active = false;
                    stop_motors_immediately();
                } else {
                    last_servo_output_time = now;
                    have_servo_output = true;

                    current_left_us  = servo.servo1_raw; // Left Motor (SERVO1)
                    current_right_us = servo.servo3_raw; // Right Motor (SERVO3)

                    // Check if remote joystick is commanding movement
                    bool left_moving  = abs(current_left_us - PWM_NEUTRAL) > DEAD_ZONE;
                    bool right_moving = abs(current_right_us - PWM_NEUTRAL) > DEAD_ZONE;
                    joystick_active = left_moving || right_moving;

                    target_left_speed  = joystick_active ? us_to_target_speed(current_left_us) : 0;
                    target_right_speed = joystick_active ? us_to_target_speed(current_right_us) : 0;
                }
            }
        }
    }

    // 2. Link traffic and motor authority have independent freshness windows.
    is_connected = (total_packets_received > 0) && (now - last_packet_time <= LINK_TIMEOUT_MS);
    if (!is_connected || !motor_input_fresh(now)) {
        // Stop PWM before the normal slew update on disarm or either timeout.
        stop_motors_immediately();
        joystick_active = false;
        if (!is_connected || !arm_heartbeat_fresh(now)) {
            is_armed = false;
            have_servo_output = false;
        }
    }

    // 3. Slew only while both independent motor-authority inputs are current.
    if (now - last_ramp_time >= 10) {
        last_ramp_time = now;
        if (is_connected && motor_input_fresh(now)) {
            update_motor_hardware();
        }
    }

    // 4. Heartbeat Transmission (1 Hz) & Stream Request
    if (now - last_hb_time >= 1000) {
        last_hb_time = now;
        send_heartbeat();
        if (!motors_active) {
            request_servo_stream();
        }
    }

    // 5. Telemetry Feedback to Jetson & Mission Planner (2 Hz)
    if (now - last_telemetry_time >= 500) {
        last_telemetry_time = now;
        send_named_value("L_DUTY", abs(actual_left_speed));
        send_named_value("R_DUTY", abs(actual_right_speed));
        send_named_value("L_DIR", actual_left_speed >= 0 ? 1 : 0);
        send_named_value("R_DIR", actual_right_speed >= 0 ? 1 : 0);
        send_named_value("ARMED", is_armed ? 1 : 0);
        send_named_value("JOY_ACT", joystick_active ? 1 : 0);
        send_named_value("RX_PKTS", (int32_t)(total_packets_received & 0x7FFFFFFF));
    }

    // ========================================================================
    // 6. LED Status Logic (Pin 2) - Exactly as verified
    // ========================================================================
    // 1) Disconnected: No blinking (LED stays OFF)
    if (!is_connected) {
        digitalWrite(PIN_LED, LOW);
        dynamic_interval = 100;
        dynamic_led_state = false;
        dynamic_step_start = 0;
    }
    // 4) Joystick active (Linear or CW/CCW): Progressive blink (100ms -> 500ms)
    else if (joystick_active) {
        if (dynamic_step_start == 0) {
            dynamic_step_start = now;
            dynamic_led_state = true;
        } else if (now - dynamic_step_start >= dynamic_interval) {
            dynamic_step_start = now;
            dynamic_led_state = !dynamic_led_state;

            // When flash completes (ON -> OFF), increase time by 50ms
            if (!dynamic_led_state) {
                dynamic_interval += 50;
                if (dynamic_interval > 500) {
                    dynamic_interval = 100; // Loop back to lowest interval
                }
            }
        }
        digitalWrite(PIN_LED, dynamic_led_state ? HIGH : LOW);
    }
    // 3) Armed (neutral): 1 blink in 2 seconds (0.5 Hz)
    else if (is_armed) {
        dynamic_interval = 100;
        dynamic_led_state = false;
        dynamic_step_start = 0;

        unsigned long phase = now % 2000;
        digitalWrite(PIN_LED, phase < 150 ? HIGH : LOW);
    }
    // 2) Connected (disarmed, neutral): 1 blink in 1 second (1 Hz)
    else {
        dynamic_interval = 100;
        dynamic_led_state = false;
        dynamic_step_start = 0;

        unsigned long phase = now % 1000;
        digitalWrite(PIN_LED, phase < 150 ? HIGH : LOW);
    }
}
