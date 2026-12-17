#!/usr/bin/env bash
# Read-only ROS 2 graph snapshot for the hardware builder on the Jetson.
# Run in an already configured ROS 2 shell. Review/redact stdout before sharing.
# No topic echo/pub, service call, parameter set, process arguments or raw log read.
set -u
export LC_ALL=C

heading() { printf '\n== %s ==\n' "$1"; }

heading 'snapshot'
date -u '+utc=%Y-%m-%dT%H:%M:%SZ'
printf 'arch=%s\n' "$(uname -m)"
ros_distro="${ROS_DISTRO:-unknown}"
if [[ "$ros_distro" =~ ^[A-Za-z0-9_-]{1,30}$ ]]; then
    printf 'ros_distro=%s\n' "$ros_distro"
else
    printf 'ros_distro=CUSTOM_REDACTED\n'
fi

heading 'relevant process names and counts (no arguments)'
ps -eo comm= | sort | uniq -c |
    awk 'tolower($2) ~ /(ardu|rover|mav|ros|micro|python|esp32)/ {print}' |
    sed -n '1,40p'

heading 'relevant running service unit names (no configuration)'
for scope in system user; do
    if [ "$scope" = user ]; then
        units="$(timeout 5s systemctl --user list-units --type=service --state=running --no-pager --no-legend 2>/dev/null)" || units=''
    else
        units="$(timeout 5s systemctl list-units --type=service --state=running --no-pager --no-legend 2>/dev/null)" || units=''
    fi
    printf '%s\n' "$units" | awk -v scope="$scope" 'tolower($1) ~ /(ardu|rover|mav|ros|micro|esp32)/ {print scope, $1, $3, $4}' |
        sed -n '1,40p'
done

if ! command -v ros2 >/dev/null 2>&1; then
    heading 'ROS 2 CLI unavailable in this shell'
    exit 0
fi

heading 'ROS 2 node names (first 80)'
nodes="$(timeout 10s ros2 node list 2>/dev/null)" || nodes=''
if [ -z "$nodes" ]; then
    printf 'UNAVAILABLE_OR_EMPTY; check the ROS 2 environment and domain with the builder\n'
else
    printf '%s\n' "$nodes" | sed -n '1,80p'
fi

heading 'ROS 2 topic names and types (first 120; no message bodies)'
topics="$(timeout 10s ros2 topic list -t 2>/dev/null)" || topics=''
if [ -z "$topics" ]; then
    printf 'UNAVAILABLE_OR_EMPTY\n'
else
    printf '%s\n' "$topics" | sed -n '1,120p'
fi

heading 'command-topic endpoint names and counts (no GIDs or QoS IDs)'
for topic in /cmd_vel /teleop/cmd_vel /ardupilot/motor_cmd_vel /cmd_vel_esp32 /ardupilot/set_mode; do
    printf '\n%s\n' "$topic"
    metadata="$(timeout 10s ros2 topic info "$topic" --verbose 2>/dev/null)" || metadata=''
    if [ -z "$metadata" ]; then
        printf 'UNAVAILABLE_OR_NOT_PRESENT\n'
    else
        printf '%s\n' "$metadata" |
            awk '/^[[:space:]]*(Type:|Topic type:|Publisher count:|Subscription count:|Node name:|Node namespace:)/ {print}' |
            sed -n '1,80p'
    fi
done

heading 'selected node publisher/subscriber metadata'
for suffix in ardupilot_bridge_node device_router_node; do
    node="$(printf '%s\n' "$nodes" | grep -E "/${suffix}$" | head -n 1)"
    if [ -z "$node" ]; then
        printf '%s: NOT_OBSERVED\n' "$suffix"
        continue
    fi
    printf '\n%s\n' "$node"
    metadata="$(timeout 10s ros2 node info "$node" 2>/dev/null)" || metadata=''
    if [ -z "$metadata" ]; then
        printf 'UNAVAILABLE\n'
    else
        printf '%s\n' "$metadata" | sed -n '1,110p'
    fi
    if [ "$suffix" = device_router_node ]; then
        heading 'allowlisted router parameters (no connection strings)'
        for parameter in control_mode motor_cmd_out nav2_cmd_in ardupilot_cmd_in teleop_cmd_in; do
            printf '%s: ' "$parameter"
            value="$(timeout 8s ros2 param get "$node" "$parameter" 2>/dev/null)" || value=''
            # Parameter replies are untrusted strings. Print only expected modes or ROS topic names.
            case "$parameter:$value" in
                control_mode:'String value is: ARDUPILOT'|control_mode:'String value is: NAV2'|control_mode:'String value is: DIRECT')
                    printf '%s\n' "${value#String value is: }" ;;
                control_mode:*) printf 'CUSTOM_OR_UNAVAILABLE; review locally\n' ;;
                *)
                    topic_value="${value#String value is: }"
                    if [[ "$topic_value" =~ ^/[A-Za-z0-9_/]+$ ]]; then
                        printf '%s\n' "$topic_value"
                    else
                        printf 'CUSTOM_OR_UNAVAILABLE; review locally\n'
                    fi ;;
            esac
        done
    fi
done

heading 'command service names and types (no calls)'
services="$(timeout 10s ros2 service list -t 2>/dev/null)" || services=''
printf '%s\n' "$services" | grep -E '/ardupilot/(arm|disarm)' | sed -n '1,20p' || true
