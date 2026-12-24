import CoreLocation
import UIKit
import XCTest

/// Drives the real app (real database, real Keychain) against a CAG-EAM server:
/// join a group, fill line 1 from GPS, build and send an EAM with the form, receive one
/// from a device registered as Android, and see it on the dashboard and the map.
///
/// Skipped unless a test server is supplied, normally a local `wrangler dev`:
///
///     TEST_RUNNER_CAGEAM_LIVE_SERVER=http://127.0.0.1:8787 \
///     TEST_RUNNER_CAGEAM_LIVE_INVITE=<invite code> xcodebuild test ...
///
/// Do not point it at the live server: every run registers devices and sends EAMs.
final class AppFlowUITests: XCTestCase {
    @MainActor
    func testJoinSendAndReceive() async throws {
        let environment = ProcessInfo.processInfo.environment
        guard let server = environment["CAGEAM_LIVE_SERVER"], let invite = environment["CAGEAM_LIVE_INVITE"] else {
            throw XCTSkip("No test server supplied.")
        }
        continueAfterFailure = false

        let app = XCUIApplication()
        app.launchEnvironment["CAGEAM_SERVER_URL"] = server
        app.launch()

        // The app opens on the dashboard.
        XCTAssertTrue(app.navigationBars["EAM Dashboard"].waitForExistence(timeout: 10))

        // Join, unless this simulator is still joined from an earlier run.
        tab(app, "Settings").tap()
        let name = app.textFields["name"]
        if name.waitForExistence(timeout: 3) {
            name.tap()
            name.typeText("IPHONE UI")
            let code = app.textFields["inviteCode"]
            code.tap()
            code.typeText(invite.lowercased())   // the field must uppercase it
            app.buttons["Join Group"].tap()
            XCTAssertTrue(status(in: app, startingWith: "Joined internet group").waitForExistence(timeout: 10),
                          "status was: \(app.staticTexts["status"].label)")
        }
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Joined as'")).firstMatch.exists)

        // Once joined, the app asks to send notifications (only where push is set up, and
        // only the first time). Allow it, and check the Settings tab reports the result.
        let allow = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow"]
        if allow.waitForExistence(timeout: 5) {
            allow.tap()
            let on = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'On. New EAMs alert'")).firstMatch
            XCTAssertTrue(scroll(app, to: on).exists)
        }

        // The group's invite can be shown as a QR code with the code beneath it.
        scroll(app, to: app.buttons["Invite QR"]).tap()
        XCTAssertTrue(app.images["inviteQrImage"].waitForExistence(timeout: 10))
        XCTAssertEqual(app.staticTexts["inviteQrCode"].label, invite)
        screenshot(app, "0 invite qr")
        app.buttons["Done"].tap()
        // The simulator has no camera, so scanning must say so instead of opening.
        scroll(app, to: app.buttons["Scan Invite QR"]).tap()
        XCTAssertTrue(status(in: app, startingWith: "QR scanner is not available").waitForExistence(timeout: 5),
                      "status was: \(app.staticTexts["status"].label)")

        // Build an EAM with the form.
        // People to text: a contact, a group, and the contact put in the group.
        scroll(app, to: app.buttons["Groups & Contacts"]).tap()
        let contactName = app.textFields["contactName"]
        XCTAssertTrue(contactName.waitForExistence(timeout: 5))
        contactName.tap()
        contactName.typeText("Ann")
        let contactNumber = app.textFields["contactNumber"]
        contactNumber.tap()
        contactNumber.typeText("5550101")
        app.buttons["addContact"].tap()
        let newGroup = app.textFields["newGroup"]
        newGroup.tap()
        newGroup.typeText("Team")
        app.buttons["addGroup"].tap()
        app.buttons["Done"].tap()
        XCTAssertTrue(app.staticTexts["Ann"].waitForExistence(timeout: 5),
                      "texts on screen: \(app.staticTexts.allElementsBoundByIndex.map(\.label))")
        XCTAssertTrue(app.staticTexts["5550101"].exists)
        app.staticTexts["Team"].tap()
        let notMember = app.buttons["Ann, not in group"]
        XCTAssertTrue(notMember.waitForExistence(timeout: 5))
        notMember.tap()
        XCTAssertTrue(app.buttons["Ann, in group"].waitForExistence(timeout: 5))
        screenshot(app, "0 group members")
        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(contactName.waitForExistence(timeout: 5))
        screenshot(app, "0 contacts")
        app.navigationBars.buttons.firstMatch.tap()

        // The simulator has no Bluetooth, so looking for a radio must say so.
        scroll(app, to: app.buttons["Find Radios"]).tap()
        XCTAssertTrue(app.staticTexts["Bluetooth is not available on this device."].waitForExistence(timeout: 10),
                      app.debugDescription)
        screenshot(app, "0 mesh settings")
        // The app's version is the last thing on the tab.
        let version = scroll(app, to: app.staticTexts["version"]).label
        XCTAssertNotNil(version.wholeMatch(of: /CAG-EAM \d+\.\d+\.\d+ \(\d+\)/), version)
        screenshot(app, "0 version")

        // The Send tab asks for the phone's position the first time, then shows it live.
        XCUIDevice.shared.location = XCUILocation(location: CLLocation(latitude: 38.8977, longitude: -77.0365))
        tab(app, "Send").tap()
        let allowLocation = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow While Using App"]
        if allowLocation.waitForExistence(timeout: 5) { allowLocation.tap() }
        let gpsLine = app.staticTexts["gpsLine"]
        XCTAssertTrue(gpsLine.waitForExistence(timeout: 20), app.debugDescription)
        XCTAssertEqual(gpsLine.label, "38.897700, -77.036500")
        XCTAssertEqual(app.staticTexts["gpsMgrs"].label, "18S UJ 23394 07395")
        screenshot(app, "1 gps")
        // Fill Location offers the position three ways and writes the chosen one into line 1.
        app.buttons["Fill Location"].tap()
        XCTAssertTrue(app.buttons["fill MGRS"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["fill Deg/Min/Sec"].exists)
        screenshot(app, "1 fill location")
        app.buttons["fill Decimal Degrees"].tap()

        // Someone in the phone's own contacts can be picked, and becomes the recipient.
        // The simulator comes with sample contacts; this one has a single number.
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Send by SMS'")).firstMatch.tap()
        app.buttons["Individual"].tap()
        app.buttons["Pick from Phone Contacts…"].tap()
        let sample = app.descendants(matching: .any).matching(NSPredicate(format: "label == 'Anna Haro'")).firstMatch
        XCTAssertTrue(sample.waitForExistence(timeout: 15), app.debugDescription)
        screenshot(app, "1 pick contact")
        sample.tap()
        let picked = app.staticTexts.matching(NSPredicate(format: "identifier == 'destination' AND label CONTAINS 'by SMS to Anna Haro'")).firstMatch
        XCTAssertTrue(picked.waitForExistence(timeout: 10), app.debugDescription)
        screenshot(app, "1 picked contact")

        // Choose the SMS group as well as the internet group.
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Send by SMS'")).firstMatch.tap()
        app.buttons["Group"].tap()
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Group'")).firstMatch.tap()
        app.buttons["Team"].tap()
        // With no radio, the mesh switch cannot be turned on.
        let meshSwitch = app.switches.matching(NSPredicate(format: "label CONTAINS 'Send via Meshtastic'")).firstMatch
        XCTAssertTrue(meshSwitch.exists)
        XCTAssertFalse(meshSwitch.isEnabled)
        let destination = app.staticTexts["destination"]
        XCTAssertTrue(destination.label.hasSuffix("and by SMS to Team (1)."), destination.label)
        screenshot(app, "1 sms target")

        let callsign = app.textFields["callsign"]
        callsign.tap()
        callsign.typeText("UI \(UUID().uuidString.prefix(4))")
        app.buttons["Done"].tap()
        scroll(app, to: app.buttons["Line 3: Security Status: Red"]).tap()
        screenshot(app, "1 form")
        scroll(app, to: app.buttons["Add Comms Method"]).tap()
        let detail = app.textFields["commsDetail"]
        XCTAssertTrue(detail.waitForExistence(timeout: 5))
        detail.tap()
        detail.typeText("3")
        app.buttons["Add"].tap()

        let preview = scroll(app, to: app.staticTexts["preview"]).label
        screenshot(app, "2 preview")
        XCTAssertTrue(preview.hasPrefix("CAG-EAM\nCallsign: UI "), preview)
        XCTAssertTrue(preview.contains("\n1. Location: 38.897700, -77.036500\n"), preview)
        XCTAssertTrue(preview.contains("\n3. Security Status: Red\n4. Security Capability: Green\n"), preview)
        XCTAssertTrue(preview.hasSuffix("\n8. Comms Status: Yellow\n9. Comms Method: FRS 3"), preview)

        // Send it.
        // The Send button below the preview; the one at the top has scrolled out of existence.
        scroll(app, to: app.buttons["Send EAM"].firstMatch).tap()
        // The simulator cannot send texts, so SMS is skipped and the internet send goes ahead.
        XCTAssertTrue(status(in: app, startingWith: "SMS skipped: this device cannot send text messages.\nInternet: sent to")
            .waitForExistence(timeout: 10), "status was: \(app.staticTexts["status"].label)")

        // The tools under the form. Speak reads the EAM aloud; the simulator has no compass.
        scroll(app, to: app.buttons["Speak"]).tap()
        XCTAssertTrue(status(in: app, startingWith: "Speaking EAM").waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Stop"].waitForExistence(timeout: 5))
        app.buttons["Stop"].tap()
        XCTAssertTrue(app.buttons["Speak"].waitForExistence(timeout: 5))
        app.buttons["Compass"].tap()
        XCTAssertTrue(status(in: app, startingWith: "Compass sensor not available").waitForExistence(timeout: 5),
                      "status was: \(app.staticTexts["status"].label)")

        tab(app, "Sent").tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'EAM #' AND label CONTAINS ' to Internet: '"))
            .firstMatch.waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Sent"].exists)

        // A second device, registered the way the Android app does it, sends a full EAM.
        let droid = "DROID \(UUID().uuidString.prefix(6))"
        let registered = try await post(server + "/register", token: nil, json: [
            "inviteCode": invite, "name": "Pixel", "platform": "android", "pushToken": "",
        ])
        let token = try XCTUnwrap(registered["token"] as? String)
        let groupId = try XCTUnwrap((registered["group"] as? [String: Any])?["groupId"] as? Int)
        let body = "CAG-EAM #77\nCallsign: \(droid)\n1. Location: 39.7392, -104.9903\n"
            + "2. Group #: 4 / 2 defense capable\n3. Security Status: Yellow\n4. Security Capability: Green\n"
            + "5. Preparedness Status: Green\n6. Medical Status: Red\n7. Mobility Status: Green\n"
            + "8. Comms Status: Green\n9. Comms Method: GMRS 15"
        _ = try await post(server + "/groups/\(groupId)/messages", token: token, json: ["body": body, "eamNumber": 77])

        // With no push yet, the iPhone gets it on the next sync.
        tab(app, "Settings").tap()
        scroll(app, to: app.buttons["Sync Now"]).tap()
        XCTAssertTrue(status(in: app, startingWith: "Received").waitForExistence(timeout: 10),
                      "status was: \(app.staticTexts["status"].label)")

        // The inbox shows it under the callsign in the EAM, with its fields parsed.
        tab(app, "Inbox").tap()

        // An EAM that came as a text message is added by pasting it in.
        app.buttons["Paste-In"].tap()
        let pasteText = app.textViews["pasteText"]
        XCTAssertTrue(pasteText.waitForExistence(timeout: 5))
        pasteText.tap()
        pasteText.typeText("hello")
        app.buttons["Save"].tap()
        XCTAssertTrue(app.staticTexts["Text must start with CAG-EAM to save."].waitForExistence(timeout: 5))
        pasteText.typeText(XCUIKeyboardKey.delete.rawValue + XCUIKeyboardKey.delete.rawValue + XCUIKeyboardKey.delete.rawValue
            + XCUIKeyboardKey.delete.rawValue + XCUIKeyboardKey.delete.rawValue)
        let pasted = "PASTED \(UUID().uuidString.prefix(4))"
        pasteText.typeText("CAG-EAM #5\nCallsign: \(pasted)\n6. Medical Status: Yellow")
        screenshot(app, "3 paste-in")
        app.buttons["Save"].tap()
        XCTAssertTrue(app.staticTexts["\(pasted) — EAM #5"].waitForExistence(timeout: 5), app.debugDescription)

        let row = app.staticTexts["\(droid) — EAM #77"]
        XCTAssertTrue(row.waitForExistence(timeout: 5))
        // Each says how it arrived.
        for channel in ["via Internet · ", "via Pasted · "] {
            XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", channel)).firstMatch.exists, channel)
        }
        screenshot(app, "3 inbox")
        row.tap()
        XCTAssertTrue(app.navigationBars["EAM #77"].waitForExistence(timeout: 5), app.debugDescription)
        for expected in [droid, "Pixel", "39.7392, -104.9903", "Security Status: Yellow", "Medical Status: Red"] {
            let found = app.descendants(matching: .any)
                .matching(NSPredicate(format: "label CONTAINS %@ OR value CONTAINS %@", expected, expected)).firstMatch
            XCTAssertTrue(found.exists, "detail screen should show \(expected)\n\(app.debugDescription)")
        }

        screenshot(app, "4 detail")

        // The dashboard counts it: Medical Status lists the sender under Red.
        tab(app, "Dashboard").tap()
        XCTAssertTrue(app.staticTexts["dashboardCount"].waitForExistence(timeout: 5))
        screenshot(app, "5 dashboard")
        // An iPad also turns sideways. An iPhone stays upright.
        if UIDevice.current.userInterfaceIdiom == .pad {
            XCUIDevice.shared.orientation = .landscapeLeft
            sleep(2)  // let the turn finish, or the pictures are of a half-turned screen
            XCTAssertTrue(app.staticTexts["dashboardCount"].waitForExistence(timeout: 5))
            screenshot(app, "5 dashboard landscape")
            tab(app, "Send").tap()
            XCTAssertTrue(app.buttons["Send EAM"].waitForExistence(timeout: 5))
            screenshot(app, "5 send landscape")
            tab(app, "Settings").tap()
            screenshot(app, "5 settings landscape")
            XCUIDevice.shared.orientation = .portrait
            tab(app, "Dashboard").tap()
        }
        let medical = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Medical Status: '")).firstMatch
        scroll(app, to: medical).tap()
        XCTAssertTrue(app.navigationBars["Medical Status"].waitForExistence(timeout: 5))
        XCTAssertTrue(scroll(app, to: app.staticTexts[droid]).exists)
        screenshot(app, "6 dashboard detail")
        app.buttons["Done"].tap()

        // The map has a marker for it, because its line 1 begins with decimal coordinates.
        tab(app, "Send").tap()
        scroll(app, to: app.buttons["Map"]).tap()
        XCTAssertTrue(app.buttons["Close Map"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.staticTexts["mapEmpty"].exists)
        sleep(3)   // let the map draw before the picture
        screenshot(app, "7 map")
        app.buttons["Close Map"].tap()

        // It is still there after the app is closed and reopened, and is not fetched twice.
        app.terminate()
        app.launch()
        tab(app, "Inbox").tap()
        XCTAssertTrue(row.waitForExistence(timeout: 5))
        XCTAssertEqual(app.staticTexts.matching(identifier: "\(droid) — EAM #77").count, 1)
    }

    /// A tab's button. The tabs are a bar at the bottom on iPhone and at the top on iPad,
    /// where they are not inside a tab bar element.
    @MainActor
    private func tab(_ app: XCUIApplication, _ name: String) -> XCUIElement {
        let inBar = app.tabBars.buttons[name]
        return inBar.exists ? inBar : app.buttons[name].firstMatch
    }

    @MainActor
    private func status(in app: XCUIApplication, startingWith prefix: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "identifier == 'status' AND label BEGINSWITH %@", prefix)).firstMatch
    }

    /// Keeps a picture of the screen in the test results.
    @MainActor
    private func screenshot(_ app: XCUIApplication, _ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    /// Scrolls down, then back up, until the element is on screen. Form rows do not exist until they are near it.
    @MainActor
    @discardableResult
    private func scroll(_ app: XCUIApplication, to element: XCUIElement) -> XCUIElement {
        for _ in 0..<12 where !(element.exists && element.isHittable) {
            app.swipeUp(velocity: .slow)
        }
        // Not below: look above.
        for _ in 0..<24 where !(element.exists && element.isHittable) {
            app.swipeDown(velocity: .slow)
        }
        XCTAssertTrue(element.exists && element.isHittable, "could not scroll to \(element)")
        return element
    }
}

/// Plain JSON POST, standing in for a second phone.
private func post(_ url: String, token: String?, json: [String: Any]) async throws -> [String: Any] {
    var request = URLRequest(url: try XCTUnwrap(URL(string: url)))
    request.httpMethod = "POST"
    request.setValue("application/json", forHTTPHeaderField: "Content-Type")
    if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
    request.httpBody = try JSONSerialization.data(withJSONObject: json)
    let (data, response) = try await URLSession.shared.data(for: request)
    XCTAssertEqual((response as? HTTPURLResponse)?.statusCode, 201, String(decoding: data, as: UTF8.self))
    return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any])
}
