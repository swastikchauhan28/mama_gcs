# Phase 337 — synthetic one-use Zenoh mTLS tunnel probe

Date: 2026-12-21. Baseline: `36e5eec527cbf3382d50fea078531580dbc6d328`. Model/version: unavailable. The owner approved an offline, test-only local tunnel experiment after Phase 336 established that pinned Zenoh Android 1.10.2 rejects `use_public_pki:false`.

## Decision D-337-01 (before implementation)

Build the tunnel only under `app/src/androidTest`. A one-use loopback TCP listener accepts the pinned Zenoh client, establishes Android mTLS to a synthetic router with the selected in-memory CA/client material and HTTPS server-name verification, and forwards bounded bytes only after the TLS handshake. The test client subscribes to a fixed telemetry key; the fake router publishes one normal timestamped sample. A wrong-CA probe must fail before forwarding any Zenoh bytes. The tunnel and fixtures close/delete at test end. The customer form, dependencies, production networking, NTRIP and Drive remain unchanged.

Alternative: replace the SDK or patch native Rust; no pinned Android artifact with the required setting was established in Phase 336, and a native build would add a separate dependency and supply-chain review. A production tunnel is not implied by a passing experiment: another app could reach a loopback listener, a local peer might use the tunnel's client certificate authority, and plaintext Zenoh credentials would cross a local socket. These are material authority/credential boundaries. Do not move the experiment into production without a separate access-control design and owner review.

Test target: correct synthetic CA and client cert permit timestamped telemetry; an unselected CA fails before Zenoh bytes are sent; limits and shutdown are deterministic. Inspect the trust-store construction in `RoverTlsMaterial` for public-root exclusion. No private credential, live router, phone, rover, or command publisher is part of this probe. A synthetic success would not prove physical safety or installed-Jetson compatibility.

## Outcome and limits

Only `app/src/androidTest/java/com/mamadrones/gcs/ZenohTunnelProbeTest.kt` was added. The probe has a single loopback accept, performs the outgoing mTLS handshake before forwarding local bytes, bounds each direction to 1 MiB/12 seconds, and closes its sockets/threads. The synthetic router explicitly enables timestamping and uses disposable CA, server certificate/key and account files removed by the fixture after each test.

`$env:ANDROID_HOME='C:\Users\swastik\AppData\Local\Android\Sdk'; .\gradlew.bat :app:assembleDebugAndroidTest --no-daemon` passed. The exact-final Pixel 3a `adb -s emulator-5554 shell am instrument -w -e class com.mamadrones.gcs.ZenohTunnelProbeTest com.mamadrones.gcs.test/androidx.test.runner.AndroidJUnitRunner` passed **2/2**: a normal router-timestamped sample crossed the tunnel, and an unselected CA caused connection failure with zero bytes forwarded in either direction. No production APK or dependency was rebuilt for this phase.

This is a feasibility result, not a safe customer connection. The test did not establish a separate Android app UID as an unauthorized local peer, prove rejection of a real publicly trusted CA certificate, or verify process-death cleanup on a phone. The local listener accepts its first TCP peer without identifying that peer. Source inspection of `RoverTlsMaterial.sslContext()` shows an initially empty trust store populated with only the selected CA, but the test's wrong-CA result is not a complete public-WebPKI exclusion test. The customer Zenoh form remains disabled. A production design must prevent another app from consuming or abusing the tunnel and must re-run the full trust, native timestamp, resource, background and hostile-peer gates before live use.

Review guide: inspect the new test class for loopback-only binding, one-use lifetime, TLS handshake-before-forwarding, bounds and cleanup. Confirm `app/src/main`, Gradle dependency pins, NTRIP and Drive have no Phase 337 diff. Do not treat an end-to-end synthetic pass as permission to connect to the rover.
