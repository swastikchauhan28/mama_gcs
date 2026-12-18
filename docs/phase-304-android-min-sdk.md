# Phase 304 — Minimum Android version 30

## Goal and baseline

On 2026-12-18 the owner explicitly requested changing MAMA GCS's Android minimum to API 30 in preparation for Zenoh. Baseline `2f0d0f44be04a53cd55d131077b8a4ec2f4d4de5` in the isolated checkout, with the uncommitted Phase 303 documentation present. The Gradle minimum SDK, current compatibility documentation and guards made unreachable by the new floor are in scope. No Zenoh dependency or rover interface is added.

## Decision and trade-off

Set `defaultConfig.minSdk` from 26 to 30 and update the README. Android 11 is the minimum after this change. Existing installations on Android 8–10 cannot receive this update; app data remains on those devices, but the new APK will not run there. The initial lint pass reported four new `ObsoleteSdkInt` warnings. Remove the two guards whose lower branches can no longer run: foreground-service type selection and display-cutout layout. On all supported API levels the selected calls are the same as before. The change does not make the app compatible with any particular Zenoh SDK artifact, whose manifest, native ABI support and dependencies must be reviewed separately. Keeping min SDK 26 would preserve those older devices but conflict with the owner's requested floor. Raising it beyond 30 would exclude more devices without evidence of need. No application schema, permissions, command gate, network destination or production dependency changes.

## Verification plan and result

- Run `:app:processDebugMainManifest`, `:app:assembleDebug`, `:app:testDebugUnitTest` and `:app:lintDebug` using the existing Gradle configuration. Inspect the merged manifest and built APK for `minSdkVersion=30` and report executed versus cached tasks. After unreachable-guard cleanup, rerun build/tests/lint to ensure no new warnings or regressions.
- Review full changed-file scope, `git diff --check`, and a scoped secret scan. No emulator or physical rover test is needed to verify the declared Android floor; a disposable Android 11 device install remains a later compatibility check.
- First `:app:processDebugMainManifest :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain` failed before compilation because this isolated checkout had neither `ANDROID_HOME` nor `local.properties`; no source defect was reported. The same command with a process-only `ANDROID_HOME` pointing to the already installed SDK finished `BUILD SUCCESSFUL` in 5m 57s. `processDebugMainManifest` and APK assembly executed; `testDebugUnitTest` was up-to-date, not a fresh run. Lint passed with 0 errors and 17 warnings, including four newly obsolete API checks.
- After removing those unreachable checks, the final `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug --offline --no-daemon --max-workers=1 --console=plain`, again using the process-only installed SDK path, finished `BUILD SUCCESSFUL` in 4m 17s (24 tasks executed, 40 up-to-date). The unit task executed; its XML shows 648 tests in 105 suites, 0 failures/errors and 1 expected skip. Final lint XML shows 0 errors and 13 warnings: 2 `AuthLeak`, 1 `DiscouragedApi`, 9 `GradleDependency`, 1 `UnusedAttribute`. The four `ObsoleteSdkInt` warnings are gone; the remaining categories predate this SDK-floor change.
- The merged and packaged debug manifests and `aapt2 dump badging` on the built debug APK report `minSdkVersion=30`; target SDK remains 36. The APK was not installed. Scoped source/diff/secret review found no dependency, manifest permission, endpoint, command or persistence change. `git diff --check` passed.

## Rollback and open work

Before release, identify installed operator device versions and a data-preserving update/recovery path. Source rollback is a scoped inverse of the Gradle value, README wording and two removed lower-API branches, followed by a rebuild; it is not a tested release rollback and must not clear app data. The Zenoh bridge contract, dependency choice and live integration remain open. No rover command or hardware operation is part of this phase.
