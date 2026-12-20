import Foundation
import Testing
@testable import CAGEAM

/// End-to-end tests against a real CAG-EAM server, normally a local `wrangler dev`.
/// They are skipped unless both variables are passed to the test run:
///
///     TEST_RUNNER_CAGEAM_LIVE_SERVER=http://127.0.0.1:8787 \
///     TEST_RUNNER_CAGEAM_LIVE_INVITE=<invite code> xcodebuild test ...
///
/// Each run registers new devices in that group, so do not point it at the live server.
private enum Live {
    static var server: URL? {
        ProcessInfo.processInfo.environment["CAGEAM_LIVE_SERVER"].flatMap(URL.init(string:))
    }
    static var invite: String? {
        ProcessInfo.processInfo.environment["CAGEAM_LIVE_INVITE"]
    }
    /// Optional: the server's admin secret, to test removing a device.
    static var admin: String? {
        ProcessInfo.processInfo.environment["CAGEAM_LIVE_ADMIN"]
    }
}

@MainActor
// Serialized, and each test looks only at its own devices' EAMs: the tests share one group.
@Suite(.serialized, .enabled(if: Live.server != nil && Live.invite != nil))
struct LiveServerTests {
    private struct Phone {
        let tokens = InMemoryTokenStore()
        let store = FakeStore()
        let net: NetChannel
        let model: AppModel

        @MainActor init(api: APIClient) {
            let defaults = emptyDefaults()
            net = NetChannel(api: api, tokens: tokens, defaults: defaults, store: store)
            model = AppModel(net: net, defaults: defaults, store: store)
        }
    }

    private struct Receipts: Decodable {
        struct Receipt: Decodable {
            let name: String
            let status: String
        }
        let receipts: [Receipt]
    }

    @Test func twoPhonesExchangeAnEam() async throws {
        let api = APIClient(baseURL: try #require(Live.server))
        let invite = try #require(Live.invite)
        let run = UUID().uuidString.prefix(6)
        let alpha = Phone(api: api), bravo = Phone(api: api)

        await alpha.model.join(inviteCode: invite, name: "ALPHA \(run)")
        await bravo.model.join(inviteCode: invite, name: "BRAVO \(run)")
        let group = try #require(alpha.net.activeGroup)
        #expect(bravo.net.activeGroup == group)

        // Alpha sends; the server must accept it and count Bravo as a recipient.
        let body = "CAG-EAM\nCallsign: ALPHA \(run)\n1. Location: 38.8977, -77.0365"
        #expect(await alpha.model.sendEam(body), "\(alpha.model.status)")
        let numbered = try #require(alpha.store.sent.last).body
        #expect(numbered.hasPrefix("CAG-EAM #1\nCallsign: ALPHA \(run)"))

        // Bravo receives it exactly once, however often it syncs.
        let incoming = try await bravo.net.sync().filter { $0.senderName.hasSuffix(run) }
        #expect(incoming == [.init(senderName: "ALPHA \(run)", eamNumber: 1, groupName: group.name)])
        #expect(try await bravo.net.sync().isEmpty)
        let fromAlpha = bravo.store.received.filter { $0.senderName == "ALPHA \(run)" }
        #expect(fromAlpha.count == 1)
        let stored = try #require(fromAlpha.first)
        #expect(stored.body == numbered)
        #expect(stored.senderId == alpha.net.deviceId)
        #expect(abs(Double(stored.timestampMillis) / 1000 - Date().timeIntervalSince1970) < 120)

        // Alpha does not receive its own EAM.
        let before = alpha.store.received.count
        try await alpha.net.sync()
        #expect(alpha.store.received.count == before)

        // The server recorded Bravo's delivery receipt for that message.
        let page: API.MessagesResponse = try await api.request(
            "GET", "/groups/\(group.id)/messages?since=0", token: alpha.tokens.get()
        )
        let sent = try #require(page.messages.last { $0.senderId == alpha.net.deviceId })
        let receipts: Receipts = try await api.request(
            "GET", "/messages/\(sent.messageId)/receipts", token: alpha.tokens.get()
        )
        #expect(receipts.receipts.first { $0.name == "BRAVO \(run)" }?.status == "delivered")
    }

    @Test func anAndroidDevicesEamArrives() async throws {
        let api = APIClient(baseURL: try #require(Live.server))
        let invite = try #require(Live.invite)
        let run = UUID().uuidString.prefix(6)
        let iphone = Phone(api: api)
        await iphone.model.join(inviteCode: invite, name: "IPHONE \(run)")
        let group = try #require(iphone.net.activeGroup)

        // A device registered the way the Android app does it, sending a full verbose EAM.
        let android: API.RegisterResponse = try await api.request(
            "POST", "/register", token: nil,
            body: API.RegisterRequest(inviteCode: invite, name: "DROID \(run)", platform: "android", pushToken: "")
        )
        let body = "CAG-EAM #12\nCallsign: DROID \(run)\n1. Location: 38.8977, -77.0365\n"
            + "2. Group #: 4 / 2 defense capable\n3. Security Status: Green\n4. Security Capability: Green\n"
            + "5. Preparedness Status: Green\n6. Medical Status: Green\n7. Mobility Status: Green\n"
            + "8. Comms Status: Green\n9. Comms Method: GMRS 15"
        let _: API.SendResponse = try await api.request(
            "POST", "/groups/\(group.id)/messages", token: android.token,
            body: API.SendRequest(body: body, eamNumber: 12)
        )

        let incoming = try await iphone.net.sync().filter { $0.senderName.hasSuffix(run) }
        #expect(incoming == [.init(senderName: "DROID \(run)", eamNumber: 12, groupName: group.name)])
        #expect(iphone.store.received.filter { $0.senderName == "DROID \(run)" }.map(\.body) == [body])
    }

    @Test func aRemovedDeviceIsSentBackToNotJoined() async throws {
        let api = APIClient(baseURL: try #require(Live.server))
        let invite = try #require(Live.invite)
        guard let admin = Live.admin else { return }
        let phone = Phone(api: api)
        await phone.model.join(inviteCode: invite, name: "GONE \(UUID().uuidString.prefix(6))")
        let deviceId = try #require(phone.net.deviceId)

        let _: API.Ignored = try await api.request("DELETE", "/admin/devices/\(deviceId)", token: admin)

        await phone.model.syncNow()
        #expect(!phone.net.registered)
        #expect(phone.net.groups.isEmpty)
        #expect(phone.tokens.get() == nil)
    }
}
