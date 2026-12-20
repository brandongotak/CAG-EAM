import CoreLocation
import XCTest

/// Takes the App Store screenshots: joins a group on a test server, has seven made-up
/// members send EAMs, and photographs the main screens. The pictures are kept in the test
/// results; see "App Store screenshots" in the README for how to get them out.
///
/// Skipped unless a test server and an invite to an empty group on it are supplied:
///
///     TEST_RUNNER_CAGEAM_SHOTS_SERVER=http://127.0.0.1:8787 \
///     TEST_RUNNER_CAGEAM_SHOTS_INVITE=<invite code> xcodebuild test ...
///
/// Run it on a simulator the app is not installed on. Do not point it at the live server.
final class ScreenshotUITests: XCTestCase {
    /// Callsign, position, group line, the six statuses in order, comms method.
    private let members: [(String, String, String, [String], String)] = [
        ("BRAVO 2", "35.2105, -111.6402", "4 / 3", ["Green", "Green", "Green", "Green", "Green", "Green"], "GMRS 15"),
        ("HAWK 1", "35.1871, -111.6718", "2 / 2", ["Yellow", "Green", "Green", "Green", "Green", "Yellow"], "FRS 3"),
        ("SIERRA 4", "35.2262, -111.6159", "5 / 2", ["Green", "Green", "Yellow", "Red", "Yellow", "Green"], "GMRS 15"),
        ("MESA 7", "35.1729, -111.6295", "3 / 2", ["Green", "Green", "Green", "Yellow", "Green", "Green"], "HAM 146.520"),
        ("ECHO 3", "35.2018, -111.7034", "6 / 4", ["Red", "Yellow", "Green", "Green", "Green", "Yellow"], "GMRS 15"),
        ("PINE 5", "35.2390, -111.6611", "2 / 1", ["Green", "Green", "Green", "Green", "Yellow", "Green"], "FRS 3"),
        ("DELTA 9", "35.1640, -111.6820", "4 / 4", ["Green", "Green", "Green", "Green", "Green", "Green"], "HAM 146.520"),
    ]

    @MainActor
    func testTakeScreenshots() async throws {
        let environment = ProcessInfo.processInfo.environment
        guard let server = environment["CAGEAM_SHOTS_SERVER"], let invite = environment["CAGEAM_SHOTS_INVITE"] else {
            throw XCTSkip("No screenshot server supplied.")
        }
        continueAfterFailure = false

        let app = XCUIApplication()
        app.launchEnvironment["CAGEAM_SERVER_URL"] = server
        app.launch()
        XCTAssertTrue(app.navigationBars["EAM Dashboard"].waitForExistence(timeout: 10))

        // Join the group.
        tab(app, "Settings").tap()
        let name = app.textFields["name"]
        XCTAssertTrue(name.waitForExistence(timeout: 5), "Already joined: run on a simulator without the app.")
        name.tap()
        name.typeText("RANGER 6")
        let code = app.textFields["inviteCode"]
        code.tap()
        code.typeText(invite)
        app.buttons["Join Group"].tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Joined as'")).firstMatch
            .waitForExistence(timeout: 10))
        let allow = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow"]
        if allow.waitForExistence(timeout: 5) { allow.tap() }

