# iOS Port Handoff

This document is for whoever builds the iOS version of CAG-EAM, starting on a Mac with no knowledge of the earlier work. It records what exists, what was decided and why, and the exact formats the iOS app must match so iPhones and Android phones can exchange Emergency Action Messages (EAMs).

Written 2026-12-20, against Android app version 0.10.0.

Two things are deliberately not in this document and must be supplied separately: the group's invite code, and the server's admin secret (needed only to create groups or remove devices).

## Where things stand

| Piece | State |
|---|---|
| Android app (this repo) | Working. Sends and receives EAMs over SMS, Meshtastic mesh, and the internet channel. |
| Server (`cag-eam-server` repo) | Live at `https://cag-eam-server.cag-eam-server.workers.dev`. Already accepts `platform: "ios"` devices. |
| iOS app | All seven stages of the build order are built, in `ios/` on the `ios-port` branch: join, the 9-line form, send, receive by sync, an inbox with parsed fields, push, QR invites, the dashboard, the map, the compass, GPS with MGRS, text-to-speech, SMS through the Messages sheet, SMS contacts and groups, paste-in, and mesh over Bluetooth. See `ios/README.md`. Stages 1 to 6 have been confirmed on a real iPhone. The app also runs on iPad, which has only been tried in the simulator. Version 0.1.1 mirrors Android 0.10.1 (see "Android 0.10.1: changes to mirror on iOS"): how each EAM arrived, picking a phone contact on the Send screen, and the RCS & MMS Capture note. Naming senders from the iPhone's contacts was left out, because iOS receives no EAMs from phone numbers. Mesh (stage 7) has never been run against a real radio: the simulator has no Bluetooth, so only the compact encoding and the Meshtastic message bytes are tested. |
| iOS push | Working. Confirmed on 2026-12-20: an EAM sent from an Android phone alerted a real iPhone through the live server, Firebase and Apple. The Apple push key is uploaded to the `cag-eam` Firebase project for both development and production. EAMs are not stored while the app is closed (no Notification Service Extension yet); they reach the inbox when the app is opened. |

The group is small: one community of at most 20 people. Design for that, not for scale.

## Rules for the iOS build

These were decided on 2026-12-20 and apply to anyone, human or AI assistant, working on the port.

1. **Build a native SwiftUI app.** Do not use Kotlin Multiplatform. The reasons are in "Decisions already made" below.
2. **Put all iOS work in an `ios/` folder at the root of this repo.** The Xcode project and every Swift file live there.
3. **Do not modify anything outside `ios/`.** The Android app is a working emergency tool. The iOS port must not change its source, its Gradle files, or its dependencies. The only exceptions are this document and the shared test-vector file described under "Keeping the two apps in step".
4. **Work on a branch named `ios-port`.** Commit and push there, not to `main`. `main` stays the known-good Android app until the iOS work is reviewed.
5. **Treat the Android code as the specification.** Where this document is unclear or silent, the Android source decides.

If an earlier session already changed Android files, discard those changes before continuing: run `git status` to see them, then `git restore .` to undo edits to tracked files. That cannot be reversed, and it leaves newly created files in place.

## Build order

Build and test one stage at a time. Each stage is usable on its own.

1. **Internet channel without push.** Join a group by invite code, send an EAM, and receive EAMs by syncing when the app launches. This can be tested the same day against an Android phone in the same group, and it runs in the simulator.
2. **The EAM form and inbox.** The 9-line builder, the Inbox and Sent lists, and parsing received EAMs into fields.
3. **Push notifications.** Needs the paid Apple Developer account, the Apple push key in Firebase, and a real iPhone.
4. **QR invites.** Show and scan.
5. **Dashboard, map, compass, GPS and MGRS, text-to-speech.**
6. **SMS through the compose sheet, plus paste-in.**
7. **Mesh over Bluetooth.** The largest piece; leave it for last.

### Starting prompt for an AI assistant

> Read docs/IOS_HANDOFF.md and the README in the cag-eam-server repo. Build the iOS version of this app as a native SwiftUI app in an `ios/` folder, on a branch named `ios-port`. Do not modify anything outside `ios/`. Start with stage 1 of the build order only.

