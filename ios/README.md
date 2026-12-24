# CAG-EAM for iOS

The native SwiftUI port of the CAG-EAM Android app. Read `../docs/IOS_HANDOFF.md` first: it holds the rules for this port, the build order, and the formats the two apps must share.

## Where it stands

All seven stages of the build order are built: the internet channel, the EAM form and inbox, push notifications, QR invites, the dashboard, map, compass, GPS and text-to-speech, SMS with paste-in, and mesh over Bluetooth. **Mesh has never been run against a real radio**; see "Mesh" below.

The app runs on iPhone (upright only) and on iPad (any way up). On iPad the tabs sit at the top of the screen and the dashboard shows three gauges across. **iPad has only been run in the simulator**, where the tests pass and each screen was checked both upright and sideways; it has not been tried on a real iPad.

- **Join** a group with an invite code, switch between groups, and leave one (Settings tab).
- **Build an EAM** with the 9-line form: callsign, location, group size, six Red / Yellow / Green statuses, and comms methods in priority order, with a live preview of the text. The form produces the same text as Android's `buildEamBody`.
- **Send** it to the active group. Each send takes the next number from a per-device counter and is logged on the Sent tab.
- **Receive** EAMs by syncing when the app opens or returns to the foreground, by pulling down on the Inbox, or with Sync Now. Each EAM is parsed into its fields; the Inbox shows the six statuses at a glance and a detail screen shows every field and the original text.
- **How it arrived:** each EAM in the Inbox says `via Internet`, `via Mesh` or `via Pasted`, using Android's values and labels. EAMs stored by version 0.1.0 are filled in from their sender at the first launch.
- **Defaults** for callsign, location and comms method (Settings tab) pre-fill the form.
- **Push:** the phone registers its FCM token with the server and is alerted to new EAMs. See "Push" below for what it does and does not do.
- **QR invites:** Invite QR beside a group shows its invite code as a QR code; Scan Invite QR reads one with the camera and fills in the invite code field. The code format is the one Android uses, so either app can scan the other's.
- **Dashboard:** the opening tab. Each of the six status lines is averaged over every sender's latest EAM and shown as a gauge with a percentage and a RED to GREEN+ label; tapping a gauge lists who reported what. The scoring is Android's `computeDashboard`.
- **GPS:** the Send tab shows the phone's position live, in the format chosen in Settings, with MGRS and elevation beneath. Fill Location writes it into line 1 as decimal degrees, degrees/minutes/seconds or MGRS.
- **Speak, Compass and Map** buttons under the form. Speak reads the EAM aloud. Compass shows the magnetic bearing in degrees with its compass point. Map shows a marker for every received EAM whose line 1 begins with decimal coordinates.
- **SMS:** the Send tab can also text the EAM to a group of contacts, one contact, or a typed number. iOS does not let an app send a text by itself, so the app opens the Messages sheet filled in and the user taps Send. One EAM number covers the internet and SMS sends, and every recipient is logged on the Sent tab. Send via Internet can be switched off to send by SMS alone.
- **Groups & Contacts** (Settings tab): add contacts by hand or pick them from the phone's contacts, make groups, and choose each group's members.
- **Paste-In** (Inbox tab): iOS does not let an app read incoming texts, so an EAM that arrived as a text message is copied in Messages and pasted in. It is parsed and counted like any other received EAM.
- **Mesh:** the app connects to a Meshtastic radio over Bluetooth (Settings tab), broadcasts EAMs on a chosen channel in the compact form, and stores compact or verbose EAMs the radio receives.
- A `401` from the server (the device was removed) returns the app to the not-joined state.

## Layout

