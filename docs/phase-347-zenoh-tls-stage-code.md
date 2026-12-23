# Phase 347 — bounded client TLS stage code

Date: 2026-12-22. Baseline `97edc252bbb175c2bb20539d2432a10138c3e69f`; preserve all existing uncommitted work. Model/version: unavailable.

The builder reports that the latest phone attempt reached protected port 7447 but ended with a TLS handshake EOF before a client certificate, Zenoh account or subscription was received. The app reported Phase 346's generic fallback, so the tunnel's exact internal stage is not yet visible. The app uses the operator-selected CA rather than pinning the old rover-server certificate fingerprint. The phone port probe previously succeeded; neither fact explains the client-side TLS close.

Decision D-347-01: append a bounded diagnostic code to the secure-open failure message. Only predefined internal states or a tightly validated Java exception simple class name may be shown; raw exception messages, URIs, endpoint, certificate contents, account and password are never shown. Keep the local UID, selected-CA trust, IP SAN and mTLS checks unchanged. A synthetic privacy test must reject a stage string containing URL/query-like data. Alternative: accept the generic fallback or inspect private phone logs; neither gives a reviewable client-side failure reason. Revisit after one owner-entered retry.

Acceptance: focused JVM test and APK build pass, update A059 without clearing data, then the owner reports only the code and status. No app-initiated rover connection, commands or credential handling outside the existing connect button. The builder's log is a reported result, not independent phone TLS success.

## Result so far

The secure-open message now appends a bounded code from an allowlist of tunnel states and standard exception class names. An arbitrary stage containing URL/query-like private data becomes `unclassified`. The existing fixed hints remain; the TLS and Zenoh connection logic was not changed. The focused two-case JVM test and debug APK build passed with the owner's existing private map build settings supplied as process-only environment variables. No private key or password was read. ADB initially lost the A059 phone, then returned; `adb install -r` reported `Success` without clearing app data. The owner-entered retry and client-stage result are pending. No commit or push was requested.

Rollback: revert the stage-code helper changes and its focused assertions, retaining the earlier private tunnel; rebuild and verify the generic message. The baseline is not a certified release. Human review should confirm the allowlist does not echo a private endpoint, credential, URI or exception message.
