# Mama GCS

Landscape-only Android ground control station for the Mama autonomous rover. It receives rover telemetry over Zenoh from the rover's ROS 2 system. Kotlin · Compose · Material 3 · Hilt · offline-first planning.

**Do not use this build to operate machinery.** Driving on the ground and the in-app emergency stop are locked. Bench control on Drive can arm and drive for wheels-off tests only; it starts locked and needs the rover command token ([Phase 357](docs/phase-357-bench-control.md)). Use an independently verified physical stop.

## Current state (Phase 356, 23 December 2026)

Start with the [current handover](docs/HANDOVER.md) for the latest evidence and open work, and the [hardware record](docs/hardware-integration.md) for answers already supplied about the rover. ArduPilot and MAVLink are no longer part of the intended system.

- **Secure Zenoh telemetry:** Systems → Secure TCP · Zenoh opens a manual telemetry session on port 7447 with mutual TLS and account sign-in. Certificates and credentials are entered for the session and are not saved. Monitoring can continue in the background with a notification. See [Phase 341](docs/phase-341-private-zenoh-receiver.md) and [Phase 351](docs/phase-351-zenoh-background-monitoring.md).
- **Rover reports:** Operate, Map, Drive and Robot Health show recent reported values and clear them when stale. The map point is an unverified report: GPS source age and physical position are not established. Battery is unavailable. See [Phase 352](docs/phase-352-zenoh-operate-map.md).
- **Calibration:** Vehicle configuration → Calibration has a four-direction heading check, and compass calibration once the rover software supports it. See [Phase 366](docs/phase-366-compass-calibration.md).
- **New rover commands:** Bench control can clear an E-stop, set a target before arming, and shows why the rover will not move. See [Phase 367](docs/phase-367-new-rover-commands.md). It can also upload the current plan and run it as a mission. See [Phase 368](docs/phase-368-missions.md).
- **Operator tools:** Analyze tools has a message inspector, live charts, link quality and an event log. Vehicle configuration shows sensors, the remote, faults and limits, read-only. See [Phase 361](docs/phase-361-operator-ui.md).
- **T12 Bluetooth:** a receive-only link to a paired T12 that counts serial bytes. It does not decode rover data. Only one of T12 and Zenoh can be open at a time. See [Phase 344](docs/phase-344-rover-connection-choice.md).
- **NTRIP:** receives and validates RTCM corrections from a caster. Delivery to the rover is unavailable until the rover's correction format is confirmed. See [Phase 334](docs/phase-334-legacy-removal.md).
- **Rover software status:** a manual, mutual-TLS `stack_status` check on port 5766. It cannot start or stop anything. See [Phase 335](docs/phase-335-mtls-client.md).
- **Local planning:** routes, field outlines, coverage previews, GeoJSON/GPX exchange and offline field maps. Nothing is uploaded to the rover. See the [mission-planning walkthrough](docs/mission-planning-walkthrough.md).

Robot health is in the menu and shows the current Zenoh report. The older MAVLink, UDP, TCP, BLE, Bluetooth Classic, VESC, parameter-review and health-history code was removed in [Phase 356](docs/phase-356-remove-unreachable-code.md). Some MAVLink-shaped data types remain until a later phase.

## Historical feature record (before the Zenoh migration)

The entries below describe earlier phases, including ArduPilot, Cube and MAVLink features that the app no longer starts. They are kept as history. Where they differ from the current state above, the current state applies.

### Earlier software change: local waypoint jump (Phase 140)

**Plan → Route** can jump to a numbered waypoint in the current draft and highlight its row without changing the route. The number is checked against the current waypoint count; the keyboard's Done action also jumps on short screens. The focused 250-point emulator check passed at enlarged text. This is local navigation, not a mission upload or rover command. See [Phase 140](docs/phase-140-report.md).

### Previous change: home-marker legibility (Phases 52–53)

The offline map's local H icon was enlarged and its Android test now checks rendered purple/white marker pixels, not only map-layer presence. JVM/build/lint checks passed in Phase 52; the focused Android test and visual screenshot review subsequently passed on a disposable offline-map emulator in [Phase 53](docs/phase-53-report.md). Earlier emulator System UI failures remain recorded. No telemetry or control behavior changed. See [Phase 52](docs/phase-52-report.md).

### Earlier change: software-only lint cleanup (Phase 51)

Four source-level lint findings were fixed without changing runtime data flow: Compose optional `modifier` order on three screens and use of the existing KTX bitmap helper for the home marker. Fresh lint fell from 32 to 28 warnings with no errors; dependency/toolchain and permission/debug-config warnings remain for separate review. See [Phase 51](docs/phase-51-report.md). The physical Cube heartbeat path is still unresolved.

### Previous change: radio-only MAVLink diagnosis (Phase 50)

The receive parser now checks MAVLink 1/2 `RADIO_STATUS (109)` with its own CRC and keeps a bounded, session-memory radio observation. The decoder shows count, receipt age, source and device-specific raw fields. It never routes this message into vehicle state, selects an autopilot, satisfies Cube heartbeat/RC gates or adds it to exported reports. The Classic checklist explicitly says Cube telemetry remains unconfirmed when only radio status is valid. See the [Phase 50 report](docs/phase-50-report.md); physical T12/R12/Cube acceptance remains open.

