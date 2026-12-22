# Phase 349 — Zenoh closure order and outbound timing

Date: 2026-12-22. Baseline `97edc252bbb175c2bb20539d2432a10138c3e69f`. Preserve all existing uncommitted work. Model/version: unavailable.

The owner approved Zenoh diagnostics after two phone screenshots showed 49 accepted, 0 rejected samples followed by `downlink_eof`. The prior single `diagnosticStage` can be overwritten by either pump thread, so the UI's `Rover closed` hint is not proof of which side ended first. The builder reports 5 Hz publication and no service restart; the exact link close reason is still unknown.

Decision D-349-01: keep bounded first and last tunnel end events separately, and show only fixed event codes, connection duration, total app-to-router bytes and age of the last successful app-to-router write when an open session ends. Use a monotonic clock and thread-safe event recording. Do not inspect, persist, log or display payload bytes, credentials, endpoint or certificate material. Do not alter TLS, Zenoh lease settings, reconnection, subscriptions, commands or RTCM. Alternative: change the lease now; the current evidence does not establish lease expiry. Revisit after a read-only phone trial and the builder's sanitized router close reason.

Ownership and boundary: the Android Zenoh SDK writes protocol frames to the app-private Unix socket; `RoverZenohPrivateTunnel` forwards them over verified TLS. The new metadata counts successful writes only. `RoverZenohTelemetryScreen` reads the tunnel snapshot after its worker ends and renders a bounded status. Data is current-session memory only, with no export or persistence.

Acceptance: a focused JVM test verifies first/last ordering, safe code redaction and bounded numeric formatting; debug APK builds. If the phone is available and the owner has stopped the read-only session, install with `adb install -r` without clearing data. A live connection remains owner-entered and read-only. A successful software test is not physical rover acceptance.

Rollback: revert the Phase 349 event tracker, metadata capture and message formatting; rebuild and verify the earlier status flow. No history rewrite or data migration is involved.

## Result so far

The tunnel now retains first and last end events with the monotonic time of the first event. The closed-session message shows those allowlisted codes, elapsed secure-session seconds, total app-to-router bytes and the age of the last successful app-to-router write at first closure. It no longer claims the rover necessarily closed first. The event tracker and diagnostic text are in memory only; raw Zenoh/TLS bytes and exception messages remain hidden.

`./gradlew.bat :app:assembleDebug :app:testDebugUnitTest --tests com.mamadrones.gcs.data.transport.RoverZenohConnectionFailureTest --no-daemon --console=plain` passed (`BUILD SUCCESSFUL in 2m`, 54 tasks, 16 executed, 38 up-to-date) after the final timing correction. `git diff --check` exited 0; it printed only line-ending warnings for existing unrelated files. The scoped secret-pattern scan found no matches in the Phase 349 code/test/record. The owner confirmed Zenoh was stopped; `adb install -r` on A059 reported `Success`, preserving app data. The owner-entered read-only trial is pending. No commit or push was requested.

The owner then asked Codex to check the phone screen over USB. A filtered UI readback emitted only diagnostic/status fields: `First: uplink_IOException; last: downlink_eof; Session: 0 s; outbound: 171 B; last outbound: 248 ms ago`, with 50 accepted and 0 rejected samples. The UI hierarchy was held only in process memory, filtered before tool output, and its temporary Android file was deleted immediately. The exact exception message, address and credentials were not read into the report.

A focused offline A059 instrumentation test recreated an idle Android `LocalSocket` with a 250 ms receive timeout and verified that its read raises `IOException` rather than `SocketTimeoutException`: `ZenohPrivateSocketProbeTest#localSocketReadTimeoutClassOnDevice`, `OK (1 test)`, 0.282 s. The Android test APK build passed (`:app:assembleDebugAndroidTest`, 60 tasks, 11 executed, 49 up-to-date). This supports a specific app-side cause: the uplink pump catches only `SocketTimeoutException` as a retryable idle read; the generic `IOException` exits the pump, preventing future Zenoh keepalive bytes from being forwarded. This has not yet been fixed, and the router's exact lease-close reason is still unverified.

Proposed transport fix for separate owner review: leave the local uplink read blocking (`soTimeout = 0`) and rely on the existing explicit local socket close for shutdown; retain the bounded TLS downlink read timeout. Add a synthetic authenticated router test that remains open beyond one lease while idle and verifies outbound bytes continue, plus shutdown and TLS-negative tests. No Zenoh lease or authentication setting should change.