## What iOS allows, channel by channel

The Android app relies on two things iOS forbids: sending and reading SMS silently, and binding to another app's background service. Each channel therefore changes differently.

| Channel | Android | iOS |
|---|---|---|
| Internet | HTTPS to the server, FCM push | Same server, same behaviour. This is the channel that works identically on both platforms. |
| Mesh | Binds to the Meshtastic Android app | Talks to the radio directly over Bluetooth LE. There is no cross-app binding on iOS. Built, but not yet tried with a real radio. |
| SMS send | Silent, to a whole group | System compose sheet only (`MFMessageComposeViewController`); the user taps Send. |
| SMS receive | Automatic, into the inbox | Not possible. Offer paste-in, as the Android app already does as a fallback. |

Build the internet channel first. It gives full two-way messaging with Android users and needs no hardware beyond an iPhone.

## Decisions already made

- **Server-hosted app-to-app messaging replaces SMS as the seamless channel.** Chosen because it is the only way to get silent send and automatic receive on iOS.
- **Cloudflare Workers + D1 for the server.** Chosen over Firebase and Supabase because it never pauses when idle and needs no server upkeep, which matters for an emergency tool that may sit unused for months.
- **Sign-in is by invite code, with no accounts or phone verification.** Enough for 20 people who know each other.
- **Push goes through Firebase Cloud Messaging for both platforms.** The server talks to one provider; FCM relays to Apple's push service for iPhones.
- **The server stores EAM bodies as opaque text.** End-to-end encryption can be added later in the clients alone.
- **The iOS app is native SwiftUI, not Kotlin Multiplatform.** Kotlin Multiplatform was the first recommendation and was then rejected, for these reasons:
  - It starts by upgrading and restructuring the Android build (the project is a single module on Kotlin 1.9.25 with Room 2.6.1 via KAPT; sharing code needs Kotlin 2.x, KSP, and Room 2.7 or later). That puts the working Android app at risk.
  - The parts that take the most work differ per platform under either approach: Bluetooth to the radio, SMS, push, the map, QR scanning, GPS, and the compass. What would be shared is the message formats, the database, and the screens.
  - A SwiftUI app is one Xcode project on Apple's own frameworks, with a simpler toolchain than Gradle, Xcode, and Firebase's iOS libraries working together.
  - The formats that must match are small and fully specified in this document.

  The cost accepted with this choice: every new feature is written twice, and the two apps can drift apart. See "Keeping the two apps in step".

## Decisions still open

- **End-to-end encryption.** Not built. EAMs are encrypted in transit but readable on the server. The idea discussed was a group key shared in person by QR code.
- **Who may invite.** Any group member can currently retrieve and share the invite code.

## The internet channel

The full API reference is in the server repo's README. The Android client is one file, `app/src/main/java/com/cag/emergencyactionmessenger/net/NetChannel.kt`, and is the reference implementation. The iOS client must reproduce the behaviours below.

### Joining

1. If the device has no saved token, call `POST /register` with `inviteCode`, `name`, `platform: "ios"`, and `pushToken`. Save the returned `deviceId` and `token`. The token is shown only once, so store it in the Keychain.
2. If the device already has a token, call `POST /groups/join` with the new `inviteCode` instead.
3. After joining, run a sync (below) to pull the group's recent EAMs.

`pushToken` must be the **FCM registration token** from the Firebase iOS SDK, not the raw APNs device token. The server sends through FCM and cannot use an APNs token.

A device can belong to several groups. One is the "active" group that the Send screen posts to; default to the first group joined.

### Sending

`POST /groups/:id/messages` with `body` (the full verbose EAM text, described below) and `eamNumber`. Do not use the compact mesh encoding here; this channel has no size limit that matters.

Log the result in the Sent list. The response reports how many members there are and how many pushes failed.

### Receiving

Receiving has two paths that must not create duplicates:

- **Sync.** For each joined group, call `GET /groups/:id/messages?since=<last id seen for that group>`, store each new EAM, and save the highest `messageId`. Repeat while a call returns 100 messages. Skip messages whose `senderId` is this device. After storing a message, report it with `POST /messages/:id/receipts` and `status: "delivered"`.
- **Push.** When a push arrives, run a sync. If the sync fails because the server is unreachable, store the copy of the EAM carried in the push itself (`data.body`) and remember that `messageId` so a later sync skips it.

