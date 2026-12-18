# Phase 303 — Pehelwan Zenoh migration boundary

## Decision draft — 2026-12-18

The owner now specifies CAN Bus between machines, ROS 2 DDS between rover software components, and Zenoh over IP between Pehelwan and MAMA GCS. MAVLink is an optional compatibility adapter in that target design. Treat this as the intended architecture, not proof of the running rover's exact processes or wire payloads. Baseline: `2f0d0f44be04a53cd55d131077b8a4ec2f4d4de5`, clean isolated checkout. Model: GPT-6; exact Zenoh bridge/library versions unavailable.

The next app change must use the running Zenoh bridge's reviewed key expressions, payload schemas, identities, timestamps, units, bounds and lifecycle rules. Do not reinterpret the supplied port 5765 newline-JSON examples as Zenoh messages without evidence. Keep vehicle command, arm, mode, mission and app-stop sending unavailable while the physical route and exclusive RC/app authority remain unverified.

Alternatives considered: replacing the MAVLink parser immediately would remove currently implemented telemetry and RTCM behavior without a Zenoh replacement; inventing Zenoh keys or JSON payloads would create a false integration. A schema-independent adapter boundary can be designed, but its concrete implementation and dependency choice wait for the bridge contract. Revisit once the builder supplies the running bridge source or versioned specification.

## Current source boundary

- Android `VehicleTransport` carries raw byte streams; `TransportConnectionManager` binds the UDP receiver to `MavlinkSessionFactory`. TCP and Bluetooth receivers also feed MAVLink decoding. `VehicleRepositoryImpl` accepts MAVLink message classes and maps them into the app's vehicle state. Current health, map, RTK and diagnostics views read that state and its protocol-specific evidence.
- The current TCP transport rejects generic command sends and permits only typed RTCM forwarding as MAVLink `GPS_RTCM_DATA`. A Zenoh endpoint cannot be selected as if it were this existing MAVLink TCP stream.
- The owner-supplied ESP32 PlatformIO source and archived Jetson nodes contain MAVLink paths. Their presence in supplied source does not establish the currently deployed Pehelwan-to-GCS protocol. The new owner statement supersedes the earlier assumption that MAVLink is the intended GCS interface; it does not prove these historical source paths are inactive.

## Inputs required for a scoped implementation

1. Running Zenoh bridge source/revision or versioned contract; router/connect/discovery mode; key expressions and direction for every telemetry, health, RTCM and control stream.
2. Payload encoding and schema with units, bounds, missing-value rules, sequence/timestamp semantics, update rates, source identity and expiry behavior. Include sanitized sample payloads and malformed/unknown-version responses.
3. Connection authentication/encryption and network access policy. For commands: acknowledgement/rejection semantics, mode values, deadman/watchdog behavior, stop on session loss, exclusive RC/app ownership and independent physical stop evidence.
4. Relationship of the port 5765 JSON service to the active Zenoh bridge. The provided examples alone do not define acceptance or safety behavior.
5. Android support decision: this record began with app min SDK 26, while the [upstream zenoh-kotlin Android README](https://github.com/eclipse-zenoh/zenoh-kotlin/blob/main/README.md#android) stated min SDK 30. The owner subsequently requested min SDK 30 in Phase 304. That aligns the declared API floor only; verify the exact candidate artifact's manifest, version, ABI support, transitive native binaries, source/maintainer and license before adding it. The README's example dependency version may lag its releases, so do not select it without artifact review.

## Next bounded code phase and acceptance

After receiving the contract, implement a receive-only Zenoh adapter behind the existing vehicle-state boundary, with explicit source/version/freshness validation and no command publisher. Use synthetic fixtures for valid, malformed, stale, oversized and conflicting-source samples; demonstrate disconnect clears live evidence and does not preserve a false healthy state. Build and visually inspect the landscape app with a fake endpoint before any secured rover observation. Review dependency, manifest, permissions, network exposure and rollback separately. Preserve the old MAVLink code as a compatibility path until the owner reviews a removal plan.

## Status

Documentation only. No Zenoh library, app code, network connection, Jetson/ESP32 firmware, phone install, rover command or hardware test was performed. The target message contract and deployed topology are unverified. No production-readiness or movement claim follows from this record.

## Verification

Reviewed the current transport, repository and build boundaries against the report; inspected the full three-file documentation change and ran `git diff --check` with no whitespace errors. No code tests or device tests apply to this documentation-only record. The owner will supply the bridge specification later.
