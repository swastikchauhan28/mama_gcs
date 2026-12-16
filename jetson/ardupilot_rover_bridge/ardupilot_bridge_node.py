#!/usr/bin/env python3
"""
ardupilot_bridge_node.py - High-Performance ROS 2 Bridge for ArduPilot Rover
Connects ArduPilot Rover (Linux native or hardware) via MAVLink (UDP/TCP/Serial)
and bridges telemetry, GPS, IMU, Odometry, TF, Battery, and /cmd_vel control.
"""

import math
import sys
import threading
import time

import rclpy
from rclpy.node import Node
from rclpy.qos import QoSProfile, ReliabilityPolicy, HistoryPolicy, DurabilityPolicy

from geometry_msgs.msg import Twist, TransformStamped
from sensor_msgs.msg import NavSatFix, NavSatStatus, Imu, BatteryState
from nav_msgs.msg import Odometry
from std_msgs.msg import String
from std_srvs.srv import SetBool, Trigger
from tf2_ros import TransformBroadcaster

try:
    from pymavlink import mavutil
except ImportError:
    print("Error: pymavlink is not installed. Please run: pip install pymavlink", file=sys.stderr)
    sys.exit(1)


def quaternion_from_euler(roll: float, pitch: float, yaw: float):
    cy = math.cos(yaw * 0.5)
    sy = math.sin(yaw * 0.5)
    cp = math.cos(pitch * 0.5)
    sp = math.sin(pitch * 0.5)
    cr = math.cos(roll * 0.5)
    sr = math.sin(roll * 0.5)

    q = [0.0, 0.0, 0.0, 1.0]
    q[0] = sr * cp * cy - cr * sp * sy  # x
    q[1] = cr * sp * cy + sr * cp * sy  # y
    q[2] = cr * cp * sy - sr * sp * cy  # z
    q[3] = cr * cp * cy + sr * sp * sy  # w
    return q