Run a sync every time the app launches, to catch anything missed. Guard sync with a lock so a push and a launch cannot both insert the same message.

On iOS, storing an EAM while the app is closed needs a **Notification Service Extension** that shares storage with the app through an App Group. The server already sets `mutable-content: 1` on iOS pushes for this purpose. A simpler first version can skip the extension and rely on the sync at launch: the alert still appears, and the EAM is in the inbox by the time the user opens the app.

### Other required behaviours

- **Push token changes.** When Firebase issues a new token, send it with `PUT /device`. Also check on launch, in case a change was missed.
- **Revocation.** A `401` from any authenticated call means the device was removed. Discard the saved token and group list and return to the not-joined state.
- **Leaving.** `DELETE /groups/:id/membership`, then drop the group locally.
- **Only EAMs are stored.** A received body is kept only if it starts with `CAG-EAM` (case-insensitive, after leading whitespace). Anything else is ignored.

## Invite QR codes

A QR code contains the text `CAGEAM-INVITE:` followed by the invite code, for example `CAGEAM-INVITE:ABCDEFGHJK`.

- To show one, get the code from `GET /groups/:id/invite`.
- When scanning, accept the prefixed form (prefix matched case-insensitively) and also a bare code. Uppercase the result. Treat it as valid only if it is 6 to 32 letters and digits.
- Scanning fills in the invite code field; the user still enters a name and taps Join.

## EAM text format

Every channel carries the same verbose text, except mesh, which compresses it (next section). The app builds it from the form like this, one field per line:

```
CAG-EAM
Callsign: <callsign>
1. Location: <location>
2. Group #: <total> / <defense capable> defense capable
3. Security Status: <status>
4. Security Capability: <status>
5. Preparedness Status: <status>
6. Medical Status: <status>
7. Mobility Status: <status>
8. Comms Status: <status>
9. Comms Method: <comms line>
```

- **Numbering.** At send time the first `CAG-EAM` becomes `CAG-EAM #<n>`, where `n` is a per-device counter starting at 1. One number is reserved per send and reused across every channel used in that send.
- **Status values.** The form offers `Red`, `Yellow`, and `Green`. The parser and dashboard also accept `Green+`. Matching is case-insensitive; anything else is treated as missing.
- **Comms line.** One method is written as its label alone, such as `GMRS 15`. Several are written in priority order as `1° FRS 3 | 2° Ham Simplex 146.520`.
- **Location.** Free text. If it begins with decimal coordinates in the form `38.8977, -77.0365`, the app extracts them to place the sender on the map.

The receiving side parses fields with regular expressions keyed on these exact labels (see `parseEamFields` and `parseLatLon` in `data/Repository.kt`). The dashboard is built from the parsed status fields of each sender's latest EAM. Keep the labels identical, including `Group #:` and the `N.` prefixes, or the Android inbox and dashboard will not read iOS messages correctly.

## Compact mesh encoding

The app limits a mesh EAM to 200 bytes (`MAX_MESH_BYTES` in `mesh/MeshtasticHelper.kt`) so it fits one Meshtastic text packet. That is too small for the verbose text, so mesh sends use a compact form. The reference is `mesh/EamCompactCodec.kt`; iOS must produce and read byte-identical output.

```
CAG-EAM #<n>
CS:<callsign>
L1:<location>
L2:<total>/<defense capable>
L3:<c> L4:<c> L5:<c> L6:<c> L7:<c> L8:<c>
L9:<comms line>
```

- **Status codes.** `Green+` is `G+`, `Green` is `G`, `Yellow` is `Y`, `Red` is `R`. An unrecognised value is passed through unchanged.
- **Detection.** A received text is compact if its second line starts with `CS:`. Otherwise treat it as verbose.
- **Decoding** expands back to the verbose template above, then the normal parser runs.
- **Truncation.** If the encoded text exceeds 200 bytes of UTF-8, it is cut at a character boundary to fit, because Meshtastic silently drops oversized messages.
- **Line 2.** It is written only when both numbers are present; otherwise `L2:` is left empty.