        // The other members report in.
        for (index, member) in members.enumerated() {
            let registered = try await seedPost(server + "/register", token: nil, json: [
                "inviteCode": invite, "name": member.0, "platform": "android", "pushToken": "",
            ])
            let token = try XCTUnwrap(registered["token"] as? String)
            let groupId = try XCTUnwrap((registered["group"] as? [String: Any])?["groupId"] as? Int)
            let number = 11 + index * 3
            let s = member.3
            let body = "CAG-EAM #\(number)\nCallsign: \(member.0)\n1. Location: \(member.1)\n"
                + "2. Group #: \(member.2) defense capable\n3. Security Status: \(s[0])\n"
                + "4. Security Capability: \(s[1])\n5. Preparedness Status: \(s[2])\n6. Medical Status: \(s[3])\n"
                + "7. Mobility Status: \(s[4])\n8. Comms Status: \(s[5])\n9. Comms Method: \(member.4)"
            _ = try await seedPost(server + "/groups/\(groupId)/messages", token: token,
                                   json: ["body": body, "eamNumber": number])
        }
        scroll(app, to: app.buttons["Sync Now"]).tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "identifier == 'status' AND label BEGINSWITH 'Received'"))
            .firstMatch.waitForExistence(timeout: 10), "status was: \(app.staticTexts["status"].label)")

        // Dashboard, and who is behind one gauge.
        tab(app, "Dashboard").tap()
        XCTAssertTrue(app.staticTexts["dashboardCount"].waitForExistence(timeout: 5))
        sleep(1)
        screenshot("01 dashboard")
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Medical Status: '")).firstMatch.tap()
        XCTAssertTrue(app.navigationBars["Medical Status"].waitForExistence(timeout: 5))
        sleep(1)
        screenshot("06 gauge detail")
        app.buttons["Done"].tap()

        // Inbox, and one EAM in full.
        tab(app, "Inbox").tap()
        let row = app.staticTexts["SIERRA 4 — EAM #17"]
        XCTAssertTrue(row.waitForExistence(timeout: 5))
        screenshot("03 inbox")
        row.tap()
        XCTAssertTrue(app.navigationBars["EAM #17"].waitForExistence(timeout: 5))
        sleep(1)
        screenshot("04 eam detail")
        app.navigationBars.buttons.firstMatch.tap()

        // The form, part filled in.
        XCUIDevice.shared.location = XCUILocation(location: CLLocation(latitude: 35.1983, longitude: -111.6513))
        tab(app, "Send").tap()
        let allowLocation = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow While Using App"]
        if allowLocation.waitForExistence(timeout: 5) { allowLocation.tap() }
        XCTAssertTrue(app.staticTexts["gpsLine"].waitForExistence(timeout: 20))
        app.buttons["Fill Location"].tap()
        XCTAssertTrue(app.buttons["fill MGRS"].waitForExistence(timeout: 5))
        app.buttons["fill MGRS"].tap()
        let callsign = app.textFields["callsign"]
        callsign.tap()
        callsign.typeText("RANGER 6")
        app.textFields["people"].tap()
        app.textFields["people"].typeText("4")
        app.textFields["defenseCapable"].tap()
        app.textFields["defenseCapable"].typeText("3")
        app.buttons["Done"].tap()
        scroll(app, to: app.buttons["Line 6: Medical Status: Yellow"]).tap()
        scroll(app, to: app.buttons["Add Comms Method"]).tap()
        let detail = app.textFields["commsDetail"]
        XCTAssertTrue(detail.waitForExistence(timeout: 5))
        detail.tap()
        detail.typeText("3")
        app.buttons["Add"].tap()
        scroll(app, to: app.staticTexts["preview"])
        sleep(1)
        screenshot("07 eam preview")
        scroll(app, to: app.staticTexts["destination"])
        app.swipeDown()
        sleep(1)
        screenshot("02 send")

        // The map of where members reported from.
        scroll(app, to: app.buttons["Map"]).tap()
        XCTAssertTrue(app.buttons["Close Map"].waitForExistence(timeout: 5))
        sleep(6)   // let the map draw
        screenshot("05 map")
        app.buttons["Close Map"].tap()
    }

    /// A tab's button: in the tab bar on iPhone, at the top of the screen on iPad.
    @MainActor
    private func tab(_ app: XCUIApplication, _ name: String) -> XCUIElement {
        let inBar = app.tabBars.buttons[name]
        return inBar.exists ? inBar : app.buttons[name].firstMatch
    }

    @MainActor
    private func screenshot(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    /// Scrolls down, then back up, until the element is on screen.
    @MainActor
    @discardableResult
    private func scroll(_ app: XCUIApplication, to element: XCUIElement) -> XCUIElement {
        for _ in 0..<12 where !(element.exists && element.isHittable) { app.swipeUp(velocity: .slow) }
        for _ in 0..<24 where !(element.exists && element.isHittable) { app.swipeDown(velocity: .slow) }
        XCTAssertTrue(element.exists && element.isHittable, "could not scroll to \(element)")
        return element
    }
}

/// Plain JSON POST, standing in for another member's phone.
private func seedPost(_ url: String, token: String?, json: [String: Any]) async throws -> [String: Any] {
    var request = URLRequest(url: try XCTUnwrap(URL(string: url)))
    request.httpMethod = "POST"
    request.setValue("application/json", forHTTPHeaderField: "Content-Type")
    if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
    request.httpBody = try JSONSerialization.data(withJSONObject: json)
    let (data, response) = try await URLSession.shared.data(for: request)
    XCTAssertEqual((response as? HTTPURLResponse)?.statusCode, 201, String(decoding: data, as: UTF8.self))
    return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any])
}
