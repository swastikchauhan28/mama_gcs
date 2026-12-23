# Phase 334 — migrate rover features without the retired protocol

Date: 2026-12-21. Model: GPT-6; exact build unavailable. Starting revision `656c975` on `phase333-zenoh-migration`, clean worktree.

## Decision before implementation

The owner first requested complete removal of the old Android rover protocol. They then clarified the required feature set: keep the T12 remote connection, TCP connection, app-managed NTRIP with correction forwarding, and Analyze tools, while removing MAVLink and ArduPilot. The active Activity currently passes no decoded vehicle data, while the old transport/diagnostic routes still compile. This phase must preserve the features and replace their protocol adapters, rather than deleting the features. Keep local maps, route planning, account tools, the receive-only Zenoh monitor, read-only launcher status and the locked Drive safety gate. Preserve installed app data.

Alternatives considered: delete the old screens (contradicts the owner's corrected feature request); relabel the old decoder as Zenoh (false data provenance); keep MAVLink as a hidden compatibility path (contradicts the requested removal); guess a binary Zenoh/ROS 2 RTCM publisher (could silently lose corrections). Choice: retain the customer workflows and independently reusable caster/framer code, but keep rover-derived measurements unavailable and correction forwarding gated until the actual T12, TCP or native Zenoh receiver contract is known. This preserves the feature design without claiming a working receiver path.

## Boundaries and acceptance

Known inputs: operator-entered Zenoh credentials and local host → fixed, bounded `rover/v1/telemetry` subscriber → session-only, unverified status; separate read-only launcher status on port 5766; old T12 Classic socket and TCP link; and the NTRIP caster client. The supplied builder spec names a ROS 2 `/rtcm` `UInt8MultiArray` topic but gives no Android-facing native Zenoh key or TCP JSON command for RTCM, nor a current T12/R12 correction payload format. Do not map caster bytes to forwarded corrections or receiver acceptance without this contract. Map imagery, offline map packs, route drafts and account storage stay local.

Feature mapping for the replacement:

| Customer need | Current implementation | Required replacement evidence |
| --- | --- | --- |
| T12 remote link | Classic Bluetooth socket followed by old protocol decoding | Current Jetson/R12 serial framing, telemetry fields, authentication or source validation, and disconnect behavior |
| TCP rover link | Read-only port 5765 newline-delimited JSON is implemented but was hidden | Keep a clearly unverified diagnostic connection; any future write needs a separately approved message and trust gate |
| NTRIP corrections | Caster client, GGA option, RTCM3 validator and session log feed the old sender | Exact Android-facing RTCM input on T12, TCP or native Zenoh; max frame/rate, receipt or receiver counter, and fresh GPS/GGA source |
| Analyze | Old protocol message inspector, link timing, GPS/RTK and health panels | Protocol-neutral receive rates, gaps, invalid data, timestamp freshness, receiver correction counts and sensor/health fields from the deployed bridge |

The current source/spec is sufficient to show read-only TCP JSON status. It is insufficient to implement a non-MAVLink correction writer or to treat old decoder counters as new rover health. The builder must provide the actual receiver/telemetry source or exact wire contract; the owner agreed to obtain it later.

Acceptance: no MAVLink or ArduPilot runtime dependency or customer wording; T12, TCP, NTRIP and Analyze remain represented honestly; NTRIP forwarding is enabled only after a documented rover-side receiver contract, bounds/validation and synthetic tests; absent rover measurements say unavailable; Drive stays locked. Build, relevant tests, lint and a healthy disposable Android visual check are required before calling migration complete. No software result permits rover operation.

Recovery: `656c975` is the source checkpoint, not a proven release. A Git revert can restore code if authorized, but it cannot restore cleared app data, so this phase must not clear data. No live rover commands, physical tests or deployment are in scope.

## 2026-12-21 decision addendum — restore the caster side first

The owner explicitly approved restoring the app-managed NTRIP caster connection, optional GGA, and RTCM diagnostics ahead of rover forwarding. The implementation will reuse the bounded URL parser, NTRIP client, RTCM3 CRC validator and rate counters in an independent session monitor. The monitor will keep URL credentials out of retained UI state and logs, require explicit opt-in for unencrypted HTTP, and show caster bytes, validated/rejected RTCM and event timing separately from rover delivery. The old Bluetooth sender and its MAVLink wrapping are outside this change. No correction will be sent to T12, TCP 5765, Zenoh or the Jetson until the current receiver contract arrives.

The previously available GGA option used a fresh Cube GPS value from the retired decoder. The currently exposed Zenoh and TCP views do not provide a validated rover-position-to-GGA contract to this NTRIP session. Therefore GGA must be visibly unavailable in this phase, even though it is central to the owner's NEAR caster; no phone position or invented sentence will be substituted. Revisit once a fresh, trusted rover GPS source and its units, age limit and privacy path are specified. A NEAR stream may accept a connection but return zero correction bytes without GGA.

Failure modes: HTTP exposes credentials and GGA to the network; explicit per-session opt-in is required. A caster can accept a request and send no data, close a stream, send malformed data or exceed the bounded input rate; the UI must distinguish these states and offer manual Stop. The session keeps no raw RTCM, URL, password or coordinates in diagnostics. End-to-end correction delivery and rover RTK fix remain unverified. Verification will use a disposable loopback caster and Android build; no private caster or rover endpoint will be contacted.

## Earlier navigation-only result

Scope corrected after the owner's clarification. Before the correction, no production code was changed in this phase. The existing port 5765 receive-only JSON screen is again reachable from Systems and the Analyze category, with a focused disconnected UI assertion. `:app:assembleDebug :app:assembleDebugAndroidTest --no-daemon --max-workers=1 --console=plain` passed (23 executed, 56 up-to-date). No emulator or phone was connected, so the new assertion and visual layout were not run. No caster or rover endpoint was contacted.

The owner will obtain the builder's current receiver source/spec. The missing deployed T12/TCP/Zenoh correction and telemetry contracts block a truthful end-to-end implementation; the historical Cube MAVLink sender cannot simply be reused for the Jetson rover. The old source still compiles and the migration remains incomplete. Do not enable correction forwarding, count delivered corrections, remove the existing NTRIP diagnostics, or claim that connectivity is tested from this navigation-only change.

## 2026-12-21 caster-only implementation and verification

Added `NtripCasterMonitorViewModel` and `NtripCasterMonitorScreen`, owned by the Activity so a manual session survives navigation while the app process lives. The screen is reachable through Systems/Analyze. Its input is a masked, unsaved URL (maximum 512 characters); parsing and format errors use fixed credential-free guidance, plain HTTP needs session opt-in, and the alternate NTRIP request profile is opt-in. The ViewModel only retains a bounded display snapshot: five-second rate buckets, at most 32 RTCM message types, at most 24 fixed-text timestamped events, and counters. The loop caps input to 256 KiB/min and validates CRC before counting RTCM messages. No raw RTCM, GGA sentence, URL, password or coordinates enter diagnostic UI state, and there is no rover writer. Android may end the Activity process in the background; that closes the socket rather than guaranteeing indefinite connectivity.

The first disconnected phone UI run failed because a visually disabled GGA checkbox did not expose disabled accessibility semantics. Changing it to an explicitly disabled action fixed the focused assertion. The final focused NTRIP UI run passed on the A059 phone and captured `app/build/phase334-caster-landscape.png` in the ignored build folder; the disconnected TCP diagnostics UI check also passed. The debug install used `adb install -r`, preserving app data; the previously approved private map configuration was copied only for the build and removed in a `finally` block. A synthetic local caster test passed for one valid plus one corrupted RTCM frame and asserted zero forwarded frames. Exact-final `:app:testDebugUnitTest --no-daemon --max-workers=1 --console=plain` passed: 674 tests in 112 suites, 1 existing skip, 0 failures/errors. Debug and Android-test APK builds passed. `git diff --check` passed. `:app:lintDebug` did not complete: it stalled at `lintAnalyzeDebug` and was interrupted so the phone build could proceed. No real caster request, rover command or physical test occurred.

Remaining limitations: the NEAR mountpoint may accept but send zero corrections without GGA; the disabled GGA control is deliberate until a fresh rover GPS source and its trust/privacy boundary are defined. Caster acceptance, byte counts and RTCM validation do not prove rover receipt or RTK fix. The deployed non-MAVLink T12/TCP/Zenoh correction receiver and acknowledgement are still unspecified; old protocol source still compiles. The installed debug APK is a phone test artifact, not a customer release.
