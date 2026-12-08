# Phase 274 — Landscape operator UX audit and connection chooser

## Goal, baseline and scope

The owner asked for a senior UI/UX review and clarified that landscape is the normal operating orientation. This is a first pass over the core field flow: Operate, Plan, Drive, Systems, and access to Cube/RTK setup. Landscape is the primary design and test condition; this phase does not change Android's orientation policy. It addresses one high-priority navigation mismatch: the prominent `Disconnected · Connect` header shortcut previously opened UDP setup, although the owner's usual T12/Cube path is Bluetooth Classic. The scoped implementation changes that shortcut to a choice of existing connection setup pages. It does not start a link or change the safety footer, telemetry, saved plans, credentials, or vehicle commands. Decision and alternatives are in [D-274-01](DECISIONS.md#d-274-01-let-operators-choose-the-connection-setup-page).

Baseline HEAD recorded before the edit: `daaca15ba5602926dfa5219c7b87f89e5f0016ae`. The worktree already contained unrelated Phase 250/253/recovery and output changes; preserve them. This revision is a baseline, not a qualified release. AI model: GPT-6 family; exact build unavailable.

## Evidence and prioritized audit findings

I inspected the actual A059 phone in landscape, disconnected with no rover selected. Ignored evidence is under `app/build/ui-audit-20261208/`: `operate-landscape.png`, `drive-landscape.png`, `systems-landscape.png`, `operate-landscape-large-text.png`, `phase274-chooser-landscape.png`, and `phase274-chooser-large-app-landscape.png`. Phase 273's `app/build/phase273-phone-20261208/route-landscape.png` shows the actual empty Plan screen from the previous build. RTK placement in the settings flow and route behavior were also traced in code. No Cube, caster, saved route, or physical controls were exercised.

| Priority | Finding and evidence | Action or limit |
| --- | --- | --- |
| P1, fixed | The header shortcut is prominent in the real landscape Operate screen. Before this edit, `StationShell` sent it to `settings`, the UDP page, while the owner's usual Bluetooth Classic radio has its own `classic-bluetooth` page. | The chooser offers Bluetooth / HC-05 first, then TCP / Wi-Fi, UDP link and Bluetooth / BLE. It navigates only to an existing setup page. |
| P1, follow-up | In the actual 2× landscape Operate capture, enlarged header, telemetry and safety text leave a shallow map. Only Plan and part of Drive are initially visible in the left rail. The rail scrolls in code, but the need to scroll is not obvious; the top Menu still exposes navigation. | Design a compact large-text landscape operator layout. Verify Plan, Drive and Systems discovery while preserving GPS and safety status. This needs a separate screen-level change. |
| P2, follow-up | The `Review` tab is partly cut at the right edge of the horizontal Plan tab row in the Phase 273 landscape capture. Route and Field outline actions were reachable. This is a discoverability concern, not evidence that Review is inaccessible. | Check tab affordance and large-text landscape behavior with a nonempty synthetic route before changing Plan layout. |
| P2, follow-up | Classic/TCP RTK status is below connection instructions in the settings flow. During a field NTRIP check, the operator needs caster bytes, forwarded corrections and Cube fix in quick view. This is a code-path finding; no current live RTK screen was inspected. | Evaluate a compact read-only RTK summary near the top, keeping app forwarding distinct from receiver acceptance. |
| P2, retained | `No rover selected`, unknown telemetry and the persistent `MONITORING ONLY` footer are truthful in the disconnected Operate and Drive captures. The world map offers `Browse planned areas`. | Keep these safety and connection boundaries visible. A synthetic route or connected-looking screenshot cannot stand in for a live vehicle. |

The audit covers one phone width and the core flow, not every screen, tablet size, populated operator plan, field lighting condition, or physical hardware behavior. These follow-ups are ranked by field impact and are outside this navigation edit.

## Implemented flow and data ownership

`app/src/main/java/com/mamadrones/gcs/presentation/navigation/StationShell.kt` now anchors a Compose `DropdownMenu` to the existing header shortcut in both wide and narrow shell layouts. A bounded static list contains four existing route IDs (`classic-bluetooth`, `tcp`, `settings`, `vesc-discovery`). The composable owns only the menu's transient open/closed Boolean. Opening or dismissing does not call `onNavigate`; selecting a row closes the menu and calls `onNavigate(route)`. Existing navigation resolves that route to its setup page. No connection controller, account store, location source, persistence schema, external destination, or MAVLink send path is changed by this UI diff.

The chooser costs one extra tap and avoids guessing from stale telemetry or persisting a possibly obsolete last transport. `ConnectionChooserUiTest.kt` is an in-memory `StationShell` fixture without a transport callback. It asserts open and dismiss without navigation, all four destinations at landscape size, and primary Bluetooth visibility at 2× landscape text. Existing shell tests were updated to select UDP explicitly where that was their intended destination. These tests exercise navigation only; they cannot establish real radio behavior.

## Verification and limits

1. The offline gate `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` passed in 6m 50s: 97 actionable tasks, 28 executed and 69 up-to-date. Retained XML has 600 JVM tests in 98 suites, zero failures/errors/skips. Lint has 0 errors and 9 warnings. A later test-only dismissal assertion rebuilt the Android test APK with `:app:assembleDebugAndroidTest` in 51s, 6 executed and 54 up-to-date tasks.
2. The USB A059 was disconnected before install. `adb install -r` succeeded for the app and test APKs without clearing app data. `ConnectionChooserUiTest` passed `OK (2 tests)` after the final assertion: open/dismiss does not navigate, all four choices reach their existing routes, and the primary choice remains visible at 2× landscape text. It is in-memory navigation with no transport callback.
3. Four affected legacy UI methods initially ran with three passes and one fixture precondition failure: `LandscapeOverlapTest.actualLargeSystemFontKeepsWorkspaceTitleAndActionsReadable` requires system font scale at least 1.8; the phone was at 1.0. That case passed `OK (1 test)` when rerun at 2.0. The font scale was restored and read back as 1.0. The initial failure remains recorded.
4. Actual-app landscape screenshots at normal and 2× text show the chooser heading and all four rows visible. The normal-text capture still says `Disconnected`; no page selection starts a link. An outside tap dismissed the menu. The phone remained booted (`sys.boot_completed=1`), focused on `MainActivity`, with no sampled app/System UI crash or ANR indicators. Generated shared-storage screenshots were removed after local copies were saved.

The phone checks do not prove real Bluetooth pairing, a Cube heartbeat, RTK correction acceptance, GPS accuracy, or a safe physical drive. Review the scoped changed-file list, including the untracked new test and unrelated dirty files, before any delivery. No commit or push is implied.

Assumption status: landscape as the normal field orientation is the owner's stated requirement; menu fit at normal and 2× text is verified on the A059; a tablet layout, a populated plan and real Cube/RTK behavior remain unverified. The menu's extra tap is a recorded trade-off, not a measured field preference.

## Risk, assumptions and recovery

The menu costs one additional tap. On the checked 2× phone landscape screen, all four menu choices remain visible, while the underlying operator rail has the separate large-text issue above. One phone width cannot cover short tablets or all insets. No actual operator plan or caster credentials were used.

A source rollback, if later authorized, is a narrow inverse of the connection chooser and related test navigation. There is no data migration to reverse. Follow [rollback guidance](ROLLBACK.md) without discarding unrelated work; verify the inverse with the same software and visual gate. Customer release and physical hardware acceptance remain separate, open checks. The next UI phase should address 2× landscape operator navigation with a layout proposal before editing.
