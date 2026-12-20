# CAG-EAM for iOS

The native SwiftUI port of the CAG-EAM Android app. Read `../docs/IOS_HANDOFF.md` first: it holds the rules for this port, the build order, and the formats the two apps must share.

## Where it stands

Stages 1 and 2 of the build order are built: the internet channel without push, and the EAM form and inbox.

- **Join** a group with an invite code, switch between groups, and leave one (Settings tab).
- **Build an EAM** with the 9-line form: callsign, location, group size, six Red / Yellow / Green statuses, and comms methods in priority order, with a live preview of the text. The form produces the same text as Android's `buildEamBody`.
- **Send** it to the active group. Each send takes the next number from a per-device counter and is logged on the Sent tab.
- **Receive** EAMs by syncing when the app opens or returns to the foreground, by pulling down on the Inbox, or with Sync Now. Each EAM is parsed into its fields; the Inbox shows the six statuses at a glance and a detail screen shows every field and the original text.
- **Defaults** for callsign, location and comms method (Settings tab) pre-fill the form.
- A `401` from the server (the device was removed) returns the app to the not-joined state.

Not built yet: push (stage 3), QR invites (stage 4), the dashboard, map, compass, GPS fill and text-to-speech (stage 5), SMS and paste-in (stage 6), and mesh (stage 7).

## Layout

| Path | What it holds |
|---|---|
| `CAGEAM/Net/NetChannel.swift` | The internet channel: join, leave, send, sync. Counterpart of Android's `net/NetChannel.kt`. |
| `CAGEAM/Net/APIClient.swift` | JSON over HTTPS, and the request and response bodies. |
| `CAGEAM/Net/TokenStore.swift` | The device token, kept in the Keychain. |
| `CAGEAM/Data/EamForm.swift` | The form's fields and the EAM text they produce. Counterpart of Android's `buildEamBody`. |
| `CAGEAM/Data/EamParser.swift` | Reads a received EAM back into fields. Counterpart of `parseEamFields` and `parseLatLon` in Android's `data/Repository.kt`. |
| `CAGEAM/Data/` (rest) | EAM numbering helpers and the SwiftData models for the Inbox and Sent lists. |
| `CAGEAM/AppModel.swift` | State behind the screens: the form, defaults, status line, EAM counter, send flow. |
| `CAGEAM/UI/` | The four tabs: Send, Inbox, Sent, Settings. |
| `CAGEAMTests/` | Unit tests, plus end-to-end tests against a real server. |
| `CAGEAMUITests/` | One test that drives the app through join, the form, send and receive. |

The Xcode project uses folder references, so a Swift file added to one of these folders joins its target without editing the project file.

## Running

Open `CAGEAM.xcodeproj` in Xcode 16 or later and run the `CAGEAM` scheme. It needs iOS 17 or later and runs in the simulator. No Apple Developer account is needed until push (stage 3) or a real iPhone is involved.

The app talks to the live server. A Debug build can be pointed elsewhere by setting `CAGEAM_SERVER_URL` in the scheme's environment variables.

## Testing

```
xcodebuild test -project CAGEAM.xcodeproj -scheme CAGEAM \
  -destination 'platform=iOS Simulator,name=iPhone 17' -parallel-testing-enabled NO
```

This runs the unit tests against a scripted server. They also check the form and the parser against `../docs/eam-test-vectors.json`: the form must build each vector's `verbose` text, and parsing `verbose` and `decoded` must give `parsed` and `parsedFromDecoded`. The compact mesh codec joins these checks when mesh is built.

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

## Differences from Android worth knowing

- **The device token survives a reinstall.** It is in the Keychain, which iOS keeps when an app is deleted. On the next launch the app asks the server which device and groups the token belongs to (`GET /groups`) and carries on as the same device.
- **The Inbox lists an EAM under the callsign written in it**, with the server-side sender name beneath when the two differ. Android's list shows the sender name only.
- **Defaults are saved as they are typed.** There is no Save button.
- **No push token is registered yet.** The app registers with an empty `pushToken`, so the server reports iPhones as not notified until stage 3.
