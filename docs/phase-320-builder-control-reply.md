# Phase 320 — Builder control reply intake

## 2026-12-19 follow-up — protected Zenoh revision reported

The owner later supplied a redacted builder note describing a newer protected Zenoh design. This supersedes the earlier *reported* unauthenticated/no-`req_id` behavior as a description of the builder's intended/current revision; it does not rewrite what was known during Phase 320 or prove what is installed. The note reports Zenoh router username/password access control with default deny, a GCS command/telemetry/ack allowlist, per-command token and `req_id`, ack echo plus `last_req_id` in telemetry, a 3-second AUTO/GUIDED app-loss hold-and-disarm default, and R12 CH7/manual-stick takeover. It also reports software/PTY timing tests and live-neutral ESP32 serial readback. The prior ROS bridge source, ESP32 PlatformIO project, command schema, key names and startup specification were already supplied; do not request them again as if absent.

The attached note is still a **builder report**, not independent readback of the installed Jetson/router/ESP32 images. It explicitly leaves physical Cytron motor-output decay, ESP32 USB disconnect, and live R12 RF E-stop/takeover/loss untested. Its example requests `mode:4` while echoing `mode:1`; the meaning of the ack's `mode` field must be resolved against actual bridge behavior before using it for state confirmation. A plain `tcp/` Zenoh connection with username/password and token is not evidence of traffic encryption. No command sender or rover operation is authorized by this update.

## Scope and provenance

The owner supplied a redacted builder answer to the Phase 317 request. This phase reconciles it with the existing control gate; it changes documentation only. The builder reply is a claimed description of current code and deployment. No independent Jetson/ESP32 readback, network negative test or physical motor-output measurement was provided. Baseline `4fd375c88ea78a28eb32725c4bd2ddaf0a95ca92`, clean isolated worktree. Model GPT-6; exact build unavailable. Decision D-320-01 records the choice and alternatives.

## What the reply establishes and does not establish

| Area | Builder-reported detail | Remaining check |
| --- | --- | --- |
| App protocol | Plain TCP 5765 and Zenoh 7447 use the shared bridge command formats already recorded in [hardware integration](hardware-integration.md); telemetry is reported at 5 Hz. Manual has no acknowledgement. The supplied acknowledgements have no request ID or boot/session correlation. | Versioned deployed protocol with an authenticated writer, correlated request/ack/actual state and replay rejection. No need to re-ask key names or JSON fields. |
| Ownership | `auto` allows RC mode/stick override; `r12_only` blocks app mode/manual; `app_only` ignores RC sticks and mode, with only CH5 E-stop/failsafe overriding. No dedicated physical RC source switch is mapped. | Installed arbiter readback and propulsion-isolated transition tests, including a credible path back from `app_only`. |
| Link loss | Manual setpoints expire at 0.4 s in the arbiter and ESP32 bridge, then ramp/neutral output is requested. AUTO/GUIDED do not stop merely because the app connection drops. | Measured driver/wheel stop under phone, network, ROS 2 and Jetson failure; defined policy for AUTO/GUIDED link loss and recovery. |
| Network boundary | The builder reports unauthenticated plaintext listeners on 5765, 7447 and process-control 5766, bound to all interfaces. Host firewall status was not read back. | Protected deployed access, read-only observer separation, redacted negative test from an unauthorized LAN client, and verified process-control restriction. |
| Physical safety | A software PTY test observed neutral bridge output after stream loss. The ESP32 350 ms cutoff was compiled but not flashed or bench-tested; physical USB/Jetson loss and R12 E-stop tests were not performed. | Flash/read back the intended ESP32 revision, then record propulsion-isolated timestamps at the driver or wheel for command loss, Jetson/ESP32 loss and E-stop with an agreed stop threshold. |

The reported R12 non-working state makes its E-stop unavailable as verified protection today. An `arm` or `set_mode` acknowledgement describes a request handled by the bridge, not an independently confirmed hardware transition. Stopping an Android stream is not a verified emergency stop, especially while AUTO/GUIDED can continue onboard. A private IP, hidden key or synthetic PTY pass cannot replace authenticated command access or physical evidence.

## Disposition and next action

No app code, command publisher, endpoint, dependency, permission, credential, saved data or hardware configuration changed. The app remains receive-only for Zenoh. A future production sender needs a separately reviewed protected protocol and negative tests; a future powered movement trial needs its own authorization and independently measured stop/handover behavior. The actionable builder request is now narrow: provide the protected deployed revision with request correlation and the propulsion-isolated physical fault record. Do not repeat the already answered command-schema questions.

Verification: compared the reply to Phase 317 and the consolidated hardware record, inspected the changed-file list and passed `git diff --check`. No APK, rover, caster or external endpoint was contacted. Rollback is a reviewed inverse of this documentation-only addition; the baseline commit is a source reference, not a proven safe rover image.
