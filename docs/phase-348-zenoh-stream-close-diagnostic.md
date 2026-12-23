# Phase 348 — post-open Zenoh closure diagnostic

Date: 2026-12-22. Baseline `97edc252bbb175c2bb20539d2432a10138c3e69f`; preserve all existing uncommitted work. Model/version: unavailable.

The owner reported 50 accepted, 0 rejected live Zenoh samples followed by `Secure Zenoh tunnel closed` while Mama GCS stayed foreground and awake. The app accepted and parsed telemetry, but that message does not identify why the private tunnel worker stopped. The tunnel already records a bounded internal end stage; the open-session path currently discards it.

Decision D-348-01: display the existing bounded stage code when an already-open tunnel ends. Distinguish remote downlink EOF from other closures, without claiming a root cause from a single code. Reuse the Phase 347 allowlist and never display raw exception text, endpoint, URI or credentials. Leave TLS, Zenoh, subscriptions, commands and retry behavior unchanged. Alternative: inspect private phone logs or automatically reconnect; neither is justified by the current evidence. Revisit after one operator-entered foreground retry.

Acceptance: a focused synthetic test verifies the closed-stream message and redaction; a debug build passes. Install on A059 without clearing data only if the phone is available. No app-initiated rover connection or command. Physical control remains untested.

Rollback: revert only the post-open message branch and helper, then rebuild. Human review should confirm that only a fixed hint and allowlisted code can appear in the UI.

## Result so far

The open-session closure branch now captures the private tunnel's internal stage and displays a fixed hint with the Phase 347 allowlisted code. The focused three-case JVM test and debug APK build passed (`:app:assembleDebug :app:testDebugUnitTest --tests com.mamadrones.gcs.data.transport.RoverZenohConnectionFailureTest`; 54 tasks, 16 executed, 38 up-to-date). The first sandboxed Gradle invocation could not open the existing cache lock; the approved Gradle cache run completed. `adb install -r` on A059 reported `Success`, preserving app data. A scoped scan found no private key or token assignment in the changed diagnostic helper, test or this record. On the owner-entered read-only retry, the owner reported the Zenoh session was still open; the earlier closure did not recur during this check. Its previous cause remains unverified. No commit or push was requested.
