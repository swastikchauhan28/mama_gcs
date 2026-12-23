# Phase 342 — read-only T12 transport inventory

Date: 2026-12-21. Baseline: `97edc252bbb175c2bb20539d2432a10138c3e69f`, with the uncommitted Phase 340/341 receive-only Zenoh work present. Model/version: unavailable.

## Decision D-342-01 — inspect the paired serial link before adapting it

The owner clarified that the desired phone-to-rover route is Bluetooth through `T12_485`, not the Jetson's LAN address. Android diagnostics on the USB A059 phone still show `T12_485` paired, but not currently connected. The normal customer flow now opens a receive-only IP Zenoh screen. The older Classic Bluetooth implementation remains in source but uses MAVLink framing and cannot be relabelled as current Jetson telemetry. The supplied builder specification describes secured Zenoh over IP and reports `r12_uart` off; it does not define a non-MAVLink T12 serial payload, receiver acknowledgement or Zenoh-over-Bluetooth bridge.

First run a manually gated, test-only Bluetooth Classic SPP receive probe against the already paired `T12_485`. The owner confirms the remote is powered, other apps are disconnected, and rover propulsion remains physically isolated. The probe does not write to the socket, arm, change mode, send RTCM, open the caster, or use credentials. It runs for at most a short fixed interval, counts received chunks/bytes without retaining content, closes its socket, and reports only sanitized counts. A source file under `androidTest` is retained for reproducibility but remains skipped unless the explicit instrumentation argument is supplied. No production UI or route is changed in this phase.

Alternatives: reopen the legacy MAVLink Classic screen, which could misidentify old protocol data as current rover telemetry, or build a Zenoh/JSON Bluetooth adapter without deployed framing. Both would imply an unverified data path. The probe may temporarily occupy T12's one available serial connection and could show zero bytes even when the radio is paired; it cannot prove reverse delivery, rover identity, protocol semantics, or motor safety.

Acceptance: on the authorized phone, record whether SPP connected and the number of bytes received in the bounded window. If bytes arrive, do not decode or display rover state until the builder supplies the current T12/R12-to-Jetson payload/bridge contract. If no bytes arrive, record that as a bounded observation rather than a general hardware failure. Keep the phone's existing app data and private settings intact.

## Result

`$env:ANDROID_HOME='C:\Users\swastik\AppData\Local\Android\Sdk'; .\gradlew.bat :app:assembleDebugAndroidTest --no-daemon --max-workers=1 --console=plain` reported **BUILD SUCCESSFUL** (60 actionable tasks: 19 executed, 41 up-to-date). The data-preserving Android-test APK was installed on the authorized A059 USB phone. The manually gated instrumentation test passed **OK (1 test)** in 8.037 seconds. Its sanitized log reported `connected=true`, `bytes=0`, `chunks=0`, `stage=read_closed`; the final stage resulted from closing the bounded probe socket. The phone and T12 completed a Bluetooth Classic SPP connection, but no payload arrived during that window. No raw bytes, Bluetooth address, private credential, command or RTCM were logged or sent. This does not establish a Jetson/R12 serial bridge or a general absence of telemetry outside the observed interval.
