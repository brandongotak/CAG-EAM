# CAG-EAM for iOS

The native SwiftUI port of the CAG-EAM Android app. Read `../docs/IOS_HANDOFF.md` first: it holds the rules for this port, the build order, and the formats the two apps must share.

## Where it stands

Stage 1 of the build order is built: the internet channel without push.

- Join a group with an invite code, switch between groups, and leave one.
- Send an EAM to the active group. For now the EAM is edited as plain text; the 9-line form is stage 2.
- Receive EAMs by syncing when the app opens or returns to the foreground, by pulling down on the Inbox, or with Sync Now.
- A `401` from the server (the device was removed) returns the app to the not-joined state.

Not built yet: the form and field parsing (stage 2), push (stage 3), QR invites (stage 4), and everything after.

## Layout

| Path | What it holds |
|---|---|
| `CAGEAM/Net/NetChannel.swift` | The internet channel: join, leave, send, sync. Counterpart of Android's `net/NetChannel.kt`. |
| `CAGEAM/Net/APIClient.swift` | JSON over HTTPS, and the request and response bodies. |
| `CAGEAM/Net/TokenStore.swift` | The device token, kept in the Keychain. |
| `CAGEAM/Data/` | The EAM text helpers and the SwiftData models for the Inbox and Sent lists. |
| `CAGEAM/AppModel.swift` | State behind the screens: status line, EAM counter, send flow. |
| `CAGEAM/UI/` | The four tabs: Send, Inbox, Sent, Internet. |
| `CAGEAMTests/` | Unit tests, plus end-to-end tests against a real server. |
| `CAGEAMUITests/` | One test that drives the app through join, send and receive. |

The Xcode project uses folder references, so a Swift file added to one of these folders joins its target without editing the project file.

## Running

Open `CAGEAM.xcodeproj` in Xcode 16 or later and run the `CAGEAM` scheme. It needs iOS 17 or later and runs in the simulator. No Apple Developer account is needed until push (stage 3) or a real iPhone is involved.

The app talks to the live server. A Debug build can be pointed elsewhere by setting `CAGEAM_SERVER_URL` in the scheme's environment variables.

## Testing

```
xcodebuild test -project CAGEAM.xcodeproj -scheme CAGEAM \
  -destination 'platform=iOS Simulator,name=iPhone 17' -parallel-testing-enabled NO
```

This runs the unit tests against a scripted server. They also check the EAM helpers against `../docs/eam-test-vectors.json`.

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
- **No push token is registered yet.** The app registers with an empty `pushToken`, so the server reports iPhones as not notified until stage 3.
