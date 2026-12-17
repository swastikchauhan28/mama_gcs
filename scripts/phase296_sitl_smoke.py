"""Local-only Rover SITL mode smoke test. Requires SITL instance 37 on TCP 6130.

This independent PyMAVLink check does not run Mama GCS's test-only controller,
arm the simulated rover, or connect to a phone, radio, Jetson, or real rover.
"""

import time

from pymavlink import mavutil


def wait_for(connection, message_type, predicate, seconds=8):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        message = connection.recv_match(type=message_type, blocking=True, timeout=0.5)
        if message is not None and predicate(message):
            return message
    raise TimeoutError(f"SITL did not provide {message_type} confirmation")


def set_mode(connection, mode):
    connection.mav.command_long_send(1, 1, mavutil.mavlink.MAV_CMD_DO_SET_MODE, 0,
                                     1, mode, 0, 0, 0, 0, 0)
    acknowledgement = wait_for(
        connection, "COMMAND_ACK",
        lambda message: message.get_srcSystem() == 1 and message.get_srcComponent() == 1
        and message.command == mavutil.mavlink.MAV_CMD_DO_SET_MODE,
    )
    if acknowledgement.result != mavutil.mavlink.MAV_RESULT_ACCEPTED:
        raise AssertionError(f"SITL mode request rejected: {acknowledgement.result}")
    wait_for(connection, "HEARTBEAT", lambda message: message.get_srcSystem() == 1
             and message.get_srcComponent() == 1 and message.custom_mode == mode)
    print(f"SITL confirmed mode {mode}")


def main():
    connection = mavutil.mavlink_connection(
        "tcp:127.0.0.1:6130", source_system=255, source_component=190,
        autoreconnect=False,
    )
    try:
        heartbeat = wait_for(connection, "HEARTBEAT", lambda message:
                             message.get_srcSystem() == 1 and message.get_srcComponent() == 1)
        if heartbeat.type != mavutil.mavlink.MAV_TYPE_GROUND_ROVER or \
                heartbeat.autopilot != mavutil.mavlink.MAV_AUTOPILOT_ARDUPILOTMEGA:
            raise AssertionError("Loopback peer is not an ArduPilot ground rover")
        set_mode(connection, 4)   # Rover HOLD
        set_mode(connection, 15)  # Rover GUIDED
        set_mode(connection, 4)   # Return to HOLD before closing
    finally:
        connection.close()


if __name__ == "__main__":
    main()
