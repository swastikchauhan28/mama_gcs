# Phase 363 — saved rover key and E-STOP after bad telemetry

Date: 2026-12-24. Baseline `8441c7e`. Model: Claude Opus 5.6 (`claude-opus-5-6`). The owner approved both fixes in the security audit thread. Neither changes a rover command, the token rules or the field Drive gate.

## Decisions

- **D-363-01, client key:** the key was an unencrypted file picked at every connection. It is now imported into Android Keystore, which can sign with it but never returns its bytes. The CA and client certificate are stored beside it. Alternative: an encrypted file, rejected because the app would still handle the raw key at every connection.
- **D-363-02, refused telemetry:** the session used to close after 10 seconds without *valid* telemetry, which also removed the app's E-STOP. It now closes after 10 seconds without *any* telemetry message.

## Behavior

- The first connection still uses the three files. They are saved only after the rover accepted them and the stored copy passed a signing check. If saving fails, that connection continues and the screen says to keep the files.
- Later connections need no files. **Replace** picks new ones; **Forget** deletes the saved identity. Rover software status uses the same saved identity but never saves one.
- The Zenoh account, password and tokens are still typed each time and are not stored.
- While messages arrive but are refused, readings clear after 2.5 seconds, bench control locks as before, and the screen says that E-STOP can still be sent.
- One wrong future time no longer blocks the session. Messages that keep advancing on an older time are accepted after 2 seconds, which is longer than the 1-second limit that locks bench control.

## Known limits

- The app cannot delete the original files. The operator must do that.
- Uninstalling the app or clearing its data removes the saved identity.
- Someone who controls the running app can still *use* the key while the app is open, but cannot copy it.
- The app still cannot send E-STOP after the connection itself is lost. The R12 E-stop stays the primary stop.

## Verification

See the handover entry for this phase. On 2026-12-24 `RoverTlsVaultTest` (2 tests) passed on the owner's phone with synthetic certificates, and the owner reports a second real rover connection without picking files. The new device test for refused telemetry was compiled, not run.

Rollback: revert this phase's change. The saved identity stays unused in Keystore until the app is uninstalled; there is no data migration.