class ArduPilotRoverBridge(Node):
    def __init__(self):
        super().__init__('ardupilot_bridge_node')

        # Parameters
        self.declare_parameter('connection_string', 'udp:127.0.0.1:14550')
        self.declare_parameter('baudrate', 115200)
        self.declare_parameter('target_system', 1)
        self.declare_parameter('target_component', 1)
        self.declare_parameter('loop_rate_hz', 50.0)
        self.declare_parameter('publish_tf', True)
        self.declare_parameter('odom_frame', 'odom')
        self.declare_parameter('base_frame', 'base_link')
        self.declare_parameter('max_linear_speed', 2.0)   # m/s
        self.declare_parameter('max_angular_speed', 1.5)  # rad/s

        self.conn_str = self.get_parameter('connection_string').value
        self.baudrate = self.get_parameter('baudrate').value
        self.target_system = self.get_parameter('target_system').value
        self.target_component = self.get_parameter('target_component').value
        self.loop_rate = self.get_parameter('loop_rate_hz').value
        self.publish_tf = self.get_parameter('publish_tf').value
        self.odom_frame = self.get_parameter('odom_frame').value
        self.base_frame = self.get_parameter('base_frame').value
        self.max_lin = self.get_parameter('max_linear_speed').value
        self.max_ang = self.get_parameter('max_angular_speed').value

        # QoS
        sensor_qos = QoSProfile(
            reliability=ReliabilityPolicy.BEST_EFFORT,
            history=HistoryPolicy.KEEP_LAST,
            depth=10,
        )
        reliable_qos = QoSProfile(
            reliability=ReliabilityPolicy.RELIABLE,
            history=HistoryPolicy.KEEP_LAST,
            depth=10,
        )

        # Publishers
        self.gps_pub = self.create_publisher(NavSatFix, '/ardupilot/gps/fix', sensor_qos)
        self.imu_pub = self.create_publisher(Imu, '/ardupilot/imu/data', sensor_qos)
        self.odom_pub = self.create_publisher(Odometry, '/ardupilot/odom', reliable_qos)
        self.battery_pub = self.create_publisher(BatteryState, '/ardupilot/battery', sensor_qos)
        self.status_pub = self.create_publisher(String, '/ardupilot/status', reliable_qos)
        self.motor_cmd_pub = self.create_publisher(Twist, '/ardupilot/motor_cmd_vel', reliable_qos)

        self.tf_broadcaster = TransformBroadcaster(self)

        # Subscriptions
        self.cmd_vel_sub = self.create_subscription(Twist, '/cmd_vel', self.cmd_vel_callback, reliable_qos)
        self.ext_gps_sub = self.create_subscription(NavSatFix, '/external_gps/fix', self.ext_gps_callback, sensor_qos)
        self.ext_imu_sub = self.create_subscription(Imu, '/imu/data', self.ext_imu_callback, sensor_qos)
        self.mode_sub = self.create_subscription(String, '/ardupilot/set_mode', self.set_mode_callback, reliable_qos)

        # Services
        self.arm_srv = self.create_service(SetBool, '/ardupilot/arm', self.arm_service_callback)
        self.disarm_srv = self.create_service(Trigger, '/ardupilot/disarm', self.disarm_service_callback)

        # State tracking
        self.mav = None
        self.connected = False
        self.current_mode = "UNKNOWN"
        self.is_armed = False
        self.last_roll = 0.0
        self.last_pitch = 0.0
        self.last_yaw = 0.0
        self.last_lat = 0.0
        self.last_lon = 0.0
        self.last_alt = 0.0
        self.last_vx = 0.0
        self.last_vy = 0.0
        self.last_vz = 0.0
        self.pos_x = 0.0
        self.pos_y = 0.0
        self.pos_z = 0.0

        # Rover mode mapping
        self.rover_modes = {
            0: "MANUAL",
            1: "ACRO",
            3: "STEERING",
            4: "HOLD",
            5: "LOITER",
            10: "AUTO",
            11: "RTL",
            12: "SMART_RTL",
            15: "GUIDED",
            16: "INITIALISING"
        }

        # Start MAVLink connection thread
        self.running = True
        self.mav_thread = threading.Thread(target=self._mavlink_worker, daemon=True)
        self.mav_thread.start()

        # Regular status publication timer (1 Hz)
        self.create_timer(1.0, self.status_timer_callback)

        self.get_logger().info(f"🚀 ArduPilot Rover Bridge initialized. Target endpoint: {self.conn_str}")

    def _is_expected_rover_heartbeat(self, msg):
        # MAVLink IDs and fields are claims, not authentication. Require the configured
        # target and ArduPilot Rover identity before treating a heartbeat as the rover.
        return (
            msg is not None
            and msg.get_type() == 'HEARTBEAT'
            and msg.get_srcSystem() == self.target_system
            and msg.get_srcComponent() == self.target_component
            and msg.autopilot == mavutil.mavlink.MAV_AUTOPILOT_ARDUPILOTMEGA
            and msg.type == mavutil.mavlink.MAV_TYPE_GROUND_ROVER
        )

    def _wait_for_expected_rover_heartbeat(self, timeout):
        # Use one deadline across all rejected heartbeats; busy foreign traffic must
        # never extend the discovery window indefinitely.
        deadline = time.monotonic() + timeout
        while self.running and rclpy.ok():
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                return None
            msg = self.mav.recv_match(type='HEARTBEAT', blocking=True, timeout=remaining)
            if msg is None:
                return None
            if self._is_expected_rover_heartbeat(msg):
                return msg
        return None

    def _connect_mavlink(self):
        while self.running and rclpy.ok():
            try:
                self.get_logger().info(f"Connecting to MAVLink endpoint at {self.conn_str}...")
                self.mav = mavutil.mavlink_connection(
                    self.conn_str,
                    baud=self.baudrate,
                    autoreconnect=True,
                    source_system=254,
                    source_component=1
                )
                self.get_logger().info("Waiting for ArduPilot heartbeat...")
                msg = self._wait_for_expected_rover_heartbeat(timeout=5.0)
                if msg:
                    self.connected = True
                    self.get_logger().info(f" Connected to ArduPilot! (System ID: {self.target_system}, Component: {self.target_component})")
                    self._request_data_streams()
                    return True
                self.get_logger().warn("No configured ArduPilot Rover heartbeat within 5 seconds; retrying")
                self.mav.close()
                self.mav = None
                if self.running and rclpy.ok():
                    time.sleep(2.0)
            except Exception as e:
                self.get_logger().warn(f"MAVLink connection attempt failed: {e}. Retrying in 2 seconds...")
                time.sleep(2.0)
        return False

    def _request_data_streams(self):
        """Request higher stream rates from ArduPilot for smooth ROS 2 telemetry"""
        if not self.mav:
            return
        try:
            # Request data streams: 50Hz for position/attitude, 10Hz for sensors
            self.mav.mav.request_data_stream_send(
                self.target_system,
                self.target_component,
                mavutil.mavlink.MAV_DATA_STREAM_ALL,
                int(self.loop_rate),
                1
            )
        except Exception as e:
            self.get_logger().warn(f"Failed to request data streams: {e}")

    def _mavlink_worker(self):
        while self.running and rclpy.ok():
            if not self.connected:
                if not self._connect_mavlink():
                    continue

            try:
                msg = self.mav.recv_match(blocking=True, timeout=0.1)
                if not msg:
                    continue

                msg_type = msg.get_type()

                if msg_type == 'HEARTBEAT':
                    if self._is_expected_rover_heartbeat(msg):
                        self._handle_heartbeat(msg)
                elif msg_type == 'GLOBAL_POSITION_INT':
                    self._handle_global_pos(msg)
                elif msg_type == 'ATTITUDE':
                    self._handle_attitude(msg)
                elif msg_type == 'LOCAL_POSITION_NED':
                    self._handle_local_pos(msg)
                elif msg_type == 'SYS_STATUS':
                    self._handle_sys_status(msg)
                elif msg_type == 'SERVO_OUTPUT_RAW':
                    self._handle_servo_output(msg)

            except Exception as e:
                self.get_logger().error(f"Error in MAVLink receive loop: {e}")
                time.sleep(0.05)

    def _handle_heartbeat(self, msg):
        self.is_armed = bool(msg.base_mode & mavutil.mavlink.MAV_MODE_FLAG_SAFETY_ARMED)
        custom_mode = msg.custom_mode
        self.current_mode = self.rover_modes.get(custom_mode, f"MODE_{custom_mode}")

    def _handle_global_pos(self, msg):
        now = self.get_clock().now().to_msg()
        self.last_lat = msg.lat / 1e7
        self.last_lon = msg.lon / 1e7
        self.last_alt = msg.alt / 1000.0  # mm to m
        self.last_vx = msg.vx / 100.0     # cm/s to m/s
        self.last_vy = msg.vy / 100.0
        self.last_vz = msg.vz / 100.0

        fix = NavSatFix()
        fix.header.stamp = now
        fix.header.frame_id = 'gps_link'
        fix.status.status = NavSatStatus.STATUS_FIX
        fix.status.service = NavSatStatus.SERVICE_GPS
        fix.latitude = self.last_lat
        fix.longitude = self.last_lon
        fix.altitude = self.last_alt
        # Standard default covariance
        fix.position_covariance[0] = 1.0
        fix.position_covariance[4] = 1.0
        fix.position_covariance[8] = 2.0
        fix.position_covariance_type = NavSatFix.COVARIANCE_TYPE_DIAGONAL_KNOWN
        self.gps_pub.publish(fix)

    def _handle_attitude(self, msg):
        now = self.get_clock().now().to_msg()
        self.last_roll = msg.roll
        self.last_pitch = msg.pitch
        self.last_yaw = msg.yaw

        q = quaternion_from_euler(msg.roll, msg.pitch, msg.yaw)

        imu = Imu()
        imu.header.stamp = now
        imu.header.frame_id = 'imu_link'
        imu.orientation.x = q[0]
        imu.orientation.y = q[1]
        imu.orientation.z = q[2]
        imu.orientation.w = q[3]
        imu.angular_velocity.x = msg.rollspeed
        imu.angular_velocity.y = msg.pitchspeed
        imu.angular_velocity.z = msg.yawspeed
        imu.orientation_covariance[0] = 0.01
        imu.orientation_covariance[4] = 0.01
        imu.orientation_covariance[8] = 0.01
        self.imu_pub.publish(imu)

    def _handle_local_pos(self, msg):
        now = self.get_clock().now().to_msg()
        # NED -> ENU conversion for ROS:
        # ROS X = NED Y (East)
        # ROS Y = NED X (North)
        # ROS Z = -NED Z (Up)
        x_enu = msg.y
        y_enu = msg.x
        z_enu = -msg.z
        vx_enu = msg.vy
        vy_enu = msg.vx
        vz_enu = -msg.vz

        self.pos_x = x_enu
        self.pos_y = y_enu
        self.pos_z = z_enu

        q = quaternion_from_euler(self.last_roll, -self.last_pitch, (-self.last_yaw + math.pi/2.0))

        odom = Odometry()
        odom.header.stamp = now
        odom.header.frame_id = self.odom_frame
        odom.child_frame_id = self.base_frame
        odom.pose.pose.position.x = x_enu
        odom.pose.pose.position.y = y_enu
        odom.pose.pose.position.z = z_enu
        odom.pose.pose.orientation.x = q[0]
        odom.pose.pose.orientation.y = q[1]
        odom.pose.pose.orientation.z = q[2]
        odom.pose.pose.orientation.w = q[3]

        odom.twist.twist.linear.x = vx_enu
        odom.twist.twist.linear.y = vy_enu
        odom.twist.twist.linear.z = vz_enu
        odom.twist.twist.angular.z = -self.last_yaw
        self.odom_pub.publish(odom)

        if self.publish_tf:
            t = TransformStamped()
            t.header.stamp = now
            t.header.frame_id = self.odom_frame
            t.child_frame_id = self.base_frame
            t.transform.translation.x = x_enu
            t.transform.translation.y = y_enu
            t.transform.translation.z = z_enu
            t.transform.rotation.x = q[0]
            t.transform.rotation.y = q[1]
            t.transform.rotation.z = q[2]
            t.transform.rotation.w = q[3]
            self.tf_broadcaster.sendTransform(t)

    def _handle_sys_status(self, msg):
        now = self.get_clock().now().to_msg()
        b = BatteryState()
        b.header.stamp = now
        b.voltage = msg.voltage_battery / 1000.0  # mV to V
        b.current = msg.current_battery / 100.0   # cA to A
        b.percentage = float(msg.battery_remaining) / 100.0 if msg.battery_remaining != -1 else 0.0
        self.battery_pub.publish(b)

    def _handle_servo_output(self, msg):
        """Translates ArduPilot servo output channels to motor twist for ESP32 actuation"""
        # Channel 1: Steering (1000=full left, 1500=center, 2000=full right)
        # Channel 3: Throttle (1000=full reverse, 1500=neutral, 2000=full forward)
        pwm_steer = getattr(msg, 'servo1_raw', 1500)
        pwm_throttle = getattr(msg, 'servo3_raw', 1500)

        # Normalize to -1.0 .. 1.0
        norm_steer = (pwm_steer - 1500) / 500.0
        norm_throttle = (pwm_throttle - 1500) / 500.0

        # Cap
        norm_steer = max(-1.0, min(1.0, norm_steer))
        norm_throttle = max(-1.0, min(1.0, norm_throttle))

        twist = Twist()
        twist.linear.x = norm_throttle * self.max_lin
        twist.angular.z = -norm_steer * self.max_ang
        self.motor_cmd_pub.publish(twist)

    def cmd_vel_callback(self, msg: Twist):
        """Receives velocity commands from Nav2/Teleop and sends to ArduPilot"""
        if not self.connected or not self.mav:
            return

        vx = float(msg.linear.x)
        yaw_rate = float(msg.angular.z)

        # In GUIDED mode: send SET_POSITION_TARGET_LOCAL_NED velocity setpoint
        if self.current_mode == "GUIDED":
            # Type mask: ignore position, ignore accel, use velocity & yaw rate
            # Bits: 0b0000010111000111 (binary) -> ignore pos, accel, force
            type_mask = 0b010111000111
            try:
                self.mav.mav.set_position_target_local_ned_send(
                    0,  # boot time ms
                    self.target_system,
                    self.target_component,
                    mavutil.mavlink.MAV_FRAME_BODY_NED,
                    type_mask,
                    0.0, 0.0, 0.0,    # pos x, y, z (ignored)
                    vx, 0.0, 0.0,      # vx, vy, vz (m/s) in body frame
                    0.0, 0.0, 0.0,    # afx, afy, afz (ignored)
                    0.0, yaw_rate      # yaw, yaw_rate (rad/s)
                )
            except Exception as e:
                self.get_logger().error(f"Failed to send GUIDED velocity command: {e}")
        else:
            # In MANUAL / STEERING mode: send MANUAL_CONTROL (-1000 to 1000)
            throttle_norm = int(max(-1000, min(1000, (vx / self.max_lin) * 1000)))
            steer_norm = int(max(-1000, min(1000, (-yaw_rate / self.max_ang) * 1000)))
            try:
                self.mav.mav.manual_control_send(
                    self.target_system,
                    throttle_norm,  # x (pitch/forward)
                    0,              # y (roll)
                    0,              # z (throttle/vertical)
                    steer_norm,     # r (yaw)
                    0               # buttons
                )
            except Exception as e:
                self.get_logger().error(f"Failed to send MANUAL_CONTROL command: {e}")

    def ext_gps_callback(self, msg: NavSatFix):
        """Injects ROS GPS into ArduPilot via MAVLink GPS_INPUT if needed"""
        if not self.connected or not self.mav:
            return
        try:
            time_us = int(time.time() * 1e6)
            self.mav.mav.gps_input_send(
                time_us,
                0,     # gps_id
                0,     # flags
                0,     # time_week_ms
                0,     # time_week
                3,     # fix_type (3 = 3D fix)
                int(msg.latitude * 1e7),
                int(msg.longitude * 1e7),
                float(msg.altitude),
                1.0,   # hdop
                1.0,   # vdop
                0.0,   # vn
                0.0,   # ve
                0.0,   # vd
                0.1,   # speed_accuracy
                0.1,   # horiz_accuracy
                0.1,   # vert_accuracy
                10,    # satellites_visible
                0      # yaw
            )
        except Exception as e:
            self.get_logger().debug(f"Failed to send GPS_INPUT: {e}")

    def ext_imu_callback(self, msg: Imu):
        """Injects processed BNO055 IMU attitude & odometry into ArduPilot MAVLink"""
        if not self.connected or not self.mav:
            return
        try:
            q = msg.orientation
            # Calculate Euler angles
            sinr_cosp = 2.0 * (q.w * q.x + q.y * q.z)
            cosr_cosp = 1.0 - 2.0 * (q.x * q.x + q.y * q.y)
            roll = math.atan2(sinr_cosp, cosr_cosp)

            sinp = 2.0 * (q.w * q.y - q.z * q.x)
            pitch = math.copysign(math.pi / 2.0, sinp) if abs(sinp) >= 1.0 else math.asin(sinp)

            siny_cosp = 2.0 * (q.w * q.z + q.x * q.y)
            cosy_cosp = 1.0 - 2.0 * (q.y * q.y + q.z * q.z)
            yaw = math.atan2(siny_cosp, cosy_cosp)

            # Convert ROS FLU to ArduPilot FRD
            roll_frd = roll
            pitch_frd = -pitch
            yaw_frd = -yaw
            gx_frd = msg.angular_velocity.x
            gy_frd = -msg.angular_velocity.y
            gz_frd = -msg.angular_velocity.z

            boot_ms = int(time.monotonic() * 1000)
            self.mav.mav.attitude_send(boot_ms, roll_frd, pitch_frd, yaw_frd, gx_frd, gy_frd, gz_frd)

            time_us = int(time.time() * 1e6)
            self.mav.mav.odometry_send(
                time_us,
                mavutil.mavlink.MAV_FRAME_BODY_FRD,
                mavutil.mavlink.MAV_FRAME_BODY_FRD,
                0.0, 0.0, 0.0,
                [q.w, q.x, -q.y, -q.z],
                0.0, 0.0, 0.0,
                gx_frd, gy_frd, gz_frd,
                [0.0]*21, [0.0]*21, 0,
                mavutil.mavlink.MAV_ESTIMATOR_TYPE_VISION
            )
        except Exception as e:
            self.get_logger().debug(f"ext_imu_callback error: {e}")

    def set_mode_callback(self, msg: String):
        target_mode = msg.data.strip().upper()
        self.set_mode(target_mode)

    def set_mode(self, mode_name: str) -> bool:
        if not self.connected or not self.mav:
            self.get_logger().warn("Cannot set mode: ArduPilot not connected.")
            return False

        mode_id = None
        for mid, name in self.rover_modes.items():
            if name == mode_name:
                mode_id = mid
                break

        if mode_id is None:
            self.get_logger().error(f"Unknown mode '{mode_name}'. Valid modes: {list(self.rover_modes.values())}")
            return False

        self.get_logger().info(f"Setting ArduPilot Rover mode to '{mode_name}' (ID: {mode_id})...")
        try:
            self.mav.mav.set_mode_send(
                self.target_system,
                mavutil.mavlink.MAV_MODE_FLAG_CUSTOM_MODE_ENABLED,
                mode_id
            )
            return True
        except Exception as e:
            self.get_logger().error(f"Failed to set mode: {e}")
            return False

    def arm_service_callback(self, request, response):
        arm = request.data
        if not self.connected or not self.mav:
            response.success = False
            response.message = "ArduPilot not connected"
            return response

        action = 1 if arm else 0
        action_str = "ARM" if arm else "DISARM"
        self.get_logger().info(f"Requesting {action_str}...")

        try:
            self.mav.mav.command_long_send(
                self.target_system,
                self.target_component,
                mavutil.mavlink.MAV_CMD_COMPONENT_ARM_DISARM,
                0,
                action, 0, 0, 0, 0, 0, 0
            )
            response.success = True
            response.message = f"{action_str} command sent successfully"
        except Exception as e:
            response.success = False
            response.message = str(e)

        return response

    def disarm_service_callback(self, request, response):
        if not self.connected or not self.mav:
            response.success = False
            response.message = "ArduPilot not connected"
            return response

        try:
            self.mav.mav.command_long_send(
                self.target_system,
                self.target_component,
                mavutil.mavlink.MAV_CMD_COMPONENT_ARM_DISARM,
                0,
                0, 0, 0, 0, 0, 0, 0
            )
            response.success = True
            response.message = "DISARM command sent successfully"
        except Exception as e:
            response.success = False
            response.message = str(e)

        return response

    def status_timer_callback(self):
        msg = String()
        arm_str = "ARMED" if self.is_armed else "DISARMED"
        conn_str = "CONNECTED" if self.connected else "DISCONNECTED"
        msg.data = f"Status: {conn_str} | Mode: {self.current_mode} | Arm: {arm_str} | Pos: ({self.pos_x:.2f}, {self.pos_y:.2f}) | Lat/Lon: ({self.last_lat:.6f}, {self.last_lon:.6f})"
        self.status_pub.publish(msg)

    def destroy_node(self):
        self.running = False
        if self.mav:
            try:
                self.mav.close()
            except Exception:
                pass
        super().destroy_node()


def main(args=None):
    rclpy.init(args=args)
    node = ArduPilotRoverBridge()
    try:
        rclpy.spin(node)
    except (KeyboardInterrupt, rclpy.executors.ExternalShutdownException):
        pass
    finally:
        node.destroy_node()
        rclpy.try_shutdown()


if __name__ == '__main__':
    main()
