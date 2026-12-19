# Phase 322 — Locked Drive wording

## Goal and decision

The owner requested the next offline app phase. Read-only inspection found that the locked Drive panel said to use the rover's independent physical safety system even though the builder reported its R12 E-stop untested. The small-layout subtitle also led with “Forward / reverse” although all movement controls are disabled. D-322-01 records the copy-only choice and alternatives. Baseline `f426440ecf585839cac4e403af8511095231d1cd`, clean isolated worktree. Model GPT-6; exact build unavailable.

Only `ControlScreen` and `StationShell` display strings and the existing footer assertion changed. The screen still obtains `DriveSafetyGate.assess()` with default-false evidence, shows disabled movement/arm/stop actions and the unavailable app emergency stop, and displays separate received vehicle telemetry. The new wording requires an independently verified physical stop before operation. It does not establish that the stop exists or change the rover, link, map, command gate, saved data, permissions, dependencies or external destinations. The input trust boundary remains unchanged: received telemetry cannot unlock commands.

## Verification and limits

- With process-local `ANDROID_HOME=C:\Users\swastik\AppData\Local\Android\Sdk`, `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon --max-workers=1 --console=plain` passed in 56s (79 tasks: 14 executed, 65 up-to-date). The earlier production-only build passed in 1m 24s (44 tasks: 6 executed, 38 up-to-date).
- The test-started `Swastik_phone` emulator booted, then `Wait-AndroidEmulatorHealthy.ps1` detected an Android error dialog before app installation. No result was accepted from it; it was stopped. The existing Pixel 3a AVD initially stayed ADB-offline with its saved snapshot, then booted with `-no-snapshot-load` without clearing data. The same health script passed before and after the final test, each with a 20-second quiet observation.
- `adb install -r` succeeded for both debug and androidTest APKs on Pixel 3a. `adb shell am instrument -w -r -e class com.mamadrones.gcs.FoundationUiTest#primaryScreensRemainNonOperational com.mamadrones.gcs.test/androidx.test.runner.AndroidJUnitRunner` passed (1 test). This targeted test checks the safety footer, disabled Drive action and safety gate; it is not a full suite or physical-hardware test.
- Visual inspection at 2220×1080 landscape found the Drive heading, unavailable emergency stop, wrapped lock warning, disabled drive/arm/mode/speed actions and persistent footer readable without overlap. Captures: `app/build/phase322-pixel3a-final-drive.png` and `app/build/phase322-pixel3a-final-drive-scroll.png` (ignored build artifacts). The original free rotation and system rotation values (1/0) were restored, and the test-started Pixel 3a emulator was shut down. The fixture was disconnected and had no configured map; no physical phone, rover, caster or motor was contacted.
- Source review shows only three user-visible strings changed, plus the matching existing footer assertion. `git diff --check` passed. There is no new command, permission, endpoint, credential, storage or dependency.

## Recovery and next check

Rollback is a reviewed inverse of the three string changes, assertion and this phase's documentation; there is no migration. The baseline revision is a source reference, not a qualified customer build. The Pixel 3a synthetic layout check is complete; customer release still needs the separate defense/release gate. The production control design and physical operation remain separately gated by Phase 317 and the builder's outstanding stop/security evidence.
