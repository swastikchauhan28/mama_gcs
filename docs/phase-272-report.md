# Phase 272 — Field outline first action

## Goal and scope

The owner approved a bounded Plan UI change: on a narrow screen, make an empty Field outline's first coordinate action visible before the map. Baseline HEAD `42d25230c84afdcb192d9aef9d30c6f139b717ae` on 2026-12-08. Existing Phase 250/253, recovery and output edits were dirty beforehand and remain outside this phase. D-272-01 records the choice and alternatives before the source edit. AI model: GPT-6 family; exact build unavailable.

## Path and behavior

`MissionScreen` reads the existing `MissionPlanUiState.draft.keepInFence`, editor tab and editable flag. On an editable, empty Field outline tab in the mobile layout, the first lazy item shows a `Start a field outline` card before the map item. Its button calls the existing `openFenceEditor()` function. Only confirming valid coordinates in that editor dispatches the existing `MissionPlanAction.AddFenceVertex` path. Once any vertex exists, the card disappears; the established `Add outline coordinate` action stays below the map. Wide layouts keep their existing side-panel workflow.

This adds no stored structure, migration, network destination, permission, dependency, credential handling or vehicle command. The card describes a local planning reference, not a Cube geofence or a surveyed boundary. The duplicate action and small-screen height cost are documented in D-272-01.

## Verification

- `MissionEmptyOutlineUiTest` uses an in-memory draft and captured actions. It checks the empty card, existing outline dialog, no action on Cancel, disappearance after a synthetic vertex and continued availability of the established add action. A separate landscape method confirms the wide side panel retains its action. An enlarged-text method was added after the first two-method phone run. These methods do not touch operator routes or hardware.
- Offline gate: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` passed in 10m 47s, 97 actionable tasks (27 executed, 70 up-to-date). Retained XML has 600 JVM tests in 98 suites with zero failures/errors/skips. Both APKs assembled and lint reported 0 errors/9 warnings. After a test-only enlarged-text method was added, `.\gradlew.bat :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` passed in 2m 33s with 9 executed/60 up-to-date tasks. The app source did not change between gates.
- ADB listed phone A059 as connected. Mama GCS was not running and Android booted with no error window at preflight. Both APKs installed with `adb install -r`, preserving app data. The initial two synthetic methods passed `OK (2 tests)` in 5.767 s. The final test APK was updated with `adb install -r`. Its first class-wide run reported three failures: two `No compose hierarchies found` errors and one orientation wait timeout. The shell exit code was 0 despite instrumentation reporting `FAILURES!!!`; that run is not accepted. Each method then passed individually (`OK (1 test)`), and a single class-wide retry passed `OK (3 tests)` in 6.6 s. The cause of the transient harness/device state is unproven; no source or assertion was weakened.
- Test-owned screenshots were pulled into ignored `app/build/phase272-phone-20261208/` and visually inspected: the Phase 271 Route and new Field outline first actions are visible before the portrait map, the wide landscape Field outline action is visible in its side panel, and the new action remains fully legible at 2× text. The fixture has no map provider configured and its activity does not reproduce the full product shell/insets, so these screenshots validate the scoped controls/layout, not map imagery or complete app chrome. A read-only post-test window and sampled crash/ANR check showed no app error dialog or matching fatal event.

## Limits and recovery

Verify portrait, landscape and enlarged text when feasible, including the Phase 271 empty-route card. A synthetic dialog/UI check does not validate a real field outline, GPS accuracy, Cube acceptance or mission safety. Review the scoped source/test/docs diff and run `git diff --check` and a secret scan before handoff. Rollback is the inverse of this UI card and test; no persisted data format changes. HEAD is a baseline, not a verified release artifact. Commit/push are not authorized by this implementation approval.

Status: scoped code, offline gate and final three-method synthetic phone check passed; real field accuracy and full product-shell visual acceptance remain separate. The owner subsequently requested a scoped commit and push.
