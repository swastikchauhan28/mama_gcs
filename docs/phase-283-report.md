# Phase 283 — Pinned RTK summary during diagnostics

## Goal and scope

Keep the primary NTRIP and RTK receiver/session readings visible while an operator scrolls the detailed stream diagnostics and event/trend log. The owner approved this presentation-only change. Baseline `126d5d9`; unrelated dirty files remain untouched; model/version unavailable.

## Implementation

`NtripStreamPanel` keeps its four correction-flow metrics above a bounded internal detail scroller for timing, RTCM groups/types and related evidence. `RtkSessionLogPanel` keeps the receiver/stream metrics and current guidance above a bounded internal detail scroller for events and trends. At font scale >=1.5, detail max height is 180 dp to reserve more space for enlarged summary labels; otherwise it is 240 dp. The page containing each panel still scrolls normally. Synthetic tests now scroll detailed tags and assert the summaries remain displayed. No data, storage, transport, credential or rover-command behavior changed.

## Verification

- `:app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed: `BUILD SUCCESSFUL`, 79 actionable tasks (14 executed, 65 up-to-date). Kapt emitted the existing language-version warning.
- Runtime test was blocked before APK installation: the existing `Pixel_3a_API_34_extension_level_7_x86_64` AVD booted, but the repository's 30-second health preflight detected one new ANR event. No instrumentation was run and the dialog was not dismissed. Evidence is in ignored `app/build/phase283-rtk-pinned-summary-pixel3a/`.
- The emulator was stopped without wiping data; ADB showed no connected devices afterward. Emulator processes were still shutting down at the final check.
- No physical phone, Cube, caster or rover was involved. The nested-scroll interaction and 1x/2x screenshots remain unverified.

## Risks and recovery

Nested vertical scroll regions may be confusing on touch. If healthy-emulator acceptance shows gesture problems, revert only the Phase 283 panel/test/docs changes and consider explicit scroll affordance or a different layout. Do not reset unrelated dirty files. No commit or push was requested.

## Status

Implementation and build complete; runtime and visual acceptance blocked by the existing Pixel 3a ANR.
