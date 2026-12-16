# Jetson ArduPilot bridge: source-only candidate

This directory holds a repository copy of the owner-supplied
`ardupilot_rover_bridge/ardupilot_bridge_node.py` from Downloads (SHA-256
`98fe45674911073fa50bbe191c535563e24c167fb4e81f3ad682ce65db8b4b50`).
The supplied folder has no ROS 2 package manifest, launch file or tests, and the
running Jetson source and route have not been verified. The original file and
Jetson were not changed.

The candidate changes only discovery and handling of HEARTBEAT messages. It
requires the configured system/component plus ArduPilot Rover heartbeat fields,
uses one five-second deadline across rejected messages, and leaves the bridge
disconnected if no match arrives. It closes that candidate connection and
retries after two seconds. A later foreign heartbeat cannot update the bridge's
arm/mode state. Other message types and the supplied source's command callbacks
remain as supplied; this is not a complete source-authentication or motor-control
review. MAVLink sender IDs and fields can be spoofed.

Run the offline synthetic tests without ROS 2, PyMAVLink or hardware:

```powershell
python -B -m unittest discover -s jetson/tests -p test_heartbeat_selector.py -v
```

The test extracts only the real bridge methods under test from the source AST
and supplies fake connection, messages, time and ROS state. It never imports the
full bridge, opens the configured endpoint, calls its command callbacks or
starts a thread. Syntax compilation and these tests do not establish the real
ROS 2/PyMAVLink package compatibility, live route, source identity, or safe
vehicle operation. See [Phase 295](../docs/phase-295-report.md).