### Previous UI change: Classic telemetry-stream diagnosis (Phase 48)

**Application settings → Bluetooth / HC-05** now adds a short stream-diagnosis card only when fresh Classic bytes arrive but no supported MAVLink message validates. It distinguishes no MAVLink start-byte candidates, rejected frame candidates, unverified unsupported-ID candidates, and no more-specific validated-frame evidence. The card names safe next checks and explicitly does not identify a wrong baud, receiver UART, TX/RX wiring or electrical fault. It changes no parser, transport, configuration, persistence or control behavior. See the [Phase 48 report](docs/phase-48-report.md).

### Previous UI change: simpler Classic connection explanation (Phase 47)

**Application settings → Bluetooth / HC-05** now puts a one-sentence plain-language explanation above its detailed receive checklist. It uses the existing connection stage only and does not change telemetry decoding, hardware settings or control availability. The [Phase 47 report](docs/phase-47-report.md) records fresh JVM/build/lint checks and the still-pending visual run after a disposable emulator System UI ANR. Hardware acceptance is also pending.

### Previous application change: Classic RC receive evidence (Phase 45)

**Application settings → Bluetooth / HC-05** now distinguishes fresh selected-autopilot `RC_CHANNELS` receipt from generic measurement messages, and the explicit Classic evidence report includes the same yes/no observation. It requires the existing current-session heartbeat, source selection and five-second receipt window; it does not prove stick movement, physical SBUS wiring or safe operation. See the [Phase 45 report](docs/phase-45-report.md). The latest supplied bench stream still has bytes but no validated supported MAVLink, so physical RC acceptance remains open.

The [Phase 46 visual check](docs/phase-46-report.md) passed the focused synthetic Classic checklist UI fixture and inspected light/dark top/bottom views on a disposable emulator. Earlier System UI ANRs and the absence of a current physical Cube receive test remain separate gaps.

### Previous documentation delivery: project handover and verification baseline (Phase 44)

Start with the [project instructions](AGENTS.md) and [current handover](docs/HANDOVER.md). The [decision log](docs/DECISIONS.md), [testing and release checklist](docs/TESTING.md), and [rollback guidance](docs/ROLLBACK.md) apply the user's *Defend What You Ship* workflow without changing the app. See the [Phase 44 scope and checks](docs/phase-44-report.md). This documentation baseline is not a production-release or hardware-safety approval.

### Previous application delivery: read-only RC input activity check (Phase 43)

**Analyze telemetry → RC & PWM → RC input activity check** records screen-observed minimum/maximum/span values for up to 18 reported RC channels after an explicit start. It requires fresh selected-autopilot heartbeat and RC telemetry, interrupts on stale data or session/source changes, and labels stopped ranges as historical. It is local to the page, sends no commands and performs no calibration or motor mapping. See [scope and validation](docs/phase-43-report.md). Missing or undecodable telemetry still needs hardware-path diagnosis before this check can start.

### Previous delivery: serial byte-signature diagnosis (Phase 42)

Phase 42 adds session-local counts of raw `0xFE` and `0xFD` bytes to **Analyze telemetry → Link & messages** and the explicit evidence reports. These are possible MAVLink 1/2 start markers, not verified frames. The app now gives separate guidance when bytes arrive with no markers versus markers but no validated supported messages. It stores no raw bytes, changes no radio/Cube settings and sends no commands. See [scope and validation](docs/phase-42-report.md).

### Previous delivery: Classic serial decoder diagnosis (Phase 41)

Phase 41 separates recent Classic serial bytes from recently validated MAVLink in the HC-05 connection check. The photographed case of incoming bytes with zero decoded messages now reads **BYTES ARRIVING · MAVLINK NOT CONFIRMED**, and unsupported IDs are labelled unverified candidates. The incremental parser rescans after an unverified unsupported-ID candidate so its claimed length cannot conceal a later valid supported frame. This does not identify the serial protocol or change vehicle parameters. See [scope and validation](docs/phase-41-report.md).

Phase 40 adds **Bluetooth / HC-05 → Capture Classic evidence** for the actual T12/R12/Cube phone path. While an open Classic session is present, it freezes the current receive-checklist stage and bounded decoder counters without transmitting anything. Disconnect every telemetry link before reviewing and explicitly saving the text file. Paired-device names/addresses, MAVLink bytes/payloads, coordinates and accounts are excluded; the snapshot is not a radio trace, vehicle identity or proof of rover control. See [scope and validation](docs/phase-40-report.md).

Phase 39 adds **Bluetooth / BLE → Capture BLE profile**. Capture a bounded, frozen list of discovered eligible receive UUIDs, instance numbers and the app's notify/indicate method without subscribing. Disconnect all telemetry links before reviewing and explicitly saving it as text. Device names, addresses and payloads are excluded; the snapshot is memory-only until saved and is not a full GATT inventory, protocol verification or remote identity. See [scope and validation](docs/phase-39-report.md).

Phase 38 changes a receive-characteristic tap into an explicit review of the device label, service/characteristic UUIDs, instance numbers and notify/indicate method. **Start receive** applies only to that successful GATT connection; disconnects, reconnects, competing links, backgrounding and changed receive options discard the pending choice. The ViewModel and transport recheck it before subscription. Remote-only stability tests need no subscription, and confirmation does not verify a characteristic's protocol or authorize rover commands. See [scope and validation](docs/phase-38-report.md).

