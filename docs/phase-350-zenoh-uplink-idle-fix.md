# Phase 350 — keep Zenoh uplink alive while idle

Date: 2026-12-22. Baseline `97edc252bbb175c2bb20539d2432a10138c3e69f`; preserve existing uncommitted work. Model/version: unavailable.

The owner approved this specific transport fix after A059 showed first `uplink_IOException` at session start and roughly 10 seconds later `downlink_eof`. An offline A059 test confirmed that a 250 ms idle `LocalSocket` read throws generic `IOException`, which the current pump treats as terminal; future Zenoh keepalives cannot reach the router after that. The router's exact later close reason is still unverified.

Decision D-350-01: remove the receive timeout only from the accepted app-private Unix socket so its uplink read blocks for the next Zenoh frame; explicit tunnel close remains the shutdown path. Keep the verified TLS socket's bounded downlink read timeout and all certificate, hostname, UID, account, size and command gates intact. Alternative: retry every generic `IOException`, which could hide real broken sockets; or change Zenoh lease values, which masks the app uplink defect. Cost/risk: a blocking read could delay shutdown, so synthetic tests must prove the worker stops promptly after explicit close. Revisit after a longer authenticated idle test on A059.

Affected path: pinned Zenoh Android client → app-private Unix socket → `RoverZenohPrivateTunnel.pump` uplink → verified TLS socket → router. This changes how the local read waits for the next protocol frame; it does not construct frames, contact another destination or send rover commands. No credentials or payloads are logged, exported or persisted.

Acceptance: a synthetic mTLS/authenticated router and production tunnel stay open beyond a 10-second lease with outbound bytes increasing; explicit tunnel close stops the worker; existing wrong-CA, missing-key and wrong-IP-SAN checks still fail before forwarding. Build APK, inspect changed-file scope and secrets, and install on A059 without clearing data only after the owner stops any active session. Live trial remains owner-entered and read-only.

Rollback: restore the earlier local-socket timeout and rebuild; that returns to the known disconnect behavior, not a certified good release. No data migration or server config change.

## Result so far

The accepted private Unix socket now uses a blocking uplink read (`soTimeout = 0`); the verified TLS socket retains its 250 ms downlink read timeout. No new Zenoh frames or reconnect behavior were added. `:app:assembleDebug :app:assembleDebugAndroidTest` passed (`BUILD SUCCESSFUL in 1m 18s`, 79 tasks, 16 executed, 63 up-to-date) using the existing private map build configuration in process environment only. After the owner confirmed Zenoh and NTRIP were stopped, `adb install -r` reported `Success` for the debug app and test APK on A059, preserving app data.

The targeted A059 synthetic instrumentation run passed `OK (4 tests)` in 15.029 s: the production tunnel remained open across 12 seconds of idle authenticated Zenoh and forwarded later outbound frames, explicit close stopped the blocking uplink, and wrong CA, missing client key and wrong server IP SAN were rejected without forwarding. `git diff --check` exited 0 with only existing line-ending warnings; a scoped secret-pattern scan found no matches. The owner-entered live read-only rover trial is pending. No commit or push was requested.

The owner then started a private read-only rover session. Two USB UI checks more than 30 seconds apart showed `Zenoh session open` and `Recent telemetry · unverified source` both times. These checks filtered out the connection form, address, credentials, coordinates and raw telemetry before tool output, and removed the temporary phone UI file immediately. The accepted count was offscreen, so this result establishes a sustained open session and fresh UI telemetry over the observed interval, not an exact sample rate or physical rover control. No commit or push was requested.
