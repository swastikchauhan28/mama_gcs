# Phase 353 — lint, screen text and README baseline

Date: 2026-12-22. Baseline `aed2599` (`phase333-zenoh-migration`), clean checkout. Model: Claude Opus 5.6 (`claude-opus-5-6`).

## Decision before implementation

The owner approved this phase, including a commit and push to a separate review branch without a merge. The goal is an accurate, lint-clean starting point for the later removal of the old MAVLink source. No rover-facing behavior changes.

- **Lint.** `T12ReadOnlySerial.kt:68` reads bonded-device names after `eligiblePeers()`, which calls `requirePermission()` first and throws when `BLUETOOTH_CONNECT` is missing. Lint does not follow that check across functions. Choice: a function-scoped `@SuppressLint("MissingPermission")` with the reason, matching the two existing uses in this class. Alternatives: a lint baseline or a disabled rule (would hide future findings), or repeating the permission check only for lint (duplicate logic). Revisit if `eligiblePeers()` stops checking the permission first.
- **Screen text.** Systems and Capabilities & limits still said map position was unavailable or that Zenoh was not connected to the map and health screens. Phase 352 changed that. The replacement text must keep the point labelled as an unverified report and keep battery and GPS source age unavailable. The Robot Health history note named a Cube, which this rover does not have.
- **README.** It led with ArduPilot, MAVLink and Phase 140. Choice: put the current Zenoh state first and keep the older feature text under a dated historical heading. Alternative: delete the old text now (loses the record of code that still compiles). Revisit when that source is removed.

Out of scope: legacy source removal, the unreachable TCP and Analyze screens, dependencies, permissions, the Drive gate, TLS policy, rover commands and RTCM delivery.

Acceptance: `:app:testDebugUnitTest` has no failures, `:app:lintDebug` has no errors, debug and Android-test APKs build, and the diff contains only the scope above. Rollback: revert the phase commit; there is no data or configuration migration.

## Result

Implemented as scoped: one justified annotation, three corrected screen texts and the README restructure. No logic, dependency, permission, manifest, transport or Drive gate changed.

Verification on 2026-12-22 in a Linux cloud container (JDK 21, Android SDK 36), with no map keys, rover, phone or emulator. Runs used an init script that sets three JVM test forks and Gradle's `--configuration-cache`; neither is committed.

| Check | Baseline `aed2599` | Phase 353 |
| --- | --- | --- |
| `:app:lintDebug` | 1 error, 31 warnings | 0 errors, 31 warnings |
| `:app:testDebugUnitTest` | 685 tests, 0 failures, 1 skip | 685 tests, **1 failure**, 1 skip |
| Debug and Android-test APKs | not run | built |

The failure was `UdpTransportTest`, "receives a complete datagram from the configured peer": the datagram arrived, but the received-packet counter still read 0. Neither the test nor `UdpTransport` changed in this phase. That class then passed in three consecutive forced re-runs; the full suite was not repeated. `UdpTransport.receiveLoop` delivers the datagram before it updates the counter, and the test reads the counter straight after delivery, so the result depends on timing. The test was not weakened or disabled. It covers the older UDP transport, which the app no longer starts.

Not checked: the changed wording was not viewed on a device or emulator, and Android instrumentation tests were not run. Lint warnings were not triaged.
