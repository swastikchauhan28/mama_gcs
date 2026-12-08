# Phase 273 — Full Plan shell visual check

## Goal and baseline

The owner approved a bounded full-app check of the Phase 271 Route and Phase 272 Field outline first actions in portrait, landscape and enlarged text, with a UI correction only if those actions were clipped or unreachable. Baseline HEAD was `eb9fe9eb2f3b5aa723a2b9ab06921dee6646571a` on 2026-12-08. Pre-existing Phase 250/253/recovery and output edits were unrelated and left untouched. AI model: GPT-6 family; exact build unavailable.

## Method and observations

The connected A059 USB phone booted normally and had no Android ANR or app error window at preflight. Mama GCS was launched from the home screen while disconnected. The installed `base.apk` SHA-256 matched the local Phase 272 debug APK exactly: `3B36C49A516EE9CF6AFAF792BDAD9DB25599FF3CD3EF7E39FFA13ADF231EB4DC`. No APK install, data clear, service connection, coordinate entry or save occurred in this phase.

- In the normal portrait app shell, Operate → Plan showed the empty Route `Add first waypoint` card above the loaded map, with the established `Add coordinates` action below. Selecting Field outline showed `Add first outline point` above the map and the established `Add outline coordinate` below. Both first actions were fully visible without scrolling, and the header/footer remained visible. Evidence: ignored `app/build/phase273-phone-20261208/plan-portrait.png` and `outline-portrait.png`.
- The phone was temporarily rotated to landscape. The wide Plan layout showed the Route `Add coordinates` and Field outline `Add outline coordinate` actions in its side panel, with the map, header and footer visible. The horizontal tab row showed a clipped trailing tab as a scroll affordance; it did not hide either first action. Evidence: `route-landscape.png` and `outline-landscape.png` in the same ignored directory.
- The system font scale was temporarily raised from 1.0 to 2.0 in portrait. Both first-action cards and buttons remained legible and reachable above the map. Tapping each opened its existing coordinate editor; the outline editor displayed both coordinate fields and Cancel/Add controls at 2x text. Each editor was cancelled without entering coordinates. UI then showed `0 points · 0 m · Local only` and `No unsaved changes`. Evidence: `route-large-text.png`, `outline-large-text.png`, `outline-dialog-large-text.png`, and local accessibility dumps in the same ignored directory.
- Original font scale `1.0`, auto-rotate `1` and user rotation `0` were restored and read back. The app remained focused, boot completed, and a final window check found no Android error dialog. Only Phase 273 temporary files on the phone were removed; local ignored screenshots remain.

## Decision and limits

No clipping or unreachable first action was observed in the approved scope, so no production source or test assertion was changed. A speculative layout change would add regression risk without a reproduced problem. This is a visual/device follow-up, so the offline JVM/build/lint gate was not rerun; Phase 272's gate is historical evidence, while the installed APK hash and screenshots establish which build was inspected now. The phone's UI reports no unsaved changes, but this phase did not independently compare encrypted saved-route bytes. It did not test a nonempty operator plan, actual field accuracy, Cube/RTK acceptance, map interaction, or tablet dimensions. Revisit if a specific device/text setting shows a clipped or unreachable control. There is no source rollback in this phase; the display settings were restored.

Status: the approved full-app Route and Field outline first-action visual check passed on this phone at normal portrait, landscape and 2x text. Source remains unchanged. The next safe check is an actual tablet-width review when available, or a separately approved physical field check with valid coordinates and a secured setup. The owner subsequently requested a scoped commit and push.
