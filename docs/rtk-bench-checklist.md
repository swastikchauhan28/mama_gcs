# RTK bench observation checklist

**Status:** prepared 2026-12-05; no live check performed by this checklist. Use it only after a separately authorized, secured bench session. The Cube is currently unavailable. The [hardware record](hardware-integration.md), [Phase 262 receiver report](phase-262-report.md), and [Phase 266 decision](phase-266-report.md) explain the evidence limits.

## What this check can establish

The intended correction route is phone → paired T12 Bluetooth Classic remote → R12 → Cube TELEM1 → GPS receiver. The app can observe a selected Cube heartbeat, caster body bytes, validated RTCM, app-side `GPS_RTCM_DATA` writes, Cube GPS fix, and any GPS_RTK/GPS2_RTK messages the Cube emits. Those are separate observations. Neither Bluetooth pairing nor an app-side write proves the reverse radio path or receiver acceptance. A Cube-reported RTK FIX does not establish surveyed position accuracy.

Use the current app labels **RTK stream status**, **RTK diagnosis · current session**, and **Cube receiver RTK telemetry**. The log and stream counters are held only in the current app process; a new NTRIP attempt resets the log. Take privacy-reviewed notes before leaving the app if a comparison is needed. Do not save or share the caster URL, username, password, raw GGA/RTCM/MAVLink, coordinates or Bluetooth address.

## Before any physical session

1. Obtain separate approval for the exact passive or active check. Have the hardware owner identify the Cube, GPS receiver, selected radio pair and expected TELEM1 route. Record app version and a generic link label, without device addresses.
2. Have the hardware team secure the rover and physically disconnect motor/ESC outputs using its approved bench method. Keep it stationary. If the path or physical isolation cannot be confirmed, stop before connecting.
3. Use one NTRIP client/account session at a time for a comparable trial. Record network type and whether a provider outage is known, without account details. Do not change Cube/radio parameters, wiring, mission or motor state under this checklist.

## Stage A — passive receiver observation, NTRIP stopped

This stage needs separate authorization for the live link. It sends no corrections and should precede any active trial.

1. Confirm **NTRIP stopped**. Connect only the approved Bluetooth Classic Cube link. Observe **Bluetooth Connected** and a recent selected-Cube heartbeat. A paired radio alone is insufficient.
2. Read the Cube GPS fix and freshness. In **Cube receiver RTK telemetry**, note whether GPS_RTK (primary) or GPS2_RTK (secondary) appears. For each, note received count, report age/fresh or stale, receiver ID, raw health code, baseline rate and RTK satellites.
3. Recheck after about 15 seconds to see whether report count and age change. The panel calls a report stale after five seconds. A missing or stale report means only that a fresh message was not observed on this selected link; it does **not** diagnose a bad receiver. Do not interpret the raw health code without receiver-specific documentation.
4. Stop here and record “passive only.” Do not infer correction acceptance, RTK capability or accuracy from report presence.

## Stage B — optional active correction trial

Run only after separate authorization for NTRIP traffic and the correction send path, with the physical isolation above still confirmed. HTTP sends the caster password in cleartext; **VRS GGA** also shares rover position with that caster. The operator enters the private URL locally and chooses the app's session-only HTTP opt-in and GGA option. Do not copy the URL into notes. The Mission Planner request profile is optional and changes the declared client identity; record whether it was selected. Use the same mountpoint/profile for comparisons, without recording secret values. The NEAR provider previously delivered data only with GGA enabled in the owner's comparison; that observation does not establish every mountpoint's behavior.

1. Confirm a fresh selected-Cube heartbeat and fresh 3D-or-better Cube GPS before enabling VRS GGA. Start the NTRIP attempt in the app. If the app cannot obtain fresh GGA, stop rather than substituting phone GPS or guessed coordinates.
2. At start, roughly 30 seconds, 60 seconds, and 120 seconds, observe **NTRIP** status, **VRS GGA: on/off**, **Session** and **First caster data**, **Caster bytes this session** and **Caster input** bps, **Validated messages seen**, **Forwarded**, **Rejected**, **Validated RTCM forwarded** bps, **GGA writes**, Cube GPS fix/freshness/satellites/HDOP, and any GPS_RTK/GPS2_RTK report count/age/values. Keep the phone awake and app foreground; backgrounding closes NTRIP and Bluetooth without automatic reconnect.
3. Compare cumulative byte and frame counts between samples. A zero instantaneous bps value can occur between bursts; cumulative counts and event times show whether anything arrived. The app's rates average up to five seconds. The log samples every ten seconds and may miss a shorter event.
4. Stop NTRIP at the agreed endpoint or on link loss, stale GPS/GGA, unexpected status, input-limit stop, unsafe bench condition, or an operator request. Record the stop status and whether the caster or app ended the session. Do not attempt parameter changes or repeated live retries under this checklist.

## Interpret the observations without overclaiming

| Observation | What to check next |
| --- | --- |
| No fresh selected-Cube heartbeat, or no fresh GPS for a GGA trial | Stop the active trial. Check the approved telemetry path and GPS availability in a separately reviewed procedure. |
| Caster accepted; GGA writes zero when GGA was intended; no caster bytes | Check that VRS GGA was opted in and a fresh 3D-or-better Cube GPS was available. A connected socket alone does not mean correction data arrived. |
| Caster accepted and GGA writes increase, but **Caster bytes this session** stays zero | Check the provider/mountpoint/session status and network with the provider. The radio path cannot explain zero caster body bytes at the phone. Do not assume the precise provider cause. |
| Caster bytes rise, but validated frames stay zero or rejected frames rise | Investigate caster body format or corruption with synthetic fixtures/provider help. Do not send unvalidated bytes to the Cube. |
| Validated frames rise, but forwarded frames do not | Read the app's status for heartbeat, GPS/GGA, safety-limit or transport stop. Do not assume a receiver fault. |
| Forwarded frames rise, but GPS_RTK/GPS2_RTK is missing or stale | App-side writes are established; reverse radio delivery and receiver acceptance remain unknown. An absent receiver report may simply not be emitted. |
| Forwarded frames rise, receiver reports are fresh, Cube still reports RTK FLOAT | Preserve the timeline and raw receiver report values for a receiver-specific review. This combination alone cannot identify the FLOAT cause. |
| Cube reports RTK FIXED | Record the reported fix and its duration. Independently validate field accuracy before operational reliance. |

## Privacy-safe evidence sheet

Fill only the fields needed to compare the stages. Use local time with timezone (for example, IST) and elapsed session time because the phone clock can change. Leave unknown values as “unavailable”; do not replace them with zero.

| Field | Passive/start | +30 s | +60 s | +120 s/stop |
| --- | --- | --- | --- | --- |
| Local time / elapsed session time | | | | |
| App version; link type; request profile on/off | | | | |
| Selected heartbeat fresh?; Cube GPS fix/fresh? | | | | |
| NTRIP status; VRS GGA on/off; GGA writes | | | | |
| Caster accepted?; first byte delay; session end time | | | | |
| Caster bytes total; input bps | | | | |
| Validated / forwarded / rejected frames; output bps | | | | |
| GPS satellites / HDOP / age | | | | |
| GPS_RTK and GPS2_RTK count / age / receiver ID / raw health / baseline Hz / RTK satellites, if emitted | | | | |
| Stop reason or app event label | | | | |

**Exit:** mark the result as passive report observed, app-side correction flow observed, or inconclusive, with exact gaps. Do not call a bench result “physical RTK acceptance” without independent receiver and accuracy evidence. Any wiring, radio, Cube parameter, GPS configuration or motor test needs its own plan and approval.