## Keeping the two apps in step

With two codebases, a change to a message format on one platform must be mirrored on the other by hand. Two practices guard against the apps drifting apart:

- **A shared test-vector file, `docs/eam-test-vectors.json`.** It holds example EAMs, each with its verbose text, compact encoding, the payload actually sent over mesh after the 200-byte cut, the text a mesh receiver decodes, and the fields the parser extracts. Every expected value was produced by running the Android app's own code, not written by hand. The file's `fields` entry explains each key.
- **Format changes go in this document first.** Update the format section here in the same commit as the code change, then make the matching change in the other app.

### Using the vectors on iOS

Write a unit test that loads the file and, for every vector, checks that:

1. `encode(verbose)` equals `compact`.
2. Cutting `compact` to `maxMeshBytes` of UTF-8, without splitting a character, equals `meshPayload`.
3. `decode(meshPayload)` equals `decoded`.
4. `isCompact` is false for `verbose` and true for `compact` and `meshPayload`.
5. Parsing `verbose` gives `parsed`, and parsing `decoded` gives `parsedFromDecoded`. A `parsed` of `null` means the text is not an EAM and must not be stored. Within a parsed result, treat a null text field and an empty one as the same.

The vectors cover a typical EAM, mixed statuses including `Green+`, several comms methods, an unnumbered EAM, a blank group size, a completely blank form, southern and eastern coordinates, an address as the location, hand-typed status words in mixed case, truncation, truncation that lands in the middle of a two-byte character, and text that is not an EAM.

### Regenerating the vectors

The Android unit test `EamTestVectorsTest` both checks the file and can rewrite it. It fails if the file no longer matches what the app produces. After an intentional format change, regenerate from the repo root:

```
# PowerShell
$env:EAM_REGENERATE_VECTORS = "1"; .\gradlew.bat testDebugUnitTest; $env:EAM_REGENERATE_VECTORS = $null

# macOS or Linux
EAM_REGENERATE_VECTORS=1 ./gradlew testDebugUnitTest
```

Add new cases in the `cases()` function of that test, then regenerate. Do not edit the JSON by hand.

### A known difference in older Android builds

Android builds up to and including the first 0.10.0 release APK had a parsing bug: when the callsign or location was left empty, the app read the following line as that field's value (a blank callsign became `1. Location:`). It affected both the inbox parser and the compact encoder. It is fixed in the source, and the vectors record the fixed behaviour. An iPhone may still receive a mesh EAM from a phone running an older build with `CS:1. Location:` in it; that is the old bug, not an iOS decoding fault.

## SMS on iOS

- **Sending** uses the system compose sheet (`MFMessageComposeViewController`), pre-filled with recipients and the verbose EAM text. The user taps Send. To a group, this is one group thread or one sheet per recipient.
- **Receiving** cannot be automatic. Provide paste-in, as the Android inbox already does.
- **Optional, untested: the Shortcuts app.** iOS Shortcuts can send a message without the compose sheet, and a personal automation ("when I receive a message containing `CAG-EAM`") can pass an incoming text into the app through an App Intent. This would bring SMS close to the Android experience, at the cost of a one-time manual setup by each user, and it depends on Shortcuts behaviour that Apple can change. Nobody has tried it for this app. Treat it as a later experiment, not a requirement.

## Mesh on iOS

Android sends EAMs as ordinary Meshtastic text messages: broadcast to all nodes, on a channel index from 0 to 7 chosen in Settings (default 0), and listens for incoming text messages on the same radio. It does this through the Meshtastic Android app's service.

iOS has no way to reach another app's service, so the iOS app does what the Meshtastic app does: it connects to the radio over Bluetooth LE and exchanges Meshtastic's protobuf messages. This is built (`ios/CAGEAM/Mesh/`), but **it has never been run against a real radio**. The simulator has no Bluetooth. What is tested is the compact encoding, against the shared vectors, and the bytes of the Meshtastic messages, against Meshtastic's own Python library. Scanning, pairing, the start-up exchange, and sending and receiving over the air are untested.

How the iOS app behaves:

