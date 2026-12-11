# Phase 282 — RTK summary layout at enlarged text

## Goal and scope

The owner approved a narrow landscape layout improvement after Phase 281's Pixel 3a synthetic capture showed long RTK summary labels wrapping into narrow columns at enlarged system text. Baseline HEAD was `d6048cbe069bc8def4e5a83a59b138a27148e43c`; unrelated Phase 246–281 edits and generated customer assets were already present and were preserved. Model/version unavailable.

## Implementation

`NtripStreamPanel` and `RtkSessionLogPanel` now cap their summary `FlowRow`s at two items per row when Compose's system font scale is at least 1.5×. At smaller scales the prior four-item adaptive flow is preserved. Detailed RTCM types, timing, event history and trends remain below the summaries in the existing vertical scroll. This changes presentation only; no stream data, persistence, network, permissions, or rover command behavior changed.

The synthetic Android tests assert the four correction-flow metrics and the RTK receiver/session summary plus guidance. They capture isolated summary views so the saved images document the selected metric layout at each text scale. No private caster URL or credentials were entered.

## Verification

- Build passed after the final test revision: `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` — `BUILD SUCCESSFUL`, 79 actionable tasks (15 executed, 64 up-to-date); 4m 12s. Kapt emitted existing language-version and unrecognized-processor-option warnings.
- The initial Pixel 3a boot preflight failed before `sys.boot_completed` became `1`; it was not an ANR. That failed attempt's read-only evidence remains under ignored `app/build/phase282-rtk-large-text-pixel3a/`. A subsequent fresh boot of the same existing `Pixel_3a_API_34_extension_level_7_x86_64` AVD passed the repository's 30-second health preflight. No new AVD was created and no emulator data was wiped.
- The updated app and test APKs were installed with `adb install -r`, preserving app data. At 2× font scale the focused run passed `OK (2 tests)` and the post-run Android health gate passed: `app/build/acceptance-20261211-160301-ae5d7b92/`.
- At 1× font scale the same two focused tests passed `OK (2 tests)` and the post-run Android health gate passed: `app/build/acceptance-20261211-160508-6be9a3ff/`.
- All four saved 1×/2× synthetic landscape screenshots were visually inspected. At 2× both summary panels show their primary readings together in two columns; explanatory/event detail continues below in the scroll. Evidence: ignored `app/build/phase282-rtk-large-text-pixel3a/1x/` and `2x/`.
- The emulator's original display values were verified after testing: font scale `1.0`, automatic rotation `1`, user rotation `0`. The AVD was stopped without clearing data. `adb emu kill` returned `OK`; a later final `adb devices -l` showed no connected devices and no emulator process remained.
- `git diff --check` passed for the Phase 282 tracked source/test/decision/handover files; only the repository’s existing LF-to-CRLF conversion warnings appeared. The new untracked phase report was checked separately for trailing whitespace and had none. No commit or push was requested.

## Failed attempts retained

Before the final test method revision, initial assertions failed because the target summary was offscreen. Subsequent runs that used a temporary scroll hook passed their assertions, but visual inspection showed the correction-flow screenshot still positioned at its heading. Those runs are not counted as visual acceptance. The test now scrolls the actual RTK panel, and the final screenshots show the required summaries together. No product scroll behavior was changed to compensate for the test fixture.

## Risks and recovery

The larger two-column summaries take more vertical space; detail still requires scrolling at 2×. Revert only the Phase 282 panel/test/report patch if a later regression appears; do not reset the full dirty worktree. Synthetic UI acceptance does not establish physical Cube, Bluetooth, caster, RTK FLOAT/FIX, or rover performance. No hardware or live caster was used in this phase.

## Status

Implementation, build, focused 1×/2× Android tests and screenshot review are complete. No commit or push was requested.