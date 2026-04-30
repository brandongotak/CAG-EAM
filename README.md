# CAG-EAM — Emergency Action Messenger
**Version 0.7.0**

An Android SMS-based emergency communication app for coordinating group health and safety status during incidents or disaster events.

## Overview

CAG-EAM allows users to compose and send standardized **9-Line Emergency Action Messages (EAMs)** to contact groups or individuals via SMS — no internet required. Incoming EAMs from known contacts are automatically captured and logged.

## Features

- **Send EAM** — Fill out a structured 9-line form and send via SMS to a group, individual contact, or manually entered number
- **Live GPS** — Real-time coordinates displayed on the Send screen with a one-tap "Use GPS" button to auto-fill Line 1
- **Speak EAM** — Text-to-speech playback for reading the message aloud over a radio
- **Compass** — Live bearing display using the device sensor
- **Map** — OpenStreetMap view showing locations of contacts who sent EAMs with GPS coordinates (no API key required)
- **Groups** — Create distribution lists and manage contacts; bulk import from phone contacts
- **Received** — Auto-captures incoming EAMs from known contacts; manual paste-in as fallback
- **Sent** — Full log of all sent EAMs with recipient and status
- **Settings** — Set default callsign, GPS format, and comms method to pre-fill the form each session

## The 9-Line EAM Format

| Line | Field | Values |
|------|-------|--------|
| 1 | Location | GPS coordinates, address, or grid |
| 2 | Group size | Total / defense-capable |
| 3 | Security Status | Red / Yellow / Green |
| 4 | Security Capability | Red / Yellow / Green |
| 5 | Preparedness | Red / Yellow / Green |
| 6 | Medical | Red / Yellow / Green |
| 7 | Mobility | Red / Yellow / Green |
| 8 | Comms Status | Red / Yellow / Green |
| 9 | Comms Method | SMS, FRS channel, GMRS, simplex frequency, repeater |

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Database:** Room (SQLite)
- **Architecture:** MVVM — AndroidViewModel + StateFlow + Repository
- **Map:** OSMDroid (OpenStreetMap, no API key)
- **Location:** Google Play Services FusedLocationProvider
- **Min SDK:** Android 10 (API 29)
- **Target SDK:** Android 15 (API 35)

## Permissions Required

| Permission | Purpose |
|-----------|---------|
| `SEND_SMS` | Send EAMs |
| `RECEIVE_SMS` | Auto-capture incoming EAMs |
| `READ_SMS` | Read incoming message content |
| `READ_CONTACTS` | Import contacts from phone |
| `ACCESS_FINE_LOCATION` | Live GPS display |
| `INTERNET` | Download map tiles (OSMDroid) |

## Building

1. Open the project folder in Android Studio
2. Let Gradle sync complete
3. **Build → Build Bundle(s) / APK(s) → Build APK(s)** for a debug APK
4. For a signed release: **Build → Generate Signed Bundle / APK**

The output APK is named `CAG-EAM-v{versionName}-release.apk`.

## PACE Plan Integration

The app supports the PACE communication plan:
- **Primary / Alternate:** Voice / SMS (this app)
- **Contingency:** 2m repeater
- **Emergency:** 2m / HF / 6m simplex — 3-3-3 protocol (every 3 hours, 3 minutes, channel 3)
