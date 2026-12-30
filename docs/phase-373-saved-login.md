# Phase 373 — saved rover login

Date: 2026-12-30. Baseline `7978b6b`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner does not want to type the token and login each time, and asked how the app gets the rover's address without internet.

## What changed

- Saved after the first successful use: the rover address, account and password (once the rover accepts the connection), the command token (once the rover accepts a command sent with it) and the NTRIP address (once the caster accepts it). A typing mistake is therefore not kept.
- Next time the operator taps Connect. The address is filled in and can still be edited. Unlocking needs only the tick and the 2 second hold.
- Each saved detail shows one line with "Change". "Forget saved details" on the connection page removes them all.
- E-STOP in the bar on every page can use the saved token, so it can be sent before the first unlock.
- Drive, calibration and corrections use the saved token. Nothing connects, unlocks or arms by itself.

## Decision (D-373-01)

One encrypted, app-private file, with its key in Android Keystore. The phone's lock screen is the only protection against another person using the app. The NTRIP choices, also the one that allows HTTP, must still be ticked each session. The launcher token is not saved.

## The rover's address without internet

The router or hotspot gives the Jetson its address. Internet is not involved. The app cannot ask for it today: it accepts only an IPv4 address, and the rover's certificate must list that same address.

- **Now:** the app remembers the last address. A router that always gives the Jetson the same address, one that is in the certificate, means it never changes.
- **Not built:** a "Find rover" button. Finding a new address is not enough, because the certificate would not list it. The builder would first have to put a fixed name in the certificate, and the app would have to check that name instead of the address. Checking no name at all would weaken the connection and is not proposed.

## Verification

378 JVM tests, 0 failures; lint 0 errors, 29 warnings; both APKs build. The device tests, including new ones for the encrypted file, were compiled, not run. In a temporary Robolectric harness that is not in the repository: with a saved token, unlocking still needed the tick and the full hold, E-STOP worked without typing, and "Change" and "Forget saved details" worked. Saving, reading back after a restart and connecting with saved details were not tried on a phone or with the rover.

Rollback: revert this change. "Forget saved details" first removes the file and its key; an older build ignores them.