- **Choosing a radio.** Settings lists Meshtastic radios in range. The user picks one; iOS asks for the radio's pairing PIN the first time. The app remembers the radio and reconnects to it when it is in range.
- **Start-up.** The app asks the radio for its configuration and reads until the radio reports it complete. It keeps the radio's node number, its hop limit, and the names of the nodes it knows.
- **Sending.** The EAM is encoded to the compact form, cut to 200 bytes if needed, and broadcast as a text message to all nodes on the chosen channel index. "Sent" means the radio accepted the message; the app does not wait to hear whether another node relayed it.
- **Receiving.** Every text message the radio hears is checked. A compact EAM is expanded to the verbose text, a verbose EAM is kept as it is, and anything else is ignored.
- **Sender.** A mesh EAM is stored under the sending node's name where the radio knows it, otherwise its node id (such as `!0badf00d`). Android stores the node id.

Limits to know:

- **Only one app can be connected to a radio at a time.** If CAG-EAM and the Meshtastic app both connect, they take each other's incoming packets. Disconnect the Meshtastic app first.
- **Background.** The app has the Bluetooth central background mode, so it keeps receiving in the background and posts a notification for each mesh EAM. iOS stops waking an app the user has force-quit. Bluetooth state restoration is not built, so iOS does not relaunch the app after removing it from memory.
- **Interoperation.** An iPhone and an Android phone exchange EAMs over mesh only if both use the compact encoding above on the same channel.
- **No protobuf library.** The handful of Meshtastic messages the app needs are written and read by hand in `MeshProto.swift`. If Meshtastic changes those messages, that file and its test bytes must be updated; `ios/README.md` says how to regenerate them.

The open-source Meshtastic Apple app and Python library are the references for the Bluetooth service, characteristics, and handshake.

## Setting up push on the Mac

The Firebase project already exists and is named `cag-eam`. It currently has only an Android app registered.

1. Choose the iOS bundle identifier. The Android application ID is `com.cag.emergencyactionmessenger`; using the same string keeps things simple.
2. In the Firebase console, add an iOS app to the `cag-eam` project with that bundle identifier and download `GoogleService-Info.plist` into the Xcode project.
3. In the Apple Developer account, create an APNs authentication key (`.p8`). Upload it in the Firebase console under Project settings → Cloud Messaging → Apple app configuration, with the key ID and team ID.
4. In Xcode, enable the Push Notifications capability and the Remote notifications background mode.
5. Add the Firebase Messaging SDK, request notification permission, and register the FCM token with the server as described above.

Push needs a paid Apple Developer account and a real iPhone. No server change or redeploy is needed; the service-account key the server already holds covers iOS devices in the same Firebase project.

Standard notifications respect silent mode and Focus. Breaking through them requires Apple's Critical Alerts entitlement, which must be applied for and is not guaranteed.

## Android 0.10.1: changes to mirror on iOS

Android 0.10.1 (versionCode 33) was built after the iOS stages. Most of it closes Android-only gaps, but two parts change what the iOS app should do, and one changes what iOS users can expect from Android phones.

### 1. Inbox shows how each EAM arrived (do on iOS)

Android's `received_messages` table has a new column, `receiveChannel` (database version 8). Each stored EAM records one of these values, and the inbox shows the label under the sender's name as `via <label> · <date and time>`:

| Value | Label | Set by |
|---|---|---|
| `Internet` | Internet | the internet channel (`recordIncomingNet`) |
| `Mesh` | Mesh | a Meshtastic text message |
| `SMS` | Text (SMS) | a plain SMS |
| `RCS` | Text (RCS/MMS) | an EAM read from a messaging app's notification (see 3) |
| `Pasted` | Pasted | paste-in |

On iOS, add the same field to the received-message model (`ios/CAGEAM/Data/Models.swift`), set it in `MessageStore`'s `recordIncomingNet`, `recordIncomingMesh` and paste-in paths, and show the same label in the inbox list and detail. Use the same stored values and labels so the two apps read the same. iOS has no automatic SMS or RCS receive, so it only uses `Internet`, `Mesh` and `Pasted`.

