"""Exercise the copied bridge methods with fake MAVLink and no ROS 2 import or socket."""

import ast
from pathlib import Path
from types import SimpleNamespace
import unittest

SOURCE = Path(__file__).parents[1] / "ardupilot_rover_bridge" / "ardupilot_bridge_node.py"
METHODS = {
    "_is_expected_rover_heartbeat",
    "_wait_for_expected_rover_heartbeat",
    "_connect_mavlink",
    "_mavlink_worker",
    "_handle_heartbeat",
}


class Message:
    def __init__(self, system=1, component=1, autopilot=3, vehicle_type=10,
                 armed=False, mode=4):
        self.system = system
        self.component = component
        self.autopilot = autopilot
        self.type = vehicle_type
        self.base_mode = 128 if armed else 0
        self.custom_mode = mode

    def get_type(self):
        return "HEARTBEAT"

    def get_srcSystem(self):
        return self.system

    def get_srcComponent(self):
        return self.component


class Clock:
    def __init__(self):
        self.now = 0.0
        self.bridge = None
        self.stop_on_sleep = False
        self.sleeps = []

    def monotonic(self):
        return self.now

    def sleep(self, seconds):
        self.sleeps.append(seconds)
        self.now += seconds
        if self.stop_on_sleep:
            self.bridge.running = False


class Connection:
    def __init__(self, messages, clock):
        self.messages = list(messages)
        self.clock = clock
        self.calls = []
        self.closed = False

    def recv_match(self, **kwargs):
        self.calls.append(kwargs)
        if self.messages:
            self.clock.now += 0.05
            return self.messages.pop(0)
        self.clock.now += kwargs.get("timeout") or 0
        return None

    def wait_heartbeat(self, **kwargs):
        self.calls.append({"wait_heartbeat": kwargs})
        return self.messages.pop(0) if self.messages else None

    def close(self):
        self.closed = True


class Logger:
    def info(self, _message):
        pass

    def warn(self, _message):
        pass

    def error(self, _message):
        pass


def make_bridge(messages, *, worker_iterations=None, stop_on_sleep=False):
    # Compile only the real methods under test. Importing the full ROS 2 module
    # would require unavailable Jetson packages and could start its I/O thread.
    tree = ast.parse(SOURCE.read_text(encoding="utf-8"), filename=str(SOURCE))
    source_class = next(node for node in tree.body if isinstance(node, ast.ClassDef)
                        and node.name == "ArduPilotRoverBridge")
    selected = [node for node in source_class.body if isinstance(node, ast.FunctionDef)
                and node.name in METHODS]
    test_class = ast.ClassDef(name="BridgeUnderTest", bases=[], keywords=[],
                              body=selected, decorator_list=[])
    module = ast.fix_missing_locations(ast.Module(body=[test_class], type_ignores=[]))

    clock = Clock()
    clock.stop_on_sleep = stop_on_sleep
    connection = Connection(messages, clock)
    ok_calls = [0]

    def ok():
        ok_calls[0] += 1
        return worker_iterations is None or ok_calls[0] <= worker_iterations

    mavlink = SimpleNamespace(MAV_AUTOPILOT_ARDUPILOTMEGA=3,
                              MAV_TYPE_GROUND_ROVER=10,
                              MAV_MODE_FLAG_SAFETY_ARMED=128)
    mavutil = SimpleNamespace(mavlink=mavlink,
                              mavlink_connection=lambda *_args, **_kwargs: connection)
    namespace = {"time": clock, "rclpy": SimpleNamespace(ok=ok), "mavutil": mavutil}
    exec(compile(module, str(SOURCE), "exec"), namespace)
    bridge = namespace["BridgeUnderTest"]()
    clock.bridge = bridge
    bridge.conn_str = "fake:offline"
    bridge.baudrate = 115200
    bridge.target_system = 1
    bridge.target_component = 1
    bridge.running = True
    bridge.connected = False
    bridge.mav = None
    bridge.current_mode = "HOLD"
    bridge.is_armed = False
    bridge.rover_modes = {4: "HOLD", 10: "AUTO"}
    bridge.get_logger = lambda: Logger()
    bridge.stream_requests = 0
    bridge._request_data_streams = lambda: setattr(
        bridge, "stream_requests", bridge.stream_requests + 1)
    return bridge, connection, clock