| Path | What it holds |
|---|---|
| `CAGEAM/Net/NetChannel.swift` | The internet channel: join, leave, send, sync. Counterpart of Android's `net/NetChannel.kt`. |
| `CAGEAM/Net/APIClient.swift` | JSON over HTTPS, and the request and response bodies. |
| `CAGEAM/Net/InviteQr.swift` | The text inside an invite QR code. Counterpart of `inviteQrText` and `parseInviteQr` in Android's `net/NetChannel.kt`. |
| `CAGEAM/Net/TokenStore.swift` | The device token, kept in the Keychain. |
| `CAGEAM/Push/PushManager.swift` | Everything that touches Firebase and the notification system. Counterpart of Android's `net/EamMessagingService.kt`. |
| `CAGEAM/Data/EamForm.swift` | The form's fields and the EAM text they produce. Counterpart of Android's `buildEamBody`. |
| `CAGEAM/Data/EamParser.swift` | Reads a received EAM back into fields. Counterpart of `parseEamFields` and `parseLatLon` in Android's `data/Repository.kt`. |
| `CAGEAM/Data/Dashboard.swift` | Team status scoring. Counterpart of `computeDashboard` in Android's `ui/AppViewModel.kt`. |
| `CAGEAM/Location/LocationFormat.swift` | Decimal degrees, degrees/minutes/seconds, MGRS and elevation text. Counterpart of Android's `util/LocationHelper.kt`. |
| `CAGEAM/Location/LocationProvider.swift` | The phone's position and compass heading. |
| `CAGEAM/Speech/Speaker.swift` | Text-to-speech. |
| `CAGEAM/Mesh/EamCompactCodec.swift` | The compact mesh form of an EAM and the 200-byte cut. Counterpart of Android's `mesh/EamCompactCodec.kt`. |
| `CAGEAM/Mesh/MeshProto.swift` | The few Meshtastic protobuf messages the app uses, written and read by hand. |
| `CAGEAM/Mesh/MeshSession.swift` | What the radio has told the app: its node number, hop limit, node names, and whether it is ready. No Bluetooth code. |
| `CAGEAM/Mesh/MeshRadio.swift` | The Bluetooth connection to the radio. Stands where Android's `mesh/MeshtasticHelper.kt` and `MeshtasticReceiver.kt` do. |
| `Info.plist` | Only the Bluetooth background mode; every other Info.plist entry is a build setting in the project. |
| `CAGEAM/Sms/Contacts.swift` | SMS contacts and groups, and the import rules. Counterpart of the contact parts of Android's `data/Repository.kt` and `util/ContactImporter.kt`. |
| `CAGEAM/Sms/SmsSender.swift` | The Messages compose sheet. |
| `CAGEAM/Data/` (rest) | EAM numbering helpers and the SwiftData models for the Inbox and Sent lists. |
| `CAGEAM/AppModel.swift` | State behind the screens: the form, defaults, status line, EAM counter, and the send flow across internet, mesh and SMS. |
| `CAGEAM/UI/` | The five tabs (Dashboard, Send, Inbox, Sent, Settings), and the map, compass, fill-location, contacts and paste-in screens. |
| `CAGEAMTests/` | Unit tests, plus end-to-end tests against a real server. |
| `CAGEAMUITests/` | One test that drives the app through join, contacts and groups, the radio and SMS settings, GPS fill, the form, send, receive, paste-in, the dashboard and the map. |

The Xcode project uses folder references, so a Swift file added to one of these folders joins its target without editing the project file.

## Push

Push needs two things that are not in the repository:

- **`CAGEAM/GoogleService-Info.plist`**, downloaded from the `cag-eam` Firebase project's iOS app. It is gitignored. Without it the app builds and runs, and the Settings tab reports that notifications are not set up.
- **The Apple push key uploaded to Firebase** (Project settings → Cloud Messaging → Apple app configuration). Without it Firebase cannot deliver to iPhones, though the app still obtains and registers a token.

How it behaves:

- The app registers with Apple at launch and sends the resulting FCM registration token to the server when joining, or with `PUT /device` when the token appears or changes.
- It asks permission to show notifications once the phone has joined a group.
- The server sends iPhones a visible alert, which iOS shows by itself. The app's code runs only if the app is on screen when the push arrives, or when the alert is tapped. It then syncs; if the server cannot be reached, it stores the copy of the EAM carried in the push and remembers the id so a later sync skips it. Tapping an alert opens the Inbox.
- **An EAM that arrives while the app is closed is not stored until the app is opened.** The alert still appears. Storing it straight away needs a Notification Service Extension sharing the database through an App Group, which the handoff describes and which is not built.
- Alerts respect silent mode and Focus. Breaking through needs Apple's Critical Alerts entitlement, which has not been applied for.

Firebase has deprecated registration tokens in favour of installation IDs (since SDK 12.18), so `PushManager.swift` draws one deprecation warning. It is deliberate: the server sends to registration tokens, as the Android app registers them. Moving to installation IDs means changing the server and Android at the same time.

To deliver a test push to the simulator without Firebase, put an APNs payload in a file and run `xcrun simctl push booted com.cag.emergencyactionmessenger payload.json`. The EAM data (`type`, `messageId`, `senderId`, `body` and so on) goes at the top level, beside `aps`.

## Mesh

On Android the app hands EAMs to the Meshtastic app. iOS has no way to do that, so this app does what the Meshtastic app does: it connects to the radio over Bluetooth LE and exchanges Meshtastic's own messages.

**Untested on hardware.** The simulator has no Bluetooth, so the connection code in `MeshRadio.swift` has never run against a radio. What is tested: the compact codec against every shared test vector, and the message bytes against ones produced by Meshtastic's own Python library (version 2.7.11). Expect the first real-radio session to turn up problems in pairing, connection or timing.

How it works:

