# Phase 302: ESP32 target-build input inventory

## Scope and baseline

The owner approved identification of the exact PlatformIO, ESP32 framework and generated MAVLink inputs, followed by a compile-only target build if those inputs are available. No upload, flash or rover operation is authorized. Baseline: clean isolated checkout `16f435fa127338ec8731ee29e1c5dfeba827d4a6`. Model GPT-6; exact build unavailable. Decision D-302-01 was drafted before inventory-tool edits.

The original owner-supplied project is `esp32_ardupilot_bridge/esp32_ardupilot_bridge`. Its active `src/main.cpp` SHA-256 is `9e33ea02cf1ce10d24500de8f4bb433c2c29ed9bb61f95a56fa4c1e72205da7e` (fresh local hash). The Phase 301 repository candidate differs and remains the target of a future compile-only build, with physical outputs default off. The original `platformio.ini` names `esp32dev`/Arduino and `platform = espressif32` without a version. It has no `platform_packages` or `lib_deps` and refers to generated MAVLink headers outside the supplied project. The supplied `include` folder has zero files. This is source evidence, not a readback of the installed firmware or the builder's package versions.

## Plan and acceptance

- Use only local file and Python package metadata. The command pack must print the expected environment, installed PlatformIO Core/platform/framework/toolchain versions when locally visible, and SHA-256 of fixed named MAVLink headers when present. It must suppress paths, upload fields, arbitrary configuration text and telemetry.
- Test the output against synthetic benign and hostile manifests so a private include path or injected version string cannot be echoed. Check syntax and no network/upload commands.
- Run a target build only if the exact reviewed dependencies and generated headers are already available without a download or configuration change. Otherwise record each blocker and a concise builder request. A host fake-pin build is not a target build.
- Keep the real ESP32, Jetson, serial ports, motors, Android app and caster disconnected from this phase. No new dependency is added to the project.

## Evidence and outcome

The [read-only inventory](../firmware/esp32_motor_bridge/phase302_build_inventory.py) prints JSON to stdout. It parses only the `esp32dev` environment's allowlisted platform/board/framework and flags; it reports a recognized physical-output override without printing arbitrary flags. It reads local PlatformIO package versions from fixed manifests and SHA-256 of the staged source plus two fixed named MAVLink headers when present. The tool never invokes `pio`, downloads, uploads, reads a serial port or writes an output file. It caps each config/manifest at 64 KiB and each hashed file at 2 MiB. Unknown, malformed and oversize inputs return `UNAVAILABLE` or `CUSTOM_OR_UNKNOWN`. Python's normal terminal history/scrollback remains the builder's responsibility; review JSON before sharing.

The fresh local staged-project inventory reported:

| Input | Actual local result |
| --- | --- |
| Profile / framework | `esp32dev` / Arduino |
| Staged source SHA-256 | `fa36c8f2f100eaf1c273d0ad83eb2d910059822fd3bae6bc773cb51e8c0c87b3` |
| Source default and visible build flag | physical outputs default off; no visible enable flag or config extension |
| `espressif32` requirement | **Unpinned** (`platform = espressif32`) |
| PlatformIO CLI/Core, installed platform, Arduino framework and Xtensa package versions | **Unavailable** on this Windows host and local Ubuntu smoke check |
| Generated `common/mavlink.h` and `protocol.h` | **Unavailable** at the configured include location |
| Compile-only ESP32 target build / artifact hash | **Not run / none**: required toolchain, generated headers and exact reviewed versions are absent. |

Running the same inventory against the owner-supplied original project reported original source SHA-256 `9e33ea02cf1ce10d24500de8f4bb433c2c29ed9bb61f95a56fa4c1e72205da7e`, the same unpinned platform, and `NO_OR_UNKNOWN` for physical outputs default off. It has no generated headers in its supplied `include` folder. These are local source observations; the installed ESP32 binary has not been read back.

Dependency record for the next target build:

| Dependency | Purpose | Version and source/maintainer evidence | Current risk |
| --- | --- | --- | --- |
| PlatformIO Core | Build orchestration | No local CLI/module; the builder's exact Core version and installation source are needed | No target build here; current workstation may differ from flashing workstation |
| `espressif32` platform | ESP32 build/platform definitions | Project names it without a version; no local package manifest; confirm builder's exact version and source | A floating selection can produce a different binary |
| Arduino ESP32 framework | Arduino/LEDC APIs | `framework = arduino`, package version/source unavailable locally | API and pin behavior may change across versions |
| Xtensa ESP32 toolchain | Target compiler/linker | Package version/source unavailable locally | Different compiler output and compatibility |
| Generated MAVLink v2 headers | Protocol types/decoder | Absolute include reference in project; header tree absent locally; generator/source revision unknown | Target compile blocked; two header hashes alone cannot pin the full tree |

The builder can run the script in an already configured local Python 3.8+ shell on the machine used for the ESP32 build, using a reviewed copy of this repository:

~~~sh
python3 -B firmware/esp32_motor_bridge/phase302_build_inventory.py
~~~

`--project` can select the builder's original project and `--pio-home` can select a nondefault local PlatformIO home. Neither path is printed. If the script says `platformio_core_version_in_this_python: UNAVAILABLE` but a local `pio` exists, the builder can separately run `pio --version` and report **only its version number**. Ask for the reviewed JSON, the exact Core/platform/framework/toolchain versions from the build that flashed the rover if recorded, and the generated MAVLink header provenance or ArduPilot source revision. Do not share upload ports, credentials, raw build logs, local paths or device identifiers. Current installed package versions are clues, not proof of the historical flashed build.

Verification: `python -B -m unittest firmware.esp32_motor_bridge.tests.phase302_build_inventory_test -v` passed five synthetic cases on Windows, covering allowlisted manifests/hashes, path and upload-field non-disclosure, hostile version strings, missing/oversize inputs, and a physical-output build-flag override. The same five cases passed under local Ubuntu with `python3 -B -m unittest firmware.esp32_motor_bridge.tests.phase302_build_inventory_test -q`. The first Windows run failed because POSIX flag parsing stripped backslashes from a synthetic include path; platform-aware token parsing fixed it, and both suites passed on final rerun. `python -B firmware/esp32_motor_bridge/phase302_build_inventory.py` exited 0 against the staged project and owner-supplied original. Local Ubuntu `python3 -B` inventory exited 0 with the same staged source hash and missing-input statuses. These checks exercise metadata collection, not PlatformIO compilation or ESP32 behavior.

Final review: the eight changed paths are limited to this inventory, its synthetic tests and existing/new records. `git diff --check` passed, all ten local Markdown links in changed records resolved, no trailing whitespace was found, and a scoped secret-assignment pattern scan found no matches after removing a false positive on an internal parser variable. The script was reviewed for imports and file modes: it has no network, subprocess, serial, package-install or upload call and no explicit file write. Tests write only synthetic temporary fixtures. No safety gate, firmware source, PlatformIO config, dependency, Android app code or existing test was removed or weakened. The owner has not yet reviewed this diff or supplied the builder's historical dependency evidence.

## Limits and recovery

Local package manifests describe one workstation, not necessarily the toolchain that produced the installed binary. A few header hashes are identity clues, not a complete generated MAVLink tree digest. A successful compile alone would not prove pin wiring, physical stop, control arbitration or release readiness. This phase has no device/data migration; a reviewed inverse of its repository-only records and command pack is the rollback path. There is no validated physical rollback artifact.