Phase 37 adds a **BLE connection check** at the top of Bluetooth / BLE. It separates GATT connection, completed subscription, recent notification bytes, recent supported MAVLink decoding and a fresh accepted autopilot heartbeat, with guidance for the first missing stage. Remote-only stability testing remains available without the R12/Cube; old sessions and other transports cannot supply current BLE evidence. The panel starts no subscriptions or commands. See [scope and validation](docs/phase-37-report.md).

Phase 36 adds **Application settings → Bluetooth / BLE → Prepare stability report**. Once BLE is disconnected and history has finished saving, preview and explicitly export up to 20 saved stability results through Android's document picker. The frozen report includes timestamps, durations, outcomes and fixed reason categories; device identifiers, arbitrary errors and payloads are excluded. No automatic sharing, remote connection or command is added. See [scope and validation](docs/phase-36-report.md).

Phases 32–35 add foreground BLE connection counters, a ten-minute continuity test, local result history and recovery of interrupted tests. Physical T12_485 testing passed ten-minute continuity, manual/background stop and process-restart recovery; deliberate remote power-loss remains unverified. These checks do not establish Cube/R12 reception or rover control. See [phone validation](docs/ble-stability-validation-2026-10-15.md).

Phase 31 passively decodes **HOME_POSITION** from the selected autopilot over the existing MAVLink 1/2 receivers. **All telemetry → Reported home** shows coordinates, MSL altitude and observation age; a purple **H** marker appears on maps only with current-session evidence and a fresh heartbeat. Home is retained metadata, not a continuously refreshed position or the phone's location. Disconnect hides the marker, reconnect clears the observation, and invalid coordinate replacements clear the old marker. No Set Home, Return, message request, automatic camera movement or command permission is added. See [scope and validation](docs/phase-31-report.md).

Phase 30 adds **Application settings → Maps → Map appearance**: Streets, Satellite, or Satellite with labels. The device-local choice is shared by Operate, Map and Plan and survives app recreation. Existing builds default to Streets. Online loading still requires the configured MapTiler key, account access and internet; imagery is not live obstacle or safe-route evidence. No offline downloads or vehicle commands are added. See [scope and validation](docs/phase-30-report.md).

Phase 29 adds **Analyze tools → Message inspector**. Search the app's supported message types by name/ID, filter to observed types, and inspect decoded MAVLink 1/2 counts, accepted/ignored counts and separate last-decoded/last-accepted ages. The list is bounded, memory-only and reset with each receive session; disconnected data is explicitly historical. No message-rate requests, payload logging, vehicle commands or safety approval are added. See [scope and validation](docs/phase-29-report.md).

Phase 28 adds **Application settings → Bluetooth / HC-05 → HC-05 connection check**. It separates an open Bluetooth socket, recent serial bytes, a fresh autopilot heartbeat and recent measurement-message groups, with guidance for the first missing stage. Evidence must belong to the active Classic session and expires on screen; socket connection alone never means Cube telemetry or control is verified. No commands, stream-rate requests, parameter changes or automatic reconnect are added. See [scope, testing and the manual walkthrough](docs/phase-28-report.md).

Phase 27 adds an **8 km/h observed-speed monitor** to Operate/Map, Drive and All telemetry. It shows km/h, warns above the operator's maximum, and hides stale or invalid readings using independent heartbeat and speed freshness checks. This is a display warning only: no automatic braking, actual speed limiting, parameter changes or drive unlocking. See [scope and validation](docs/phase-27-report.md).

