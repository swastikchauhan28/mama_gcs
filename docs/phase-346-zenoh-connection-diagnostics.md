# Phase 346 — secure Zenoh connection diagnosis

Date: 2026-12-22. Baseline remains `97edc252bbb175c2bb20539d2432a10138c3e69f`; prior uncommitted Phase 340–345 work is preserved. Model/version: unavailable.

The owner reports `Zenoh secure connection failed` after local TLS file validation succeeded. ADB has no attached phone for a fresh port check. The builder separately reports mTLS Zenoh listening and fresh telemetry at the Jetson. The app's private tunnel already tracks an internal stage but the customer screen collapses all secure-open failures into a generic message. A builder-side pass does not prove the phone's network path, selected files or Zenoh account.

Decision D-346-01: map only allowlisted tunnel stages into fixed, non-secret UI hints. A refused/unreachable socket, TLS handshake failure, and failure after verified TLS receive different guidance; unknown/racing stages remain generic. Never display raw exception text, endpoint, account, certificate identity, key material, or tunnel bytes. Do not change private-CA verification, IP SAN checks, mTLS, Zenoh authentication, command permissions, timeout bounds or port 5765. Alternative: inspect private device logs or credentials, which is unnecessary for this diagnostic step. Revisit if the next real failure still falls into the generic category.

Acceptance: focused pure tests cover known categories and unknown-stage redaction; debug build succeeds. Install to the phone only when ADB is available. No live rover network connection or command is initiated by the code change. A future operator-controlled retry and sanitized status are required before claiming a successful app connection.

## Result

Added a fixed-message mapper for allowlisted tunnel stages and used it only for `secure connection` failures. A refused port, unreachable network, TLS failure, and Zenoh close after TLS receive distinct hints. Unknown stages retain a generic message. The mapper accepts only an internal stage string and never interpolates it. The certificate, local-UID, server-IP, mTLS, Zenoh account and telemetry checks are unchanged.

`./gradlew.bat :app:assembleDebug :app:testDebugUnitTest --tests com.mamadrones.gcs.data.transport.RoverZenohConnectionFailureTest --no-daemon --console=plain` passed with two focused cases: category separation and redaction of a fabricated private-looking stage. The data-preserving `adb install -r` on A059 returned Success. A payload-free `nc -w 3` probe from the USB phone to the builder-reported port 7447 returned `TCP_PORT_REACHABLE`. This proves only TCP reachability at the time of the probe; it does not prove the app's TLS or Zenoh login. No rover command or credentials were sent by the probe. The owner retried and reported the generic fallback status, so the app did not classify the internal tunnel stage. This does not establish whether mTLS completed or Zenoh rejected the account. A follow-up builder-side, redacted per-attempt result or a bounded internal-stage code is needed.

Rollback: revert this mapper and its call site/test, retain the earlier private tunnel and TLS validation, rebuild, and verify the generic failure plus focused security tests. The baseline revision is not a certified release. Human review should check allowlisted stage mapping, unknown-stage redaction, and unchanged authentication/verification behavior.