- **Choosing a radio:** Settings → Meshtastic Radio → Find Radios lists radios in range; tapping one connects and remembers it. iOS asks for the radio's pairing PIN the first time. Forget Radio disconnects and stops reconnecting.
- **Only one app can use a radio at a time.** Disconnect the Meshtastic app from the radio first, or the two take each other's messages. A radio already connected to the phone by another app may not appear in the list.
- **Start-up:** the app asks the radio for its configuration and reads until the radio says it is complete. It keeps the radio's node number, its hop limit, and the names of the nodes it knows.
- **Sending:** with Send via Meshtastic on (Send tab), an EAM is encoded to the compact form, cut to 200 bytes if needed, and broadcast as a Meshtastic text message to every node on the channel index set in Settings (0 to 7, default 0). "Sent" means the radio took the message; the app does not wait to hear whether another node relayed it.
- **Receiving:** every text message the radio hears is checked. A compact EAM is expanded to the verbose text; a verbose EAM is kept as it is; anything else is ignored. The sender is the node's name where the radio knows it, otherwise its id (`!0badf00d`).
- **Background:** the app has the Bluetooth background mode, so it keeps receiving while it is in the background and posts a notification for each mesh EAM. It does not survive being force-quit, and it does not use Bluetooth state restoration, so iOS will not relaunch it after removing it from memory.
- **Reconnecting:** if the radio goes out of range or is switched off, the app keeps a connection request open and iOS reconnects when the radio returns.
- A phone that never taps Find Radios is never asked for Bluetooth access.

Field numbers and Bluetooth identifiers come from Meshtastic's published protobufs and Python library. To regenerate the reference bytes in `MeshTests.swift`, install the `meshtastic` Python package and serialise the same messages with it.

## SMS

- **Android recipients need RCS & MMS Capture turned on.** Since iOS 18 an iPhone texts Android phones over RCS where it can, and long texts can become MMS. Android hands neither to other apps, so CAG-EAM for Android (0.10.1 and later) reads them from the messaging app's notifications, once its user turns that on: Settings → RCS & MMS Capture. Without it, or if the conversation is open on screen when the EAM arrives, the EAM is only in their messaging app and they must paste it in. The Settings tab here says so too.
- **A group is texted one person at a time by default:** one Messages sheet per member. "Text a group as one group message" on the Settings tab switches to a single sheet addressed to everyone.
- **Cancelling a sheet stops the rest of the group.** The cancelled recipient and everyone after are logged on the Sent tab as failed with "Cancelled".
- **"Sent" means the user tapped Send.** iOS does not tell the app whether the text was delivered.
- **Internet goes first**, because it needs nothing more from the user; then the Messages sheets open.
- **Where a device cannot send texts** (the simulator, an iPad without message forwarding), SMS is skipped and the status line says so; the internet send still goes.
- **Importing contacts uses the system contact picker.** The user ticks the contacts to add, so the app never asks for access to the whole address book. Android imports every phone contact at once. As on Android, a number already in the list is skipped (matched on its last ten digits).
- **Send by SMS → Individual can pick from the phone's contacts.** The person picked becomes the recipient and is added to the app's contacts, unless that number is already there. Someone with several numbers opens to their card to choose one.
- The Shortcuts automation mentioned in the handoff has not been tried.

## Running

Open `CAGEAM.xcodeproj` in Xcode 16 or later and run the `CAGEAM` scheme. It needs iOS 17 or later and runs in the simulator. The first build downloads the Firebase SDK. A real iPhone needs a paid Apple Developer team, because the app has the Push Notifications capability.

The app talks to the live server. A Debug build can be pointed elsewhere by setting `CAGEAM_SERVER_URL` in the scheme's environment variables.

## Testing

```
xcodebuild test -project CAGEAM.xcodeproj -scheme CAGEAM \
  -destination 'platform=iOS Simulator,name=iPhone 17' -parallel-testing-enabled NO
```

This runs the unit tests against a scripted server. They also check the form, the parser and the compact mesh codec against `../docs/eam-test-vectors.json`, covering all five checks listed under "Using the vectors on iOS" in the handoff.

Remove the app from the simulator before a UI test run if an earlier run failed part-way (`xcrun simctl uninstall booted com.cag.emergencyactionmessenger`, with the simulator booted): contacts and groups left behind make the test's lookups ambiguous.

The expected coordinate strings in `LocationFormatTests.swift` (MGRS, degrees/minutes/seconds, elevation) are the output of Android's `LocationHelper.kt`, obtained by compiling and running its functions. If that file changes, regenerate them the same way.

The end-to-end tests and the UI test are skipped unless a test server is supplied. Use a local copy of the server, never the live one, because every run registers devices and sends EAMs:

1. In the `cag-eam-server` repo: put `ADMIN_SECRET=<anything>` in `.dev.vars`, then run `npm install`, `npm run db:local` and `npm run dev`.
2. Create a group and note its invite code:
   ```
   curl -X POST http://127.0.0.1:8787/admin/groups -H "Authorization: Bearer <anything>" \
     -H "Content-Type: application/json" -d '{"name":"Local Test"}'
   ```
