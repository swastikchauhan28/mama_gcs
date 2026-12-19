# Phase 317 — rover command-authority handoff

## Goal and status

Define the minimum builder/app contract and evidence needed before MAMA GCS can send live Zenoh rover commands. This is a **proposal for review**, not a claim that the deployed rover implements it. The owner approved this bounded phase after Phase 316. No app or rover runtime path changes in this phase.

Already supplied: native JSON Zenoh on port 7447, `rover/v1/cmd/*`, `rover/v1/ack`, `rover/v1/telemetry`, `set_source` values, modes, manual setpoints, a reported 0.4-second watchdog, and port 5766 startup behavior. See [hardware integration](hardware-integration.md). Do not ask for these again. Current app code subscribes to Zenoh telemetry only; its screen already shows reported mode, arm, source, E-stop and receipt freshness. [Phase 316](phase-316-zenoh-command-contract.md) found that an ack without a request ID can reach a client that sent no command. Neither this fixture nor builder-supplied source verifies the installed Jetson-to-ESP32 motor path.

## Trust boundary and failure rule

The control path would be: Android operator → IP/Zenoh router → Jetson command bridge → ROS 2 arbiter → ESP32 → motor driver. The R12 physical E-stop must retain priority independent of the app. A private LAN address, an open port, an ack, or a fresh-looking telemetry timestamp does not authenticate any element of this path. The existing router and watchdog are reported to be unauthenticated, and the installed route has not been independently read back.

**Invariant:** missing identity, authority, state confirmation, freshness, or stop evidence blocks live app commands. App UI checks can refuse an action but cannot substitute for server-side enforcement or physical stopping. The app must never present a software E-stop as the only emergency stop.

## Proposed interoperable contract — not deployed

The builder should review and version a new control envelope rather than silently changing current JSON. The names below are *proposed fields*; the final names, transport protection and limits must be agreed against installed code before app implementation.

| Boundary | Minimum behavior to specify and implement | Acceptance evidence |
| --- | --- | --- |
| Protected session | Authenticate both rover and command-capable client; encrypt and integrity-protect traffic; separate read-only observers from command writers; define credential provisioning, expiry, revocation and rotation outside the APK/repository. A private IP or hidden key expression is insufficient. Protect port 5766 process control too, or keep it inaccessible to the app. | Redacted deployed router/bridge configuration, identity-binding design, and negative test from an unauthenticated LAN client. No credential values. |
| Request and ack | A versioned request carries a unique `request_id` bound to the authenticated session, command type and bounded arguments. Ack echoes the ID and reports accepted/rejected plus a reason, rover boot identity and state sequence. The server rejects duplicate/replayed/late requests. Manual setpoints may remain unacknowledged individually but must be covered by authoritative status and timeout semantics. | Contract examples and tests showing a different client cannot claim an ack, old IDs cannot be replayed, and malformed/unknown commands fail closed. |
| State confirmation | Ack means the request was handled, **not** that a mode, arm or authority transition occurred. A later authoritative telemetry record reports boot identity, increasing state sequence, actual mode, arm, E-stop and active control owner. Component reports need their own source age or invalidation; the current top-level timestamp is insufficient. | Traces where accepted, rejected and delayed transitions are distinguishable, including bridge/Jetson restart. |
| Exclusive authority | Define the server-side `auto`, `app_only` and `r12_only` transitions, lease/expiry or equivalent exclusive ownership, RC takeover behavior, and what cancels app authority. Resolve the conflict between the earlier “live SBUS sticks override” description and the later `app_only` claim. R12 E-stop/failsafe must override every source. | Arbiter and ESP32 deployed revision/readback plus propulsion-isolated RC/app handover tests. Another app/client cannot gain ownership from a broadcast ack. |
| Manual motion and stop | Enforce bounds and expiration at the rover, not only in Android. Specify the reported 10–20 Hz manual stream and 0.4-second command watchdog as *software claims* until measured. On release, link loss, background/kill, stale state, authority loss, Jetson/ROS 2 failure, ESP32 loss or E-stop, the rover must reach the hardware team's safe stopped condition within its documented limit. Disarm/stop/restart behavior while moving must be defined server-side. | Timestamped propulsion-isolated measurements at the motor-driver output or wheel, including worst observed stop time and pass threshold set by the hardware team. App-side silence alone is not stop evidence. |