Phase 26 adds a **Plan → Review → Travel-time estimate** calculator. Enter 0.01–8 km/h (the operator's stated maximum, used only as a calculator bound) to see total and per-leg constant-speed estimates for the current local draft. No speed is preselected or copied from the Cube. Editing/reordering points recalculates results; invalid input hides them. The input is screen-local and is not saved/exported with routes or sent to hardware. Stops, turns, terrain, obstacles and equipment work are excluded; this is not a mission ETA, speed limiter or safety approval. The mission editor now has explicit theme surface/content colours. See [scope and validation](docs/phase-26-report.md).

Phase 25 adds **Rover configuration → Parameter file → Hardware summary → Prepare hardware report**. Preview a frozen text report of the current file's selected hardware fields, source lines, fingerprint and outstanding hardware-team questions, then explicitly save through Android's document picker. Reference files and UI filters are excluded. Configuration values are included: review before sharing. No automatic sharing, live parameter reads/writes, hardware approval or command unlocking is introduced. See the [scope and validation](docs/phase-25-report.md).

Phase 24 adds **Rover configuration → Parameter file → Hardware summary** after a local import. Review logical output functions/ranges/reversals, serial protocol codes, remote-input mapping, and selected motor, speed and failsafe fields with original value text and source lines. Limited ArduPilot reference labels never confirm installed firmware, actual wiring, safe stopping or speed enforcement. Missing and unknown values remain explicit; the summary uses only the current imported file, not the comparison reference or live telemetry. Nothing is uploaded and controls remain locked. See the [scope and validation](docs/phase-24-report.md).

Phase 23 adds **Rover configuration → Autopilot info**. If the selected autopilot sends `AUTOPILOT_VERSION`, the app displays its reported firmware version/release type and raw middleware, OS, board, vendor and product fields. Disconnected metadata is explicitly historical; reconnect clears it. This receiver does not request the message, install firmware, authenticate hardware or unlock commands. Hardware UIDs and capability flags are not retained. See the [scope and validation](docs/phase-23-report.md).

Phase 22 adds **Rover configuration → Parameter file → Compare with reference file**. Review exact value-text changes, entries present in only one file, and unchanged entries with source line numbers and both file fingerprints. Search and category filters apply to the comparison. Imports and comparison stay in memory; failures retain the prior review. No merge, parameter upload, numeric/firmware interpretation or safety approval is provided. See the [comparison workflow and validation](docs/phase-22-report.md).

Phase 21 adds **Analyze tools → RC & PWM** for autopilot-reported `RC_CHANNELS` inputs and `SERVO_OUTPUT_RAW` outputs. It shows numbered raw values, device-scale RSSI and independently aged output ports, hides stale/disconnected values, and resets samples on a new session. No calibration, channel-to-motor assignment, rate request or command is sent. The report export includes sample receipt times only, not RC/PWM values. See the [monitor scope and validation](docs/phase-21-report.md).

Phase 20 adds **Analyze tools → Link & messages → Prepare telemetry report**. Preview and explicitly save a frozen UTF-8 text snapshot of session state, decoder/version counters, protocol source IDs and sample receipt times. Coordinates, device addresses, names, account data, parameters and raw messages are excluded. The report does not verify wiring, safety or command capability. See the [report workflow and validation](docs/phase-20-report.md).

Phase 19 extends the shared UDP/BLE/Classic receiver to the supported MAVLink 1 telemetry subset alongside MAVLink 2, with automatic per-frame detection and separate decoded-version counters. Source selection, CRC checks and signed-packet rejection remain in place. This is not confirmation of the Skydroid remote's phone interface, a new SBUS decoder or vehicle-command support. See the [compatibility report](docs/phase-19-report.md).

Phase 18 adds **Rover configuration → Parameter file**: bounded, local-only import of two-column ArduPilot text exports, raw-value search, hardware-relevant categories, line numbers and a file fingerprint. Invalid replacements retain the previous review. This does not download or write live parameters, certify hardware settings or unlock controls. See the [review workflow and validation report](docs/phase-18-report.md).

Phase 17 adds **Application settings → Bluetooth / HC-05** for manually selected, already-paired Bluetooth Classic SPP devices. It receives bytes through secure RFCOMM into the existing MAVLink parser and dashboard, with cancellation, connection timeout, receive diagnostics, foreground-only ownership and exclusive UDP/BLE/Classic sessions. Phase 240 adds only explicitly started RTCM correction writes as MAVLink message 233; vehicle commands remain unavailable. The reverse T12/R12-to-Cube correction route is unverified. See the [Phase 17](docs/phase-17-report.md) and [Phase 240](docs/phase-240-report.md) reports.

The expanded agricultural specification uses incremental acceptance. The current hardware-independent delivery is local mission planning with recovery of unsaved edits, GeoJSON and GPX route-file exchange, a separate on-device route library, structural review, map-based waypoint editing, and an optional local outline that checks waypoint positions and straight draft segments. GPX contains route waypoints only; use GeoJSON to retain Mama GCS's local outline. Phase 8 VESC telemetry groundwork remains pending verification of the Bluetooth module and telemetry path; Phase 8a adds BLE advertisement discovery only to help identify that module. Spray and hydraulic adapters also await hardware details. Mission transfer/execution and vehicle commands remain disabled.

Phase 12 adds read-only ArduPilot Rover `VFR_HUD` instruments (ground speed, heading, throttle, altitude, and climb rate); see the [Phase 12 report](docs/phase-12-report.md). Phase 13 adds runtime BLE GATT inspection and a selectable notify/indicate MAVLink byte receiver; see the [Phase 13 report](docs/phase-13-report.md). Commands remain disabled, and VESC telemetry still needs its own validated route and decoder.

Phase 14 fixes BLE receive selection, adds notification/byte counters and explicit cancel/reconnect states, and enforces exclusive UDP/BLE session ownership below the UI. It also corrects `VFR_HUD` wire offsets and restores truncated MAVLink 2 trailing zeros after CRC validation. See the [reliability report and phone acceptance checklist](docs/phase-14-report.md). These are software changes, not proof of compatibility with the installed BLE radio; physical acceptance remains pending.

Phase 15 adds shared, memory-only MAVLink decoder counters to Diagnostics and the BLE screen: input chunks/bytes, decoded/accepted messages, source-filtered messages, checksum/payload errors, unsupported IDs/flags, and signed candidates rejected by policy. Counters survive disconnect as clearly labeled last-session history and reset on the next receive session. They are not packet-loss measurements, authentication, or a health verdict. See the [Phase 15 report](docs/phase-15-report.md).

Phase 16 adds first-run local administrator setup, sign-in, administrator-created Operator/Viewer accounts, enable/disable controls, expiring in-memory sessions, login throttling and an encrypted device-local audit/account store. Password verifiers are salted PBKDF2-HMAC-SHA256; the database uses AES-GCM with an Android Keystore key. Only authenticated admins can change the saved UDP peer. This is not cloud identity, trusted vehicle pairing, tamper-evident auditing, or authorization for vehicle commands. See [security boundaries](docs/security.md) and the [Phase 16 report](docs/phase-16-report.md).

Phase 16a adds **Systems → Admin → Change password**, requiring the current password and a fresh sign-in afterward. Session expiry now updates the UI automatically and on return from device sleep. Logout revokes access even when its audit write fails; failed login persistence cannot issue a session. Saved UDP peers change only after authorization, audit and persistence succeed. Existing account files retain their version-1 format. See the [Phase 16a report](docs/phase-16a-report.md) for validation and remaining account recovery work.

- QGroundControl-inspired rover-station design with daylight as the new-install default plus Dark and System themes. It uses original local icons and rover-specific language rather than aircraft actions.
- A full-screen, map-first Operate workspace provides compact Plan, Drive and Systems shortcuts, rover instruments and a persistent physical-safety warning. Plan separates Route, Field outline and Review; Rover configuration, Analyze tools and Application settings use responsive category sidebars or portrait chips. See the [rover station UI](docs/rover-station-ui.md) and [requirements matrix](docs/operator-ui-design.md).
- Nullable/UNKNOWN subsystem models and read-only integration contracts. No invented telemetry, safe actuator state, health verdict, or controller/nozzle inventory.
- Disabled, explicitly unavailable emergency stop and hardware actions. Navigation and persistent local theme settings work; vehicle selection explains that pairing is unavailable.
- Device-local account authentication and bounded encrypted account/audit storage, with administrator-only account provisioning and UDP endpoint changes. It does not authenticate a vehicle or authorize a control command.
- A saved UDP peer endpoint, a user-selected BLE GATT notification receiver and a paired Classic SPP receiver, each with explicit open/close controls and no background auto-connect. Only one can own the telemetry session. MAVLink sessions select the first valid autopilot HEARTBEAT system/component pair, ignore competing identities, and mark vehicle state degraded after heartbeat timeout. UDP filters its configured peer; Bluetooth data uses the same MAVLink decoder.
- Incremental MAVLink 1/2 framing and CRC/payload validation for HEARTBEAT, GPS_RAW_INT, GLOBAL_POSITION_INT, ATTITUDE, VFR_HUD, SYS_STATUS, BATTERY_STATUS, STATUSTEXT, RC_CHANNELS, SERVO_OUTPUT_RAW and the implemented AUTOPILOT_VERSION fields. Version 1 requires exact base payload lengths; version 2 supports truncated trailing zeros and the implemented extension subset. Unsigned packets update source-specific state and receive times; signed frames are rejected because no signing-key verifier is provisioned. CRC and fixed-peer filtering are not authentication.
- Operate shows the last reported warning/error `STATUSTEXT` (severity 0–4) from the selected autopilot and the count of retained warning reports, including repeats, among the last 50 messages. Diagnostics shows the retained messages with a warnings-only filter, local text search and clear labels for live and historical sessions. Search and filter do not change the retained list. The text, severity and report count are telemetry reports, not independently verified active faults or a safety verdict; disconnected state hides the Operate banner, and a new receive session clears old messages. See [Phase 188](docs/phase-188-report.md), [Phase 189](docs/phase-189-report.md), [Phase 191](docs/phase-191-report.md) and [Phase 192](docs/phase-192-report.md).
- Read-only health evidence labels MAVLink link, GPS, battery, and autopilot sensor data as not received, reported, or protocol-reported issue. Operational readiness remains **NOT ASSESSED** until a vehicle-specific health profile, hardware limits, expected telemetry rates, and validated subsystem routes are provisioned.
- Systems → Robot health adds a phone-connected overview, session timeline, and encrypted phone-local incident history. History keeps up to 2,000 fixed-category events for 30 days while the phone app observes a rover session; a confirmed CSV export is plaintext. It records no raw telemetry or coordinates and cannot monitor a disconnected rover or prove a physical fault. See [Phase 288](docs/phase-288-report.md) and [Phase 289](docs/phase-289-report.md).
- Map and dashboard draw the current GLOBAL_POSITION_INT coordinate, heading marker, and a bounded track over a MapTiler vector basemap after at least 0.5 m of reported movement. Center and follow controls are functional; a user pan disables following. Track data is cleared at a new telemetry session and is not persisted.
- Drive admission now has a pure fail-closed checklist for operator authentication/permission, provisioned and authenticated vehicle identity, fresh heartbeat/telemetry, approved vehicle safety profile, validated command path, physical emergency stop, tested link-loss failsafe, allowed mode/arming conditions, and active deadman lease. No UI can mark those conditions verified, and no command sender exists yet.
- A pure VESC telemetry reducer accepts decoded measurements only for a provisioned controller inventory, keeps mechanical RPM distinct from electrical RPM, rejects non-finite/out-of-order readings, and removes stale measurements after a profile-defined timeout. It is not connected to a socket, CAN bus, UART, MAVLink stream, or the live vehicle state yet.
- Systems → BLE MAVLink scans advertisements, lets the operator inspect GATT notification characteristics and start a receive-only MAVLink session from a selected characteristic. HC-05 / Classic has a separate paired-device SPP receiver. Neither link sends vehicle commands or parses VESC telemetry. See the [Phase 13 report](docs/phase-13-report.md) and [Phase 17 report](docs/phase-17-report.md).
- TCP / Wi-Fi and the manually selected Bluetooth Classic session can optionally forward validated RTCM3 corrections from an operator-entered NTRIP URL as MAVLink `GPS_RTCM_DATA` (233) on that active vehicle link. The URL prompt masks credentials and does not save them. HTTPS validates the caster certificate; HTTP requires a conspicuous opt-in each session and exposes credentials on the network. Optional VRS GGA sends only fresh selected-source Cube GPS position to the caster. Generic MAVLink commands and UDP/BLE correction injection remain unavailable. A sent counter is not proof of an RTK fix or a reverse T12/R12 radio path. See the [Phase 239](docs/phase-239-report.md) and [Phase 240](docs/phase-240-report.md) reports.
- The Bluetooth Classic and TCP RTK screens also show session-only input and forwarded RTCM rates, validated message-type counts, observed constellation groups and any verified reference-station ID. They do not decode a base position or show its map; see [Phase 256](docs/phase-256-report.md).
- Systems → Rover JSON bridge is a separate receive-only diagnostic for the user-described port 5765 plain TCP feed. It requires a manually entered local IPv4 address, validates bounded telemetry lines and shows only fresh, unverified observations. It sends no commands or corrections and does not change the MAVLink vehicle state or NTRIP screens. The deployed bridge and endpoint security are unverified; see [Phase 307](docs/phase-307-rover-json-telemetry.md).
- Systems → Rover software status sends a single, manual `stack_status` request to local port 5766 and displays the watchdog's unverified process report briefly. It cannot start, stop, arm or drive the rover. The installed watchdog and endpoint security remain unverified; see [Phase 309](docs/phase-309-watchdog-status-screen.md).
- Plan supports a named local draft of up to 250 coordinate waypoints, map long-press with confirmation, tap-to-edit numbered route points, manual coordinate entry, list-based edit/reorder/remove, route preview, fit-to-draft, explicit save and bounded GeoJSON/GPX import/export. Route-list removal asks for confirmation and identifies the selected point. Imported routes are previewed before replacing the working draft. A separate recovery copy is saved after edits and restored after process recreation; Save draft commits the route and clears recovery atomically. Orange draft markers/line are separate from live vehicle telemetry; the displayed distance is a surface straight-line estimate, not route feasibility or terrain validation. Draft editing and storage work without a vehicle or internet; online basemaps need network access, while a previously saved OpenFreeMap field pack can be viewed offline.

Opening a configured UDP socket starts the receive session and accepts datagrams only from the configured peer. A CRC-valid unsigned HEARTBEAT from an autopilot component establishes liveness; the pinned system/component source gates telemetry updates. Receive timestamps are displayed with measurements; protocol liveness and CRC do not authenticate the sender. No MAVLink commands are sent.

**Do not use this build to operate machinery.** The emergency-stop button cannot command or confirm a physical stop. Use the independent physical safety system.

## Architecture

Current rover data path: rover ROS 2 bridge → `rover/v1/telemetry` over mutual-TLS Zenoh → bounded parser → in-memory session state → labelled reports on screen. It does not feed `VehicleState`, saved plans or the Drive safety gate. Descriptions below of rover markers, heartbeats and MAVLink sessions are historical; that code is mostly removed.

The map hides the rover marker, heading and track when position is missing or older than the app's five-second diagnostic window, even while heartbeats continue; the operation map labels stale position. This window is not a validated hardware rate or safety threshold. Heartbeat and map-position expiry use monotonic elapsed time; other age displays may still use wall-clock timestamps. See [Phase 92](docs/phase-92-report.md) and [Phase 93](docs/phase-93-report.md).

Plan → Coverage provides an offline field coverage preview from the current field outline, tool working width and overlap percentage. Choose north/south or east/west passes; the diagram shows ideal tool strips and areas outside them. It is a volatile preview with bounded geometry, not a saved/uploaded route or proof of worked soil. Turns, obstacles and tool tracking are not planned. See [Phase 76](docs/phase-76-report.md) for limits and verification.

An optional headland width reserves a band inside the field boundary and clips main-area passes conservatively away from it. The amber band is not itself planned or worked; no turns are generated. See [Phase 77](docs/phase-77-report.md).

The preview also samples a bounded grid to estimate the reserved-headland and unplanned-main areas. Cell dimensions are shown: small gaps can be missed and the estimates do not prove physical coverage. See [Phase 78](docs/phase-78-report.md).

Modeled-area ranges additionally count uncertain grid cells conservatively. They may be wide and exclude physical positioning, implement and soil uncertainties; see [Phase 79](docs/phase-79-report.md).

Coverage → Compare directions presents north/south and east/west previews with the same local settings; neither option is automatically selected or saved. See [Phase 80](docs/phase-80-report.md).

Either successful comparison can be shown as separate cyan pass centerlines on the local planning map. This transient map overlay is not a route or a guarantee of physical coverage; date-line-crossing outlines are unavailable for map overlay. See [Phase 81](docs/phase-81-report.md).

An optional assumed sideways error per pass adds an ideal-spacing overlap margin to the direction comparison. Blank means unknown. The margin assumes neighboring passes drift apart by the entered amount each; it does not change the preview or guarantee physical coverage, and it does not assess turns, edges or implement behavior. See [Phase 89](docs/phase-89-report.md).

An optional desired extra margin and assumed sideways error can show an advisory minimum ideal overlap, rounded upward to 0.01 percentage point; results above the planner's 80% limit are flagged. This does not change settings or guarantee worked soil. See [Phase 91](docs/phase-91-report.md).

On the portrait coverage map, open **Map controls** to fit or navigate, then hide them to see more of the field. The single-preview setting and comparison direction selected for the map are labeled separately. See [Phase 83](docs/phase-83-report.md).

The portrait preview places its legend and collapsed control button outside the map, including at enlarged text sizes. See [Phase 85](docs/phase-85-report.md).

The selected coverage map also marks sampled main-field gap centers in magenta. Dots can merge or extend past the outline. They are grid samples, not exact gap boundaries or proof of worked soil; narrow gaps can be missed. See [Phase 86](docs/phase-86-report.md).

```text
presentation/    stateless Compose screens/components, navigation, design system
                lifecycle-aware Dashboard/Settings ViewModels
domain/          immutable models, repository contracts, use cases
core/            command outcomes/errors, pure authorization policy
data/            settings and local mission draft DataStore, Zenoh receive
                transport, T12 serial, NTRIP, rover software status
di/              Hilt bindings
```

Active flow: `repository → Flow/StateFlow → use case/ViewModel → Compose`.
Theme updates use `UI → ViewModel → use case → SettingsRepository → DataStore`.
UI code accesses platform transport only through presentation ViewModels; the domain layer has no Android/Compose dependencies. Subsystem contracts remain separate from their future adapters; a VESC transport is not assumed to be MAVLink. Application vehicle identity is separate from MAVLink system/component IDs. The current repository has one active vehicle state; multi-vehicle selection/session management is deferred.

## Build and run

Keep the existing toolchain: AGP 8.13.2, Gradle 8.13, Kotlin 2.1.0, compile/target SDK 36, min SDK 30 (Android 11), JVM target 17. The app can no longer be installed or updated on Android 8–10 devices; check the operator device's Android version before distributing an update. Use Android Studio's bundled JDK or a compatible installed JDK and an installed Android SDK 36. Set your own `sdk.dir` in ignored `local.properties` if needed.

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:assembleDebugAndroidTest
# Full acceptance suite: use a disposable emulator with English system UI.
# Verify its serial with adb devices; do not target a phone containing user data.
$env:ANDROID_SERIAL='emulator-5554'
.\gradlew.bat :app:connectedDebugAndroidTest --max-workers=2 --console=plain
```

The document-picker test uses Android's local Downloads provider for temporary GeoJSON/GPX files and removes only its uniquely named files. The tested emulator is Android 14 / API 34. Gradle connected tests may reinstall/uninstall the app; do not use this task to test an operator's populated phone. See the [expanded acceptance report](docs/test-report-2026-10-08.md) for verified coverage and remaining hardware checks.

Open the project in Android Studio, sync, select a device and run `app`. MapLibre basemaps require a MapTiler key in ignored `local.properties`; see [MapLibre and MapTiler setup](docs/maplibre-maptiler.md). The optional Google streets, satellite and hybrid choices require `GOOGLE_MAPS_API_KEY` in ignored `local.properties` (or the build environment), an enabled Maps SDK for Android in a billed Google Cloud project, and an Android-restricted key for package `com.mamadrones.gcs` and the installed APK's signing certificate. Select the provider in Application settings → Maps. Google map content needs network and Google Play services; map imagery is context, not a rover safety or field-coverage measurement. See [Phase 229](docs/phase-229-report.md). The remaining foundation can open without a vehicle or login. Systems → Settings selects Dark, Light or System; the choice survives process restart. The top connection shortcut opens the same settings screen. Units are currently metric only.

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
Unit test report: `app/build/reports/tests/testDebugUnitTest/index.html`.
Lint report: `app/build/reports/lint-results-debug.html`.

Runtime dependencies include AndroidX Preferences DataStore 1.1.1, MapLibre Native 13.7.1, Google Maps SDK for Android 20.1.0, and OkHttp 4.12.0 for the app-specific MapLibre User-Agent. Test-only Compose UI testing libraries remain aligned with Compose 1.9.0. Room, crypto libraries and new protocol libraries are deliberately not added for unimplemented features.

## Boundaries and next phases

This section and the numbered list below predate the Zenoh migration. Use the [handover](docs/HANDOVER.md) for current next steps.

OpenFreeMap field packs can be saved and viewed offline within the configured size and tile limits; see [Phase 245](docs/phase-245-report.md). Google Maps offline packs are not implemented. There is no bundled telemetry simulator, real actuator control, trusted vehicle pairing, tamper-evident audit trail, configured hardware-health evaluation or mission protocol. The operator-started Bluetooth Classic Cube/NTRIP session uses a connected-device foreground service while the app is backgrounded; it does not auto-reconnect after process death. UDP, TCP and BLE do not yet use that service. The VESC reducer is not a live integration; the Drive safety evaluator is groundwork only, its evidence is not connected to hardware-backed providers, and all drive commands remain disabled. Online basemaps require network access and the selected provider's configured key; Google Maps also requires Google Play services and a billed Cloud project. Raw UDP packet counts are available only while an explicitly configured socket is open; they are not vehicle telemetry or link health.

See [Phase 1 report](docs/phase-1-report.md), [Phase 2 report](docs/phase-2-report.md), [Phase 3 report](docs/phase-3-report.md), [Phase 4 report](docs/phase-4-report.md), [Phase 5 report](docs/phase-5-report.md), [Phase 6 report](docs/phase-6-report.md), [Phase 7 report](docs/phase-7-report.md), [Phase 8 groundwork report](docs/phase-8-report.md), and [Phase 8a BLE discovery report](docs/phase-8a-report.md) for implementation scope and validation. For a repeatable physical-phone test with ArduPilot Rover SITL under WSL2, use the [SITL phone telemetry guide](docs/sitl-phone-telemetry.md). Review [security boundaries](docs/security.md) and [hardware integration gates](docs/hardware-integration.md) before enabling integrations.

The [local mission planning report](docs/phase-11a-report.md), [recovery report](docs/phase-11b-report.md), [GeoJSON exchange report](docs/phase-11c-report.md), [local mission library report](docs/phase-11d-report.md), [route-review report](docs/phase-11e-report.md), [reference-geofence report](docs/phase-11f-report.md), [route-boundary report](docs/phase-11g-report.md), [GPX exchange report](docs/phase-11h-report.md) and [map waypoint editing report](docs/phase-11i-report.md) describe the hardware-independent work advanced while Phases 8-10 await integration facts. In Plan, use **Add coordinates** or long-press a loaded map, confirm each waypoint, tap a numbered orange point to edit it, reorder as needed, and press **Save draft**. Unsaved edits are recovered after app process recreation; they remain marked unsaved until explicitly saved. **Import route file** previews a bounded GeoJSON or GPX route before replacing the working draft. GeoJSON preserves the local outline; GPX is a standard route-point interchange and contains no Mama GCS boundary metadata. **Export GeoJSON** or **Export GPX** writes the current working route through Android's document picker. The device-local reference polygon checks waypoint positions and straight draft segments; it does not model the rover's actual trajectory. **Save to library** stores a separately named copy (up to 25) on this device. Opening a library route asks for confirmation and loads it into the working editor; deleting asks for confirmation. Neither action uploads to a vehicle. **New draft** asks before clearing the editor; it replaces the stored draft only after Save.

1. Foundation — delivered.
2. **Transport — delivered.** Explicit UDP profile, foreground socket ownership, lifecycle/error states, Bluetooth/serial extension contracts and tests.
3. **MAVLink HEARTBEAT — delivered.** MAVLink 2 framing/CRC, explicit session lifecycle, autopilot identity pinning, heartbeat timeout, and conservative unsigned/signing policy.
4. **Telemetry — delivered.** GPS raw fix, global position/kinematics, attitude, Rover VFR_HUD instruments, system status, per-pack and aggregate battery readings, and bounded STATUSTEXT display with source receive ages and invalid-value handling. No health verdicts or controls.
5. **Health evidence and readiness gate — delivered.** Protocol-reported evidence is visible, while readiness is explicitly not assessed without a signed-off vehicle profile and hardware integration data.
6. **Map telemetry, online basemaps and saved field packs — delivered.** MapLibre Native with saved MapTiler Streets, Satellite and Satellite with labels choices; optional Google streets, satellite and hybrid choices through the Maps SDK for Android. Both render fresh reported position/home, route/coverage overlays and local map controls. Bounded OpenFreeMap field packs support offline viewing; Google offline regions remain unavailable.
7. **Drive safety gate foundation — delivered.** Deny-by-default admission checklist and visible Control preflight. Trusted identity, signed vehicle identity, approved safety profile, command transport, deadman implementation, command outcomes, and all vehicle movement commands remain unimplemented.
8. **VESC — groundwork and BLE discovery.** Read-only telemetry admission, identity and stale-data policy are implemented. Phase 8a can identify BLE advertisements, but actual controller protocol/transport integration remains blocked until the installed module and physical telemetry path are confirmed.
9. Spray — verified hardware mapping and interlocks.
10. Hydraulic — verified hardware mapping and interlocks.
11. **Missions — local planning, recovery, GeoJSON/GPX exchange, route library, structural and local boundary review, and map waypoint editing delivered (11a-11i).** One persistent working draft plus up to 25 separately stored, uniquely named device-local route copies; coordinate editing, map tap-to-edit, reordering, map preview, recovery for unsaved edits, local route file import/export, warnings for incomplete geometry/duplicate legs, and an optional local polygon that checks waypoint positions and straight coordinate segments. GPX exchanges ordered route points only; GeoJSON carries the optional local outline. This is not a geofence safety service, does not model vehicle trajectory, and is not safety preflight. Vehicle fence transfer and controlled execution remain deferred.
12. **Admin — local access foundation delivered (Phase 16).** Device-local accounts, sessions, account management and encrypted local audit are implemented. Vehicle pairing, command-level permissions, remote identity, audit export/tamper evidence and recovery procedures remain.
13. Production hardening — reliability/security/device and field validation.

Dependencies between phases matter: trusted vehicle identity, command-boundary authorization, hardware integration and required safety gates must exist **before** enabling any control.
