# Compass calibration: what the rover software needs to add

For the rover builder. The Mama GCS app now has a Calibration page. It stays switched off until the rover sends the `calibration` telemetry below, so the app never sends this command to older rover software.

## 1. Telemetry (add to `rover/v1/telemetry`)

```json
"calibration": {"sensor": "compass", "state": "idle", "accuracy": 1}
```

- `state`: exactly one of `idle`, `running`, `saving`, `saved`, `failed`. Keep `saved` or `failed` until the next start.
- `accuracy`: the BNO-085 **magnetic field** report status, 0 to 3. Use `null` if there has been no new magnetic field report for 1 second. Do not use the rotation vector status.
- Send it in every telemetry message, also when idle.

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
4. End a calibration by itself after 5 minutes, without saving. The app may lose its connection before it can cancel.
5. Never arm, move or change mode because of this command.

## 4. Before calibrating

- First fix the sensor in its final place, as far as possible from the motors, battery, power wires and steel. CEVA says calibration in the final assembled device is essential.
- CEVA's procedure turns the device about 180 degrees and back around **all three axes**. A rover on the ground turns around only one, so accuracy may not reach 3. If it stays below 3, tilt the rover too, if that is safe.
- Calibration can correct magnetism that is fixed to the rover. It cannot correct the changing fields from motor current. Repeat the direction check with motor power on, wheels up and disarmed.

## 5. Test with motor power off

1. Idle: telemetry shows `idle` and an accuracy. The app's Calibration page offers **Start calibration**.
2. Start while armed (wheels up): refused.
3. Start, then try to arm from the app and the R12: both refused. E-stop still works.
4. Start, then cancel: `idle`, and the earlier calibration is still in use.
5. Start, turn until accuracy is 3, save, switch the rover off and on: the calibration is still there.
6. Start, then close the app: the rover goes back to `idle` within 5 minutes.
7. Do the direction check in the app. Every direction should be within 10 degrees.

Source: [CEVA BNO080/BNO085 sensor calibration procedure](https://cdn.sparkfun.com/assets/9/e/1/d/9/Sensor-Calibration-Procedure-v1.1.pdf), [CEVA sh2 driver](https://github.com/ceva-dsp/sh2).
