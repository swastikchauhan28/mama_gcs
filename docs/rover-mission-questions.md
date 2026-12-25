# Questions for the rover builder: mission command and new telemetry

From the Mama GCS app side, 2026-12-25. The app will not send any mission command until section 1 is answered, because a wrong guess could make the rover drive in an unexpected way or at an unexpected speed.

## 1. Needed before the app can send missions

1. Please send one exact example message, with its topic, for each of: upload, start, pause, resume, abort, get. Is the topic `rover/v1/cmd/mission`? Which field holds the action?
2. Upload: what are the waypoint field names, the largest number of waypoints and the largest message size in bytes? Is there an arrival radius? Is the reply sent after the whole list is checked and stored?
3. Speed: is it set for the mission or per waypoint, and what happens when it is missing? The app must never cause more than **0.35 m/s**. For a single goal, a missing speed used to become 0.6 m/s.
4. What is the full order for a mission: upload, `set_mode` (which number?), arm, start? Does `start` or `resume` ever arm the rover or change its mode?
5. After an E-stop, a disarm or a lost link, is the mission kept and paused? Can the rover move again after re-arming **before** the app sends `resume`? It must not.
6. Does `abort` stop the wheels at once, and does the rover stay armed? What happens at the last waypoint?
7. What does `get` return, and on which topic? Is the mission kept after a rover restart?

## 2. Telemetry

8. Please send one full example telemetry message during a mission, and one while blocked.
9. List every value of `goal_state`, `mission` state and `blocked_by`. Is `blocked_by` text, a list or null when nothing blocks?
10. Are there any **new `faults` names, `mode` numbers or `components` entries**? The app refuses a whole telemetry message that has one it does not know, then locks Drive. Known faults: `ESTOP_ACTIVE`, `SBUS_UNAVAILABLE`, `IMU_STALE`, `GPS_RTK_BELOW_THRESHOLD`, `DEPTH_UNHEALTHY`, `ESP32_USB_LOST_LATCHED`, `APP_LINK_LOST`. Known modes: 0, 1, 2, 3, 4, 255.
11. Is every telemetry message still below **4096 bytes** during a mission? Larger ones are refused. Please do not put the waypoint list in telemetry.

## 3. E-stop, arming and ping

12. Is `{"cmd":"estop","estop":false}` refused while the R12 has F low, or while the ESP32 is disconnected? Does it also clear `ESP32_USB_LOST_LATCHED`? The app only offers it for a disarmed rover that reports an E-stop, with the ESP32 OK and the remote not in control.
13. Does R12 F middle still clear an E-stop, or does "disarm no longer clears it" cover the remote too?
14. Does the 3 second ping rule now also apply in **Manual** mode? Do `cmd/manual` messages count as a ping?
15. Is a goal still accepted while the rover is armed in Manual, followed by `set_mode` 4? The app supports that and your new order (goal, mode, then arm).
16. While disarmed with mode 4 requested, does telemetry report mode 4 or 0?
