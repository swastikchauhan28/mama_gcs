#pragma once
#include <cstdint>

constexpr int MAVLINK_MAX_PACKET_LEN = 280;
constexpr uint8_t MAVLINK_COMM_0 = 0;
constexpr uint32_t MAVLINK_MSG_ID_HEARTBEAT = 0;
constexpr uint32_t MAVLINK_MSG_ID_SERVO_OUTPUT_RAW = 36;
constexpr int MAV_COMP_ID_AUTOPILOT1 = 1;
constexpr int MAV_TYPE_ONBOARD_CONTROLLER = 18;
constexpr int MAV_TYPE_GROUND_ROVER = 10;
constexpr int MAV_AUTOPILOT_INVALID = 8;
constexpr int MAV_AUTOPILOT_GENERIC = 0;
constexpr int MAV_MODE_FLAG_SAFETY_ARMED = 128;
constexpr int MAV_STATE_ACTIVE = 4;
constexpr int MAV_SEVERITY_INFO = 6;

struct mavlink_message_t {
    uint32_t msgid = 0;
    uint8_t sysid = 0;
    uint8_t compid = 0;
    uint8_t base_mode = 0;
    uint16_t servo1_raw = 1500;
    uint16_t servo3_raw = 1500;
};
struct mavlink_status_t {};
struct mavlink_heartbeat_t { uint8_t base_mode = 0; };
struct mavlink_servo_output_raw_t {
    uint16_t servo1_raw = 1500;
    uint16_t servo3_raw = 1500;
};
bool mavlink_parse_char(uint8_t channel, uint8_t byte, mavlink_message_t* message, mavlink_status_t* status);
inline void mavlink_msg_heartbeat_decode(const mavlink_message_t* message, mavlink_heartbeat_t* decoded) {
    decoded->base_mode = message->base_mode;
}
inline void mavlink_msg_servo_output_raw_decode(const mavlink_message_t* message, mavlink_servo_output_raw_t* decoded) {
    decoded->servo1_raw = message->servo1_raw;
    decoded->servo3_raw = message->servo3_raw;
}
template <typename... Args>
void mavlink_msg_named_value_int_pack(uint8_t, uint8_t, mavlink_message_t*, Args...) {}
struct FakeHeartbeatPack {
    uint8_t system_id = 0;
    uint8_t component_id = 0;
    uint8_t type = 0;
    uint8_t autopilot = 0;
    uint8_t base_mode = 0;
    bool called = false;
};
static FakeHeartbeatPack fake_heartbeat_pack;
inline void mavlink_msg_heartbeat_pack(uint8_t system_id, uint8_t component_id, mavlink_message_t*,
                                       uint8_t type, uint8_t autopilot, uint8_t base_mode,
                                       uint32_t, uint8_t) {
    fake_heartbeat_pack.system_id = system_id;
    fake_heartbeat_pack.component_id = component_id;
    fake_heartbeat_pack.type = type;
    fake_heartbeat_pack.autopilot = autopilot;
    fake_heartbeat_pack.base_mode = base_mode;
    fake_heartbeat_pack.called = true;
}
template <typename... Args>
void mavlink_msg_statustext_pack(uint8_t, uint8_t, mavlink_message_t*, Args...) {}
template <typename... Args>
void mavlink_msg_command_long_pack(uint8_t, uint8_t, mavlink_message_t*, Args...) {}
inline uint16_t mavlink_msg_to_send_buffer(uint8_t* buffer, const mavlink_message_t*) {
    buffer[0] = 0;
    return 1;
}
