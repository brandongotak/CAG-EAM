import XCTest

/// Drives the real app (real database, real Keychain) against a CAG-EAM server:
/// join a group, send an EAM, and receive one from a device registered as Android.
///
/// Skipped unless a test server is supplied, normally a local `wrangler dev`:
///
///     TEST_RUNNER_CAGEAM_LIVE_SERVER=http://127.0.0.1:8787 \
///     TEST_RUNNER_CAGEAM_LIVE_INVITE=<invite code> xcodebuild test ...
///
/// Do not point it at the live server: every run registers devices and sends EAMs.
final class StageOneUITests: XCTestCase {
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

        // Join, unless this simulator is still joined from an earlier run.
        app.tabBars.buttons["Internet"].tap()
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

        // Send the blank template.
        app.tabBars.buttons["Send"].tap()
        app.buttons["Send EAM"].tap()
        XCTAssertTrue(status(in: app, startingWith: "Internet: sent to").waitForExistence(timeout: 10),
                      "status was: \(app.staticTexts["status"].label)")
        app.tabBars.buttons["Sent"].tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label ENDSWITH '· Sent'")).firstMatch
            .waitForExistence(timeout: 5))

        // A second device, registered the way the Android app does it, sends an EAM.
        let callsign = "DROID \(UUID().uuidString.prefix(6))"
        let registered = try await post(server + "/register", token: nil, json: [
            "inviteCode": invite, "name": callsign, "platform": "android", "pushToken": "",
        ])
        let token = try XCTUnwrap(registered["token"] as? String)
        let groupId = try XCTUnwrap((registered["group"] as? [String: Any])?["groupId"] as? Int)
        _ = try await post(server + "/groups/\(groupId)/messages", token: token, json: [
            "body": "CAG-EAM #77\nCallsign: \(callsign)\n1. Location: 38.8977, -77.0365", "eamNumber": 77,
        ])

        // With no push yet, the iPhone gets it on the next sync.
        app.tabBars.buttons["Internet"].tap()
        app.buttons["Sync Now"].tap()
        XCTAssertTrue(status(in: app, startingWith: "Received").waitForExistence(timeout: 10),
                      "status was: \(app.staticTexts["status"].label)")
        app.tabBars.buttons["Inbox"].tap()
        XCTAssertTrue(app.staticTexts["From \(callsign)"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["EAM #77"].exists)

        // It is still there after the app is closed and reopened, and is not fetched twice.
        app.terminate()
        app.launch()
        app.tabBars.buttons["Inbox"].tap()
        XCTAssertTrue(app.staticTexts["From \(callsign)"].waitForExistence(timeout: 5))
        XCTAssertEqual(app.staticTexts.matching(identifier: "From \(callsign)").count, 1)
    }

    @MainActor
    private func status(in app: XCUIApplication, startingWith prefix: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "identifier == 'status' AND label BEGINSWITH %@", prefix)).firstMatch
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
