# Phase 269 — clean committed-source software verification

## Scope and decision — 2026-12-07

- The owner approved a Cube-free, isolated verification of committed revision `a937985aa63dc2b8623d27457e9919f995d61a16` after the Phase 268 full gate had run in a dirty working tree. Starting `main` had unrelated local demo, recovery, navigation, handover and output changes; they were preserved. AI model: GPT-6 family; exact build unavailable.
- Choice: create a detached Git worktree at `C:\Users\swastik\.codex\worktrees\phase269-clean-source\mama_gcs` and attach it to this chat. This checks the committed source independently of local edits. The alternatives were rerunning in the dirty main tree, which would not answer the isolation question, or waiting for the Cube, which is unnecessary for this software gate.
- No `local.properties` or map keys were copied into the worktree. The installed Android SDK path was supplied through process-local `ANDROID_HOME` and `ANDROID_SDK_ROOT`. Offline Gradle used already cached dependencies. The generated debug APKs are verification artifacts with blank local map-key configuration, not configured release artifacts. The clean Gradle gate used no emulator, phone, radio, Cube, caster, operator data or external network service.
- Scope was verification and documentation only: no production source, test assertion, permission, dependency, destination, credential handling, storage, command boundary or hardware setting changed. A detached worktree provides a recoverable source snapshot; it is not a certified rollback artifact. The worktree and ignored build evidence remain available for review.

## Exact check and result — 2026-12-07

From the detached worktree, with SDK environment variables scoped to the PowerShell process:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain
```

- Exit code 0: `BUILD SUCCESSFUL in 11m 22s`; 97 actionable tasks, all 97 executed. The `:app:testDebugUnitTest` task executed rather than reporting `UP-TO-DATE`.
- Fresh JUnit XML under `app/build/test-results/testDebugUnitTest/` contained 600 tests in 98 suites, zero failures, errors or skips.
- `app-debug.apk` and `app-debug-androidTest.apk` were assembled. Lint text/XML reported 0 errors and 9 warnings. Compiler deprecations and an unstripped-native-library packaging note remained warnings; no check was disabled.
- The detached checkout stayed clean (`git status --short --branch` showed only `## HEAD (no branch)`), and `git diff --check` found no tracked diff. Full console evidence is in the worktree's ignored `app/build/phase269-clean-gate-20261207/gradle-gate.txt`; JUnit, lint and APK outputs remain under that worktree's ignored `app/build/`.

## Interpretation and open work

- This removes the dirty-tree ambiguity for the committed Phase 268 software gate. It does not rerun Android instrumentation, although the separate, owner-approved USB-phone synthetic method passed in Phase 268. It cannot establish physical T12/R12 reverse delivery, Cube/GPS receiver acceptance, RTK FIX, surveyed accuracy or operator readiness.
- The source checkout has no local map keys, so this gate does not validate a configured online map service or create a release APK. The existing main working tree still contains unrelated local edits; this phase did not commit or push them.
- Next safe step while the Cube is unavailable: review this evidence and keep physical RTK acceptance open. When the Cube returns, Stage A of the existing RTK bench checklist needs its own secured approval. No cleanup or rollback was performed; delivery status is tracked in Git history.

## Owner-requested USB-phone synthetic follow-up — 2026-12-07

- The owner connected the phone and requested a test. Preflight showed one authorized A059 device, Android boot complete, launcher focused, Mama GCS not running, no Android error window, and ample `/data` space. Reviewed the focused `ClassicNtripEndToEndShutdownTest`: it constructs a synthetic heartbeat and fake serial radio, and binds its caster only to phone loopback `127.0.0.1`. It cannot contact the private caster or real Bluetooth radio.
- The clean-checkout app and test APKs and the prior configured debug APK all had package version `0.1.0`/code 1 and the same debug signing certificate. Because the clean APK has blank local map keys, the plan was a temporary data-preserving clean install, the single synthetic method, then restoration of the prior app and test APKs. Mama GCS was not running before installation. No uninstall, `pm clear`, map-key copy, Cube/caster operation or phone-data export was performed.
- `adb install -r` of both clean APKs returned `Success`. Ran only `adb shell am instrument -w -r -e class com.mamadrones.gcs.ClassicNtripEndToEndShutdownTest com.mamadrones.gcs.test/androidx.test.runner.AndroidJUnitRunner`: ADB exited 0, JUnit reported `OK (1 test)` in 3.773 seconds. The method checks one validated RTCM-to-MAVLink 233 write, app-background caster/radio closure, rejection of a second write, and no automatic reconnection on resume.
- In a `finally` block, `adb install -r` restored both prior debug APKs; each returned `Success`. Post-test Android boot was complete, the launcher was focused, no error window appeared, sampled pre/post app or System UI ANR/crash event counts were both zero, and the crash buffer had zero Mama GCS matches. The first read-only postcheck helper did not create its empty pre-event file and emitted an error; a corrected empty-log-aware rerun produced these final counts. That helper error did not affect the completed instrumentation or restoration.
- Evidence is in the attached clean worktree's ignored `app/build/phase269-phone-20261207/` (`instrumentation.txt`, install/restore outputs, pre/post health and window/event summaries). The event buffer may roll over; this is a focused, short-duration synthetic result, not endurance, configured-map, physical radio/Cube or RTK accuracy acceptance. The original working tree's unrelated edits remain separate. The follow-up did not deploy an app or operate physical RTK hardware.
