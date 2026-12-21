# Phase 336 — offline Android Zenoh private-trust investigation

Date: 2026-12-21. Baseline: `36e5eec527cbf3382d50fea078531580dbc6d328`, clean checkout. Model/version: unavailable. Owner approved an offline pinned-client investigation with synthetic trust and timestamped telemetry gates. No live rover or credential access was authorized.

## Decision D-336-01

Goal: find an Android Zenoh client path that trusts only the selected rover CA, requires client authentication and server-name verification, rejects an unselected/public CA, and passes the normal timestamped synthetic telemetry path. Keep the customer connection disabled until every gate passes.

Options: (1) use the current pinned `zenoh-kotlin-android:1.10.2`; (2) move to a published pinned Android artifact that exposes a private-roots-only setting; (3) add an app-local TLS tunnel to the current SDK; (4) remove the private-trust setting. Option 1 is blocked by the on-device parser. No suitable newer published Android artifact was established in this investigation. Option 3 would create a new local listener and credential/authority boundary; it needs a separate threat review and synthetic design before any implementation. Option 4 fails the trust requirement and was rejected by automatic approval review in Phase 335. No production dependency or transport was changed.

## Evidence and result

- Fresh Pixel 3a instrumentation on the exact Phase 335 APK: `adb -s emulator-5554 shell am instrument -w -e class com.mamadrones.gcs.RoverZenohTelemetryTest#pinnedSdkAcceptsRequiredInlineTlsConfigFields com.mamadrones.gcs.test/androidx.test.runner.AndroidJUnitRunner`. Result: **1 test, 1 failure**. The parser accepted the probed inline CA, client certificate/key, mTLS and name-check fields; it rejected `use_public_pki:false` as `private_roots_only`. Android's instrument command returned process exit 0 despite JUnit reporting failure; the JUnit result is the test outcome.
- [Zenoh 1.10.2 default config](https://raw.githubusercontent.com/eclipse-zenoh/zenoh/1.10.2/DEFAULT_CONFIG.json5) contains no `use_public_pki` field. [Current upstream default config](https://github.com/eclipse-zenoh/zenoh/blob/main/DEFAULT_CONFIG.json5) documents `use_public_pki` and says false restricts trust to configured roots. This shows upstream capability, not availability in this pinned Android binary.
- The [Zenoh TLS manual](https://zenoh.io/docs/manual/tls/) explains client mTLS configuration but does not prove private-only trust in the pinned binary. An [upstream issue](https://github.com/eclipse-zenoh/zenoh/issues/2711) reports public roots being combined with a configured private CA in an earlier release; the issue does not independently prove the exact 1.10.2 runtime behavior. The on-device parser failure is sufficient to block this app's required setting.

Acceptance status: **not met**. No private-CA-only, wrong/public-CA, or timestamped telemetry end-to-end result can be claimed for a viable Android Zenoh client. The customer form and public connect entry point remain disabled, NTRIP stays caster-only, and Drive stays locked. No source dependency, rover, phone, TLS asset, account or private network destination was changed or contacted.

Next safe step: obtain a published, pinned Android Zenoh artifact with documented and testable private-roots-only support, or separately design and review an app-local mTLS tunnel. Require successful synthetic right-CA, wrong-CA, unselected/public-root, hostname, mTLS and timestamped telemetry tests before enabling the customer form. A synthetic pass would still require supervised read-only installed-rover verification; it would not authorize motor control.

## USB phone follow-up (2026-12-21)

The owner connected the A059 phone and requested the same offline probe. The first instrumentation attempt failed at class initialization because the phone's older installed app lacked `RoverTlsMaterial`; that result says nothing about Zenoh trust. After confirming Mama GCS was not running, the original APK was backed up to the ignored build folder and the matching debug APK was installed with `adb install -r` (no data clear). With matching app and test APKs, the one-test probe reproduced the emulator result: **1 test, 1 failure**, solely `private_roots_only` / `use_public_pki:false` unsupported. No rover, account, certificate file, or private endpoint was used.

The original phone APK was then reinstalled with `adb install -r`; its on-device SHA-256 matched the backed-up APK. The temporary backup was deleted after that check. The test companion APK was updated and remains installed. The main app was back at the launcher after restoration; this did not verify its saved data contents or map display. Customer Zenoh remains disabled and no motor-control acceptance changed.
