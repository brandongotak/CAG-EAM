# CAG-EAM — Emergency Action Messenger
**Version 0.10.1**

An Android emergency communication app for coordinating group health and safety status during incidents or disaster events. Sends standardized 9-Line Emergency Action Messages (EAMs) over three channels: SMS, Meshtastic LoRa mesh, and an internet channel that delivers EAMs app-to-app as push notifications. SMS and mesh need no internet; the internet channel needs cell data or Wi-Fi.

## Overview

CAG-EAM allows users to compose and send standardized **9-Line Emergency Action Messages (EAMs)** to contact groups or individuals via SMS, Meshtastic mesh radio, the internet channel, or any combination at once. Incoming EAMs are automatically captured from all three channels and logged with full history.

## Features

### Send EAM
- Structured 9-line form with live preview
- Send to a contact group, individual contact, or manually entered number
- Two Send buttons (top and bottom of form) for quick access
- **Multi-channel send** — toggle Meshtastic and/or Internet on to send over SMS, LoRa mesh, and the internet channel in one tap; all channels share one EAM number
- Internet and mesh sends work without an SMS target selected, and without a SIM card
- **Copy EAM** to clipboard, **Use Defaults** to paste saved settings, **Clear Form** to reset

### GPS & Location (Line 1)
- Live GPS showing **Decimal Degrees**, **MGRS grid**, and **elevation** (ft / m MSL) simultaneously
- **Fill Location** button opens a format picker — choose DD, Deg/Min/Sec, or MGRS to auto-fill Line 1
- Default Location saved in Settings for one-tap recall via Use Defaults

### Line 9: Comms Method
- Priority chip system — add multiple comms methods in order of preference (1°, 2°, 3°…)
- 13 method types: FRS, GMRS, MURS, Ham Simplex, Ham Repeater, HF Voice, HF Digital, Phone/SMS, Signal, Telegram, Winlink, inReach, Other
- Each chip shows the channel/frequency detail
- Tap a chip to reorder (↑ Higher / ↓ Lower) or remove safely — no accidental deletions

### Meshtastic Integration
- Binds to the Meshtastic Android app via IPC — no BLE or radio management required in CAG-EAM
- Sends EAMs as text broadcasts on the configured mesh channel (0–7)
- Live radio status badge: **● Mesh: Connected / ⟳ Connecting... / ○ No mesh**
- Tap "○ No mesh" to retry binding
- Incoming EAMs from Meshtastic nodes auto-appear in the Inbox tab
- Message auto-truncated to 200 bytes to fit LoRa MTU

### Internet Channel
- Sends EAMs through the CAG-EAM server to every member of an internet group; each member's phone gets a push notification and the EAM lands in their Inbox
- Works over cell data or Wi-Fi, so a phone with no SIM or no SMS service can still send and receive
- **Join by invite code** — in Settings → Internet Channel, enter a name and the group's invite code
- **Join by QR code** — tap **Scan QR** to read an invite from another member's screen instead of typing it
- **Invite QR** — any member can show their group's invite as a QR code (with the code in text below it)
- Join more than one group and pick which one **Send via Internet** posts to
- EAMs missed while offline are fetched the next time the app opens, or on demand with **Check for EAMs**
- No message size limit on this channel — the full 9-line text is sent, not the compact mesh encoding
- EAMs are encrypted in transit (HTTPS) but are not end-to-end encrypted; the server can read them

### Tools
- **Speak EAM** — Text-to-speech playback for reading over a radio
- **Compass** — Live bearing with cardinal direction using device sensor
- **Map** — OpenStreetMap view of contacts who sent EAMs with GPS coordinates (no API key)

### Contacts & Groups
- Create distribution lists; manage membership per group
- Bulk import from phone contacts with deduplication by phone number
- Delete contacts with confirmation dialog
- Contact count shown per group

### Inbox / Sent
- **Inbox** — Auto-captures EAMs from SMS (any sender), Meshtastic, and the internet channel; manual paste-in fallback. Each EAM shows how it arrived: Internet, Mesh, Text (SMS), Text (RCS/MMS) or Pasted
- **RCS & MMS capture** — Android does not hand RCS chats (such as texts from an iPhone) or MMS to other apps, so with notification access turned on (Settings → RCS & MMS Capture) the app reads EAMs from Google Messages / Samsung Messages notifications. A message seen by both SMS and notification is stored once. Sideloaded installs on Android 13+ must first allow restricted settings in App Info.
- **Sent** — Full log with recipient, channel (SMS, Mesh, or Internet), and send status
- **Clear All EAMs** in Settings resets counter and wipes both logs