3. Run the tests with the server and code passed in:
   ```
   TEST_RUNNER_CAGEAM_LIVE_SERVER=http://127.0.0.1:8787 \
   TEST_RUNNER_CAGEAM_LIVE_INVITE=<invite code> \
   TEST_RUNNER_CAGEAM_LIVE_ADMIN=<anything> \
   xcodebuild test -project CAGEAM.xcodeproj -scheme CAGEAM \
     -destination 'platform=iOS Simulator,name=iPhone 17' -parallel-testing-enabled NO
   ```

## App Store screenshots

`CAGEAMUITests/ScreenshotUITests.swift` takes them. It joins a group on a local test server, has seven made-up members send EAMs, and photographs the dashboard, the Send form, the inbox, an EAM, the map, a gauge's detail and the preview. It is skipped unless it is given a server and an invite to an empty group on it. Never give it the live server.

1. Start the local server and create a group for the pictures (see "Testing" for the server).
2. Pick a simulator in a size the App Store accepts: iPhone 17 Pro Max gives 1320 x 2868 (the 6.9-inch size) and iPad Pro 13-inch gives 2064 x 2752.
3. Boot it, then remove the app and its saved login, and set a clean status bar:
   ```
   xcrun simctl uninstall <simulator> com.cag.emergencyactionmessenger
   xcrun simctl keychain <simulator> reset
   xcrun simctl status_bar <simulator> override --time "9:41" --batteryState charged --batteryLevel 100 --wifiBars 3 --cellularBars 4
   ```
4. Run the test and export the pictures from the results:
   ```
   TEST_RUNNER_CAGEAM_SHOTS_SERVER=http://127.0.0.1:8787 \
   TEST_RUNNER_CAGEAM_SHOTS_INVITE=<invite code> \
   xcodebuild test -project CAGEAM.xcodeproj -scheme CAGEAM \
     -destination 'platform=iOS Simulator,name=iPhone 17 Pro Max' \
     -parallel-testing-enabled NO -only-testing:CAGEAMUITests/ScreenshotUITests \
     -resultBundlePath shots.xcresult
   xcrun xcresulttool export attachments --path shots.xcresult --output-path shots
   ```
   The pictures are the attachments whose names start with a number; `shots/manifest.json` maps names to files.

## Differences from Android worth knowing

- **The device token survives a reinstall.** It is in the Keychain, which iOS keeps when an app is deleted. On the next launch the app asks the server which device and groups the token belongs to (`GET /groups`) and carries on as the same device.
- **The Inbox lists an EAM under the callsign written in it**, with the server-side sender name beneath when the two differ. Android's list shows the sender name only.
- **Defaults are saved as they are typed.** There is no Save button.
- **The map uses Apple Maps**, not OpenStreetMap. Both need a connection to load map tiles. Markers are labelled with the callsign in the EAM, as the Inbox is; Android labels them with the sender name.
- **Senders are not looked up in the phone's contacts**, as Android does since 0.10.1. iOS cannot receive texts, so no EAM in this inbox comes from a phone number: internet EAMs carry the sender's device name, mesh ones a node name or id, and pasted ones no sender. A lookup would ask for access to the whole address book and never find anything.
- **Elevation is height above mean sea level**, which is what iOS reports. Android reports height above the WGS84 ellipsoid under the same "MSL" label, so two phones side by side can differ by tens of metres.
- **Coordinates are always written with a full stop**, whatever the phone's region setting. Android formats them with the phone's locale.
- **Speak plays even when the ring switch is on silent**, and the button becomes Stop while it is speaking.
- **Location is asked for when the Send tab first opens**, not at launch. If it is refused, the GPS row says so.
- **The compass, a real GPS fix and audible speech cannot be tried in the simulator.** The simulator has no compass (the app says so), takes its position from a setting, and the UI test only checks that Speak starts.
- **Groups & Contacts is a screen under Settings**, not a tab: an iPhone tab bar holds five tabs before it hides the rest behind "More".
- **Send via Internet starts switched on** whenever the phone is in an internet group. On Android it starts off.
- **The Messages sheet and the contact picker cannot be tried in the simulator's tests.** The tests use a stand-in for the sheet, and the UI test checks that the simulator reports SMS as skipped.
- **Mesh sender names:** Android stores a mesh sender as the node id. iOS stores the node's name when the radio knows it.
- **Any text whose second line starts with `CS:` is treated as a compact EAM**, as on Android, even if its first line is not `CAG-EAM`.
- **Scanning cannot be tried in the simulator**, which has no camera; the app reports that the scanner is not available. Showing a QR code works there.
- **Unit tests run with push switched off**, and a Debug run can switch it off by setting `CAGEAM_DISABLE_PUSH` in the scheme's environment.
