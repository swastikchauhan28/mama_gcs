# Phase 326 — Keyed satellite map check

## Goal and scope

Owner approved using the existing MapTiler key for a debug-build Pixel 3a satellite map check. Baseline `dde2ece6bd9dcb52c84371ce5cc899eae8761be7`; the Phase 325 documentation was already uncommitted. The key was read from the owner's ignored Desktop `local.properties` into a process-local `MAPTILER_API_KEY` for `:app:assembleDebug`, never copied into this worktree's source or printed. The resulting ignored debug APK embeds a client-side map key; it must not be published as an artifact. No rover link, NTRIP session, command path, production source or physical phone was used.

## Actual checks

- `./gradlew.bat :app:assembleDebug --offline --no-daemon --max-workers=1 --console=plain` passed in 49 seconds (44 tasks: 9 executed, 35 up-to-date). Generated debug `BuildConfig` had a nonempty MapTiler key; no value was printed. `adb install -r` succeeded without clearing emulator app data.
- Pixel 3a passed pre/post 20-second Android health observations. The emulator started with physical 1080×2220 at density 440, free rotation, system settings 1/1. Temporary 2220×1080 display override showed the Operate map in landscape. The saved basemap was Streets.
- Streets displayed a world map, but its tiles could have been cached from earlier sessions. After selecting Satellite, the app displayed `MAP LOAD FAILED`. Redacted MapLibre logs showed `Unable to resolve host "api.maptiler.com": No address associated with hostname` for `satellite-v4/style.json`. This is a DNS/network failure before a provider response; it does not establish key validity or an app tile-rendering defect. The networked satellite acceptance criterion remains blocked.
- The failure card overlapped the disconnected-position card in the landscape Operate screenshot. This is a reproducible UI defect to scope separately. Ignored evidence: `app/build/phase326-satellite.png`; no key or coordinate is visible in the screenshot.
- Restored the saved Streets selection (radio state visually verified) and cleared the temporary display-size override; density and 1/1 system rotation settings remained at baseline. No app data was cleared.

## Next safe step

Recheck satellite imagery and attribution on an internet-connected test device or emulator, confirming DNS resolution first. Fix the landscape failure-card overlap in a separate UI change. No conclusion about rover operation follows from this map check.
