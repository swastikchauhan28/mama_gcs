# Accelerometer and compass calibration: what the rover software needs to add

For the rover builder. The Mama GCS app now has a Calibration page with guided steps like Mission Planner: level, left side, right side, nose down, nose up, on its back, then nose to north, east, south and west. All steps are one calibration, from `start` to `save`.

**Changed on 2026-12-25 after the first version:** new optional fields `accel_accuracy` and `accel`, and the time limit in section 3 is now 15 minutes instead of 5. The command itself did not change.

The page stays switched off until the rover sends the `calibration` telemetry below, so the app never sends this command to older rover software.

## 1. Telemetry (add to `rover/v1/telemetry`)

```json
"calibration": {"sensor": "compass", "state": "idle", "accuracy": 1,
  "accel_accuracy": 1, "accel": [0.1, -0.2, 9.8]}
```

- `state`: exactly one of `idle`, `running`, `saving`, `saved`, `failed`. Keep `saved` or `failed` until the next start.
- `accuracy`: the BNO-085 **magnetic field** report status, 0 to 3. Use `null` if there has been no new magnetic field report for 1 second. Do not use the rotation vector status.
- `accel_accuracy` (optional): the BNO-085 **accelerometer** report status, 0 to 3, or `null`.
- `accel` (optional, recommended): the newest accelerometer reading **including gravity**, in m/s², in the rover's axes: x forward, y left, z up. Apply the sensor's mounting rotation first. With it the app checks each position by itself; without it the operator taps **Done**. Leave the field out when the reading is older than 0.5 seconds.
- `sensor` stays `"compass"` although the accelerometer is calibrated too, so that the first version of the message still works.
- Send the report in every telemetry message, also when idle.

Expected `accel` in each position:

| Position | accel, about |
|---|---|
| Level | 0, 0, +9.8 |
| On its left side | 0, -9.8, 0 |
| On its right side | 0, +9.8, 0 |
| Nose down | -9.8, 0, 0 |
| Nose up | +9.8, 0, 0 |
| On its back | 0, 0, -9.8 |

## 2. Command (subscribe to `rover/v1/cmd/calibrate`)

```json
{"cmd":"calibrate","token":"<ROVER_CMD_TOKEN>","sensor":"compass","action":"start","req_id":"..."}
```

`action` is `start`, `save` or `cancel`. Check the token and reject a repeated `req_id`, as for the other commands. Reply on `rover/v1/ack` with `"ack":"calibrate"`, `req_id`, `ok` and a `reason` when refused. The app does not treat a reply as success; it waits for `state` (3 s for start and cancel, 5 s for save).

Please add `rover/v1/cmd/calibrate` to the router permissions for the app's account.

| Action | What the rover does |
|---|---|
| `start` | Refuse unless disarmed, mode 0 and no E-stop. Turn off automatic saving of calibration data. Turn on dynamic calibration for the accelerometer and magnetometer. Set `running`. |
| `save` | Refuse unless `running` and accuracy is 3. Save the calibration data to the sensor's flash, check the sensor's response, then set `saved`. If it fails, set `failed`. |
| `cancel` | Do not save. Reset the sensor so that it loads the last saved calibration, then set `idle`. Harmless when nothing is running. |

In CEVA's `sh2` driver these are `sh2_setDcdAutoSave(false)`, `sh2_setCalConfig(SH2_CAL_ACCEL | SH2_CAL_MAG)`, `sh2_saveDcdNow()` and `sh2_reinitialize()`. After a reset, enable the sensor reports again. Please check on the real sensor that a reset brings back the old calibration; I have not tested this.

## 3. Safety rules on the rover

1. While `running` or `saving`, refuse arming, Go to point and any mode change, from the app **and** from the R12. E-stop must still work.
2. If the rover becomes armed or E-stopped anyway, cancel by itself.
3. While `running` or `saving`, and until a new rotation vector arrives after a reset, treat the heading as missing, so GUIDED outputs zero.
4. End a calibration by itself after 15 minutes, without saving. The app may lose its connection before it can cancel.
5. Never arm, move or change mode because of this command.

## 4. Before calibrating

- First fix the sensor in its final place, as far as possible from the motors, battery, power wires and steel. CEVA says calibration in the final assembled device is essential.
- CEVA's procedure turns the device about 180 degrees and back around **all three axes**. The guided steps cover this for a rover that can be lifted safely. The operator can skip the tilting steps; compass accuracy may then not reach 3.
- For the accelerometer, CEVA asks for 4 to 6 different positions, about 1 second each.
- Calibration can correct magnetism that is fixed to the rover. It cannot correct the changing fields from motor current. Repeat the direction check with motor power on, wheels up and disarmed.

## 5. Test with motor power off

1. Idle: telemetry shows `idle` and an accuracy. The app's Calibration page offers **Start calibration**.
2. Start while armed (wheels up): refused.
3. Start, then try to arm from the app and the R12: both refused. E-stop still works.
4. Start, then cancel: `idle`, and the earlier calibration is still in use.
5. Start, turn until accuracy is 3, save, switch the rover off and on: the calibration is still there.
6. Start, then close the app: the rover goes back to `idle` at once, or within 15 minutes if the connection was lost.
7. Do the direction check in the app. Every direction should be within 10 degrees.

Source: [CEVA BNO080/BNO085 sensor calibration procedure](https://cdn.sparkfun.com/assets/9/e/1/d/9/Sensor-Calibration-Procedure-v1.1.pdf), [CEVA sh2 driver](https://github.com/ceva-dsp/sh2).