### Settings
- Default Callsign, GPS Format (DD / DMS / MGRS), Default Location (Line 1), Default Comms Method (Line 9)
- Theme: Light / Dark / System
- Meshtastic Channel Index (0–7, default 0 = LongFast primary)
- Internet Channel: join a group (invite code or QR scan), show an invite QR, choose the active group, leave a group
- **Use Defaults** on Send screen pastes saved values without clearing the form

## The 9-Line EAM Format

| Line | Field | Values |
|------|-------|--------|
| 1 | Location | GPS coordinates (DD / DMS / MGRS), address, or grid |
| 2 | Group size | Total / defense-capable |
| 3 | Security Status | Red / Yellow / Green |
| 4 | Security Capability | Red / Yellow / Green |
| 5 | Preparedness | Red / Yellow / Green |
| 6 | Medical | Red / Yellow / Green |
| 7 | Mobility | Red / Yellow / Green |
| 8 | Comms Status | Red / Yellow / Green |
| 9 | Comms Method | Priority-ordered list (FRS, Ham, HF, Signal, etc.) |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Database:** Room (SQLite) with proper schema migrations
- **Architecture:** MVVM — AndroidViewModel + StateFlow + Repository
- **Map:** OSMDroid (OpenStreetMap, no API key)
- **Location:** Google Play Services FusedLocationProvider
- **MGRS:** Built-in WGS84 Transverse Mercator conversion (no external library)
- **Meshtastic:** IPC binding to Meshtastic Android app via raw `IBinder.transact()`
- **Internet channel:** HTTPS to the CAG-EAM server (Cloudflare Worker + D1 database, in `../cag-eam-server`); push delivery via Firebase Cloud Messaging
- **QR invites:** ZXing to draw codes, Google Play services code scanner to read them
- **Min SDK:** Android 9 (API 28)
- **Target SDK:** Android 15 (API 35)

## Permissions Required

| Permission | Purpose |
|-----------|---------|
| `SEND_SMS` | Send EAMs via SMS |
| `RECEIVE_SMS` | Auto-capture incoming EAMs |
| `READ_SMS` | Read incoming message content |
| `READ_CONTACTS` | Import contacts from phone |
| `ACCESS_FINE_LOCATION` | Live GPS, MGRS, and elevation display |
| `INTERNET` | Internet channel; download map tiles (OSMDroid) |
| `POST_NOTIFICATIONS` | Notify when an EAM arrives over the internet channel (Android 13+) |
| Notification access (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Optional: capture EAMs that arrive as RCS or MMS; granted by the user in Settings |

Scanning an invite QR code uses Google's scanner screen and needs no camera permission.

## Building

1. Open the project folder in Android Studio
2. Make sure `app/google-services.json` is present (downloaded from the Firebase project; required for the build and for push)
3. Let Gradle sync complete
4. **Build → Build Bundle(s) / APK(s) → Build APK(s)** for a debug APK
5. For a signed release: **Build → Generate Signed Bundle / APK**

Output APK is named `CAG-EAM-v{versionName}-{buildType}.apk`.

## Meshtastic Requirements

- Meshtastic Android app installed on the same device
- A supported LoRa radio node paired via BLE in the Meshtastic app
- CAG-EAM binds automatically when the Send screen is opened
- Radio must show **Connected** in Meshtastic before mesh sends will transmit

## Internet Channel Requirements

- Cell data or Wi-Fi on the phone
- Google Play services (used for push notifications and the QR scanner)
- An invite code or invite QR for a group on the CAG-EAM server
- Notifications allowed for CAG-EAM, or incoming EAMs will arrive silently in the Inbox

The server address is set by `NET_BASE_URL` in `app/build.gradle.kts`. Groups are created on the server by an administrator, who receives the group's invite code; after that, any member can share it from the **Invite QR** button. Anyone holding the code can join the group and read its EAMs, so share it privately.

Invite QR codes contain the text `CAGEAM-INVITE:` followed by the invite code. Any other client of the server (such as a future iOS app) must use the same format.

## PACE Plan Integration

CAG-EAM is designed to support the PACE communication plan:

| Tier | Method |
|------|--------|
| **Primary** | Voice |
| **Alternate** | SMS via CAG-EAM |
| **Contingency** | Meshtastic LoRa mesh via CAG-EAM |
| **Emergency** | 2m / HF / 6m simplex — 3-3-3 protocol (every 3 hours, 3 minutes, channel 3) |

## Database Migrations

Schema versions are migrated non-destructively from version 4 onward — contacts, groups, and message history are preserved across app updates. Fresh installs or pre-v4 upgrades start with a clean database.
