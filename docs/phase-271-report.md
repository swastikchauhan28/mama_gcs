# Phase 271 — Empty Plan screen first action

## Goal and scope

The owner chose app UI and usability for the next phase and approved a bounded Mission Plan polish pass. The real phone screenshot showed an empty local route with a full map before the first `Add coordinates` action. This phase makes the first action visible before the map on a narrow screen. It does not modify route storage, validation, imports, map data, connection state, network destinations, or vehicle commands.

Baseline was `90a29673942e0575f90c26687cae2327f0ee75eb` on 2026-12-08. Existing dirty Phase 250/253 documentation, a recovery test and untracked output artifacts were present and are outside this phase. Decision D-271-01 was recorded before the UI edit. AI model: GPT-6 family; exact build unavailable.

## Execution path and choice

`MissionScreen` reads `MissionPlanUiState.draft.waypoints` and `editable`. On a mobile Route tab with an editable empty draft, its existing header lazy item now renders an in-memory card before the map item. `Add first waypoint` calls the same `openEditor(null, null, null)` function as the existing `Add coordinates` button. The editor still dispatches the established `MissionPlanAction.Add` only after a user confirms valid coordinates. Once a waypoint exists, the card disappears and the existing route controls remain. The empty route explanation below the map is shortened; the wide layout retains its prior empty text.

No new structure or retained state is introduced. The card follows the current draft and editor tab; it has no persistence, credentials, network access or vehicle output. Existing input limits, map long press path and local-only mission boundary remain in place. Alternatives and the duplicate-action trade-off are in D-271-01.

## Verification and limits

- Focused `MissionEmptyRouteUiTest` uses an in-memory empty draft and captured callback to check that the mobile action opens the editor and disappears when a waypoint is supplied. This test cannot contact a Cube or alter operator route storage.
- Offline Gradle command: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain`. Final run: `BUILD SUCCESSFUL in 12m 59s`, 97 actionable tasks (25 executed, 72 up-to-date). Retained XML has 600 JVM tests in 98 suites, zero failures/errors/skips. Both debug APKs assembled. `app/build/reports/lint-results-debug.txt` reports 0 errors and 9 warnings. The focused Android UI method compiled into the test APK but was not executed because no healthy device was available.
- First attempt failed at `:app:compileDebugAndroidTestKotlin`: the new test imported `assertDoesNotExist` and `assertExists` as top-level functions, but this Compose version resolves them through the test package extensions. Production compilation and the JVM test task had completed, but the gate had not passed. Changed the test to the existing wildcard test import and reran the same full command. The failed attempt is not acceptance evidence.
- After the passing gate, the focused test gained an assertion that cancelling the editor dispatches no route action. The test APK was recompiled with `.\gradlew.bat :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain`: `BUILD SUCCESSFUL in 1m 38s`, 6 executed/54 up-to-date tasks. The Android method remains unexecuted without a healthy device; the earlier JVM/lint results are unaffected by this test-only edit.
- A visual check on a healthy Android device is still required. At preflight, ADB listed no USB phone and the PC had about 0.2 GB free RAM, insufficient for a reliable existing-emulator run. A build alone is not visual acceptance.
- `git diff --check` found no whitespace errors. Scoped source/doc review found no changed permissions, dependencies, routes, transport or commands. A secret-pattern scan of the two new files found no matches. Existing unrelated dirty files remain local and were not edited by this phase.
- Real map interaction, saved-route byte preservation and physical field accuracy remain unverified by this UI-only phase. The local draft is not an uploaded rover mission.

## Review, recovery and next check

Review only `MissionScreen.kt`, the focused UI test, D-271-01, this report and the handover entry. Confirm the card appears only for an editable empty mobile Route tab, that the existing `mission-add` path remains, and that no action is dispatched until editor confirmation. Inspect the complete diff and secret scan before delivery. Rollback is an inverse of the card, empty text and focused test; this phase has no migration. HEAD is the baseline revision, not a separately verified release artifact. When a USB phone or a healthy existing emulator is available, inspect portrait, landscape and large text without changing an operator draft.

Status: code and offline software gate complete; Android test execution and visual acceptance open. Commit and push were not requested for this phase.