class HeartbeatSelectorTest(unittest.TestCase):
    def test_esp32_first_then_rover_selects_configured_autopilot(self):
        bridge, connection, _clock = make_bridge([
            Message(component=200, autopilot=0),  # currently flashed ESP32
            Message(component=200, autopilot=8, vehicle_type=18),  # staged ESP32
            Message(component=1, autopilot=3, vehicle_type=10),
        ])
        self.assertTrue(bridge._connect_mavlink())
        self.assertTrue(bridge.connected)
        self.assertEqual((bridge.target_system, bridge.target_component), (1, 1))
        self.assertEqual(bridge.stream_requests, 1)
        self.assertEqual(len(connection.calls), 3)
        self.assertTrue(all(call.get("type") == "HEARTBEAT" for call in connection.calls))

    def test_wrong_system_component_autopilot_and_type_fail_closed(self):
        bridge, connection, _clock = make_bridge([
            Message(system=2), Message(component=200),
            Message(autopilot=0), Message(vehicle_type=18),
            Message(),
        ])
        self.assertTrue(bridge._connect_mavlink())
        self.assertEqual(len(connection.calls), 5)
        self.assertEqual((bridge.target_system, bridge.target_component), (1, 1))

    def test_configured_nondefault_system_is_respected(self):
        bridge, connection, _clock = make_bridge([
            Message(system=1), Message(system=42),
        ])
        bridge.target_system = 42
        self.assertTrue(bridge._connect_mavlink())
        self.assertEqual((bridge.target_system, bridge.target_component), (42, 1))
        self.assertEqual(len(connection.calls), 2)

    def test_no_matching_heartbeat_times_out_without_target_change(self):
        bridge, connection, clock = make_bridge(
            [Message(component=200, autopilot=0)], stop_on_sleep=True)
        self.assertFalse(bridge._connect_mavlink())
        self.assertFalse(bridge.connected)
        self.assertEqual((bridge.target_system, bridge.target_component), (1, 1))
        self.assertEqual(bridge.stream_requests, 0)
        self.assertTrue(connection.closed)
        self.assertLessEqual(clock.now, 7.1)  # five-second selection plus two-second retry pause

    def test_foreign_heartbeat_flood_cannot_extend_discovery_deadline(self):
        bridge, connection, clock = make_bridge(
            [Message(component=200, autopilot=0) for _ in range(200)],
            stop_on_sleep=True)
        self.assertFalse(bridge._connect_mavlink())
        self.assertLess(len(connection.calls), 200)
        self.assertLessEqual(clock.now, 7.1)
        self.assertTrue(connection.closed)
        self.assertEqual(bridge.stream_requests, 0)

    def test_later_esp32_heartbeat_cannot_change_arm_or_mode(self):
        bridge, connection, _clock = make_bridge(
            [Message(component=200, autopilot=0, armed=True, mode=10)],
            worker_iterations=1)
        bridge.connected = True
        bridge.mav = connection
        bridge._mavlink_worker()
        self.assertFalse(bridge.is_armed)
        self.assertEqual(bridge.current_mode, "HOLD")

    def test_later_selected_rover_heartbeat_updates_arm_and_mode(self):
        bridge, connection, _clock = make_bridge(
            [Message(armed=True, mode=10)], worker_iterations=1)
        bridge.connected = True
        bridge.mav = connection
        bridge._mavlink_worker()
        self.assertTrue(bridge.is_armed)
        self.assertEqual(bridge.current_mode, "AUTO")


if __name__ == "__main__":
    unittest.main()
