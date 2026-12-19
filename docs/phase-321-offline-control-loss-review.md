# Phase 321 — Offline control-loss review

## Goal and scope

The owner approved offline app work while builder evidence for live control remains pending. This phase adds a test-source-only assessment of the builder's newly clarified `app_only` and disconnect behavior. It is a proposed review aid, not a production safety gate or hardware test. D-321-01 records the design choice and alternatives. Baseline `bad64501bc9ef3c6e8497e5deeea0c3c1102eac0`, clean isolated worktree. Model GPT-6; exact build unavailable.

The input is an immutable synthetic observation: reported mode and control source, whether the app link is open, a bridge ack flag, RC stick motion and the kind of stop evidence. The output separates the link-loss conclusion, RC takeover conclusion and whether an ack proves active state. There is no queue, clock, persistence, network address or raw telemetry. `MEASURED_MOTOR_OUTPUT` is a fixture category only; it is not evidence that the real rover stopped or met any time limit. Production code cannot import this model because it lives under `app/src/test`.

The scenarios cover five distinct mistakes to avoid: treating an ack/software neutral output as a physical stop; treating RC stick movement as takeover during `app_only`; elevating an `auto` stick-override report to verified authority; declaring AUTO/GUIDED stopped when the app link closes; and resolving an unknown mode/source to a safe state. The previous Phase 316 fake-peer suite already covers Zenoh routing and manual stream release, so this phase does not duplicate that wire test. No new dependency, permission, app screen, sender, endpoint or credential is involved.

## Verification and limits

- With process-local `ANDROID_HOME=C:\Users\swastik\AppData\Local\Android\Sdk`, `./gradlew.bat :app:testDebugUnitTest --tests 'com.mamadrones.gcs.data.transport.SyntheticControlLossReviewTest' --offline --no-daemon --max-workers=1 --console=plain` passed (35 tasks: 7 executed, 28 up-to-date). The test class contains 5 cases. This is focused coverage, not a full app gate.
- Source review found no `Socket`, `Zenoh.open`, command key or port reference in the two new test files. The new model is not referenced by `app/src/main`. `git diff --check` passed. No emulator, phone, Jetson, ESP32, motor, caster or live network endpoint was contacted.
- The classifier expresses the supplied builder description; it does not decode installed telemetry, authenticate a command writer, correlate an ack, measure a physical stop or define the absent AUTO/GUIDED disconnect policy. A synthetic measured-output fixture result must not be shown as an operator safety status.

## Recovery and next action

The change is reversible by reviewing and removing the two test files and this phase's decision/handover notes. No app data or schema migration exists. The baseline commit is a source reference, not a proven safe rover image. After the builder supplies protected deployed command access, correlated state and propulsion-isolated fault measurements, design a separate fail-closed production gate and run negative tests. Powered movement requires its own hardware procedure and authorization.