The Android command gate can be designed after this contract is agreed: start in observe-only state; permit a single pending non-manual request per session; match ack and later state to the same authenticated rover boot/session and request; expire pending operations; refuse motion if authority or telemetry becomes unknown/stale; cease setpoints on release/background/disconnect. This is a design target, **not an implemented or independently safe state machine**. The server remains responsible for stopping if the phone dies.

## Builder acceptance packet

Ask for the following new evidence, not the already supplied key names or command examples:

1. A versioned control protocol and redacted deployed 7447/5766 security configuration, with exact rover/client identity and command-writer rules. Include how a new request ID is bound to its ack and later state, and how old sessions are rejected after restart.
2. Readback of the **installed** router, bridge, arbiter and ESP32 revisions/configuration and the active Jetson → ROS 2 → ESP32 → motor-driver route. Source files or claimed hashes alone are insufficient.
3. One unambiguous RC/app ownership rule covering `auto`, `app_only`, `r12_only`, RC stick takeover and R12 E-stop/failsafe, with the actual tested transition results.
4. A propulsion-isolated fault-test record: manual stream stops, IP loss, app process death/background, Jetson/ROS 2 stall or restart, ESP32 disconnect, RC takeover and physical E-stop. Record command/telemetry/motor-output timestamps, worst stop time, and the hardware team's acceptance limit. Do not test with propulsion coupled under this phase.

The owner can forward this concise request:

> Please send a versioned, deployed Zenoh control contract and redacted proof of the installed router/bridge/arbiter/ESP32 path. We already have your command keys and 0.4 s watchdog description. We still need authenticated command access, request-ID-to-ack/state correlation, the tested RC/app ownership rule, and propulsion-isolated stop measurements for link/app/Jetson/ESP32 failures and R12 E-stop. Please omit credentials, private addresses and precise location.

## Acceptance sequence and open gates

| Stage | Required result | Current status |
| --- | --- | --- |
| Offline app design | Review this contract with builder; agree on exact schema, trust mechanism, bounds, timeouts and rejection behavior. Then implement fake-peer negative tests before any production sender. | Proposed; builder agreement absent. Phase 316 covers only legacy fake-peer routing. |
| Installed read-only verification | Identify active deployed services and configuration without sending commands. Resolve old/new RC-priority descriptions and whether the ESP32 actually receives the tested command stream. | Not independently observed. |
| Propulsion-isolated physical check | Hardware team runs and records stop/authority fault cases with a defined safe-stop threshold. | Not performed; no physical safety claim. |
| App command integration | Separately review production auth/dependency/permission/config changes, implement fail-closed command gate, test against a protected synthetic peer, and inspect UI in landscape. | Not authorized by this document; app remains receive-only. |
| Powered movement | Separate field procedure, owner authorization, independent stop and recovery checks, low-speed acceptance. | Blocked. No customer-operation claim. |

Threats include a LAN peer spoofing telemetry or commands, a shared ack being mistaken for local acceptance, stale state after restart, two controllers issuing conflicting motion, and a phone or Jetson failing mid-command. A passing mock or simulator test cannot close the installed or physical gates. No secrets, raw telemetry, coordinates or customer data are needed for this handoff.

## Scope, verification and recovery

This phase changes documentation only: this report, D-317-01 and the top handover. It does not change dependencies, Android permissions, schema, persistence, endpoints, background behavior, commands or rover configuration. The baseline revision is `718db36`; it is a source recovery reference, not a verified deployed artifact. The isolated worktree also has earlier uncommitted Phase 316 and rover-answer edits, which must remain distinct during review. For a correction, review and reverse only this phase's text; do not reset the worktree or infer that reverting documentation restores physical safety.

Verification on 2026-12-18: reviewed this handoff against the consolidated builder-supplied schema and the current `RoverZenohTelemetryScreen`, which has no command publisher. `git diff --check` passed; the three Phase 317 documents had zero trailing-whitespace lines. A credential-assignment scan of those documents found no values, and `git status --short` showed no new production-source change. The pre-existing Phase 316 test and other documentation edits remain uncommitted in this worktree. No APK build or physical test was run for this documentation-only proposal. Builder review, installed readback and propulsion-isolated measurements remain open and must be recorded as such.