Messages stored before the field existed: Android works the value out from the sender (`net:<id>` → `Internet`, `MANUAL_PASTE` → `Pasted`, a `!<node>` id or `mesh` → `Mesh`, anything else → `SMS`). iOS should do the same for existing records, or give the new property a default and set it the same way on first launch.

### 2. Sender names come from the phone's contacts too (do on iOS)

Android used to name a received text EAM only from the app's own contact list, so on a phone where contacts were never imported, every EAM showed a bare number. Now:

- A received EAM's sender is named from the app's own contacts first, then from the phone's address book (Android `PhoneLookup`), then the name the messaging app gave, then the number.
- When the app starts, and after contacts are imported, received EAMs still showing only a number get a name if one is now known.
- Send → Individual has **Pick from phone contacts…**, which opens the system contact picker. The person picked becomes the recipient and is added to the app's contacts (an existing entry with the same number is reused, not duplicated).

On iOS, the second and third points apply. Inbox names: SMS and mesh EAMs from a number should get the iPhone contact's name where one exists. Looking a number up needs Contacts permission (`CNContactStore`); if the user declines, keep showing the number. The contact picker (`CNContactPickerViewController`) needs no permission and is already used for importing; offer it from the Send screen's individual recipient too, and save the pick to the app's contacts the same way.

### 3. Android now captures RCS and MMS (affects iOS users; no iOS code)

Since iOS 18, an iPhone texts an Android phone over RCS whenever both support it, and long texts can become MMS. Android hands neither to other apps, so before 0.10.1, EAMs sent from the iOS Messages sheet to an Android phone never reached its inbox. Confirmed on 2026-12-23: the iPhone's compose field read "Text Message • RCS".

Android 0.10.1 reads EAMs from Google Messages and Samsung Messages notifications instead. For that to work, each Android user must turn it on once: **Settings → RCS & MMS Capture → Turn On**, and allow notification access for CAG-EAM. On Android 13 and later, an app installed from an APK (not from the Play Store) must first be given **App info → ⋮ → Allow restricted settings**. Confirmed on a Galaxy XCover7 Pro on 2026-12-23: an iPhone RCS EAM was saved with all fields parsed, while RCS stayed on.

What iOS users should know when texting Android phones:

- The Android recipient must have RCS & MMS Capture turned on; otherwise the EAM only appears in their messaging app and they must paste it in.
- An EAM that arrives while its conversation is open on the Android screen may produce no notification and is then not captured.
- A message seen by both the SMS path and the notification path is stored once (same body, whitespace ignored, within 10 minutes for SMS and 24 hours for notifications). Nothing on iOS depends on this.

The iOS app's SMS help text or README should say that Android recipients need RCS & MMS Capture turned on.

## Not built anywhere yet

- **Acknowledgement display.** The server tracks `delivered`, `read`, and `ack` per member, but the Android app only reports `delivered` and shows no tally to the sender.
- **End-to-end encryption.**
- **Changing a group's invite code**, or deleting a group. There is no server endpoint for either.

## Where to look in the Android code

Paths are under `app/src/main/java/com/cag/emergencyactionmessenger/`.

| Topic | File |
|---|---|
| Server client, sync, QR text format | `net/NetChannel.kt` |
| Push receiver and notification | `net/EamMessagingService.kt` |
| Compact mesh encoding | `mesh/EamCompactCodec.kt` |
| EAM text template (`buildEamBody`) and comms method types | `ui/screens/SendEamScreen.kt` |
| Parsing received EAMs; sent and received logging | `data/Repository.kt` |
| Send flow across channels, dashboard scoring | `ui/AppViewModel.kt` |
| Database tables | `data/Entities.kt` |
| MGRS and coordinate formatting | `util/LocationHelper.kt` |
| Invite QR dialog and scanner | `ui/composables/InviteQr.kt` |
| How a received EAM arrived (`ReceiveChannel`), database migration 7→8 | `data/Entities.kt`, `data/AppDatabase.kt` |
| RCS/MMS capture from notifications, on-phone capture log | `sms/EamNotificationListener.kt`, `sms/CaptureLog.kt` |
| Phone-contacts name lookup and the picked-contact reader | `util/ContactImporter.kt` |
