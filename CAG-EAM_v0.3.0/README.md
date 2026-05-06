# CAG-EAM — Emergency Action Messenger
**Version 0.9.6**

An Android emergency communication app for coordinating group health and safety status during incidents or disaster events. Sends standardized 9-Line Emergency Action Messages (EAMs) via SMS and/or Meshtastic LoRa mesh — no internet required for either channel.

## Overview

CAG-EAM allows users to compose and send standardized **9-Line Emergency Action Messages (EAMs)** to contact groups or individuals via SMS, Meshtastic mesh radio, or both simultaneously. Incoming EAMs are automatically captured from SMS and Meshtastic and logged with full history.

## Features

### Send EAM
- Structured 9-line form with live preview
- Send to a contact group, individual contact, or manually entered number
- Two Send buttons (top and bottom of form) for quick access
- **Dual-channel send** — toggle Meshtastic on to send SMS + LoRa mesh simultaneously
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
- Message auto-truncated to 228 bytes to fit LoRa MTU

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
- **Inbox** — Auto-captures EAMs from SMS (any sender) and Meshtastic; manual paste-in fallback
- **Sent** — Full log with recipient, channel (SMS or Mesh), and delivery status
- **Clear All EAMs** in Settings resets counter and wipes both logs

### Settings
- Default Callsign, GPS Format (DD / DMS / MGRS), Default Location (Line 1), Default Comms Method (Line 9)
- Theme: Light / Dark / System
- Meshtastic Channel Index (0–7, default 0 = LongFast primary)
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
- **Min SDK:** Android 10 (API 29)
- **Target SDK:** Android 15 (API 35)

## Permissions Required

| Permission | Purpose |
|-----------|---------|
| `SEND_SMS` | Send EAMs via SMS |
| `RECEIVE_SMS` | Auto-capture incoming EAMs |
| `READ_SMS` | Read incoming message content |
| `READ_CONTACTS` | Import contacts from phone |
| `ACCESS_FINE_LOCATION` | Live GPS, MGRS, and elevation display |
| `INTERNET` | Download map tiles (OSMDroid) |

## Building

1. Open the project folder in Android Studio
2. Let Gradle sync complete
3. **Build → Build Bundle(s) / APK(s) → Build APK(s)** for a debug APK
4. For a signed release: **Build → Generate Signed Bundle / APK**

Output APK is named `CAG-EAM-v{versionName}-{buildType}.apk`.

## Meshtastic Requirements

- Meshtastic Android app installed on the same device
- A supported LoRa radio node paired via BLE in the Meshtastic app
- CAG-EAM binds automatically when the Send screen is opened
- Radio must show **Connected** in Meshtastic before mesh sends will transmit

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
