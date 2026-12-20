import Foundation
import Testing
@testable import CAGEAM

private let registerReply = #"{"deviceId":42,"token":"secret-token","group":{"groupId":1,"name":"Home"}}"#

/// A server with one group and the given messages, as seen by device 42.
private func server(messages: [String] = []) -> @Sendable (StubServer.Call) -> StubServer.Reply {
    { call in
        switch call.line {
        case "POST /register":
            return .init(status: 201, json: registerReply)
        case "GET /groups/1/messages?since=0":
            return .init(json: #"{"messages":[\#(messages.joined(separator: ","))]}"#)
        case let line where line.hasPrefix("GET /groups/1/messages"):
            return .init(json: #"{"messages":[]}"#)
        default:
            return .init(json: #"{"ok":true}"#)
        }
    }
}

/// The internet channel against a scripted server. Serialized because the stub is shared.
@MainActor
@Suite(.serialized)
struct NetChannelTests {
    let store = FakeStore()
    let defaults = emptyDefaults()
    let tokens = InMemoryTokenStore()

    private func channel(_ api: APIClient) -> NetChannel {
        NetChannel(api: api, tokens: tokens, defaults: defaults, store: store)
    }

    @Test func firstJoinRegistersAsAnIosDevice() async throws {
        let net = channel(StubServer.start(server()))
        let name = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        #expect(name == "Home")
        #expect(net.registered)
        #expect(net.deviceId == 42)
        #expect(net.deviceName == "BRAVO 2")
        #expect(net.groups == [.init(id: 1, name: "Home")])
        #expect(net.activeGroup?.id == 1)
        #expect(tokens.get() == "secret-token")

        let register = try #require(StubServer.calls.first)
        #expect(register.line == "POST /register")
        #expect(register.token == nil)
        #expect(register.json == ["inviteCode": "ABCDEFGHJK", "name": "BRAVO 2", "platform": "ios", "pushToken": ""])
        // Joining pulls the group's recent EAMs.
        #expect(StubServer.calls.map(\.line).contains("GET /groups/1/messages?since=0"))
    }

    @Test func stateSurvivesARestart() async throws {
        let api = StubServer.start(server())
        _ = try await channel(api).join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        let relaunched = channel(api)
        #expect(relaunched.deviceId == 42)
        #expect(relaunched.deviceName == "BRAVO 2")
        #expect(relaunched.groups == [.init(id: 1, name: "Home")])
        #expect(relaunched.activeGroupId == 1)
    }

    @Test func secondGroupUsesJoinWithTheToken() async throws {
        let net = channel(StubServer.start { call in
            switch call.line {
            case "POST /register": .init(status: 201, json: registerReply)
            case "POST /groups/join": .init(json: #"{"group":{"groupId":2,"name":"Neighbours"}}"#)
            default: .init(json: #"{"messages":[]}"#)
            }
        })
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")
        let name = try await net.join(inviteCode: "ZZZZZZZZZZ", name: "ignored")

        #expect(name == "Neighbours")
        #expect(net.groups.map(\.id) == [1, 2])
        #expect(net.activeGroup?.id == 1, "the first group joined stays active")
        let join = try #require(StubServer.calls.first { $0.line == "POST /groups/join" })
        #expect(join.token == "secret-token")
        #expect(join.json == ["inviteCode": "ZZZZZZZZZZ"])
        #expect(StubServer.calls.filter { $0.line == "POST /register" }.count == 1)
    }

    @Test func wrongInviteCodeLeavesTheAppNotJoined() async {
        let net = channel(StubServer.start { _ in .init(status: 403, json: #"{"error":"Invalid invite code"}"#) })
        await #expect(throws: ApiError(code: 403, message: "Invalid invite code")) {
            try await net.join(inviteCode: "WRONGCODE1", name: "BRAVO 2")
        }
        #expect(!net.registered)
        #expect(tokens.get() == nil)
    }

    @Test func syncStoresNewEamsAndReportsThemDelivered() async throws {
        let net = channel(StubServer.start(server(messages: [
            messageJSON(id: 5),
            messageJSON(id: 6, senderId: 42, sender: "BRAVO 2"),   // this device's own EAM
            messageJSON(id: 7, body: "Not an EAM"),
            messageJSON(id: 8, sender: "CHARLIE 3"),
        ])))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        #expect(store.received.map(\.body) == ["CAG-EAM #5\nCallsign: ALPHA 1", "CAG-EAM #8\nCallsign: CHARLIE 3"])
        #expect(store.received.first?.senderId == 7)
        #expect(store.received.first?.timestampMillis == 1_766_000_000_000)
        let receipts = StubServer.calls.filter { $0.path.hasSuffix("/receipts") }
        #expect(receipts.map(\.line) == ["POST /messages/5/receipts", "POST /messages/8/receipts"])
        #expect(receipts.allSatisfy { $0.json == ["status": "delivered"] })

        // The next sync asks only for what came after the highest id seen, own and non-EAM included.
        let again = try await net.sync()
        #expect(again.isEmpty)
        #expect(StubServer.calls.last?.line == "GET /groups/1/messages?since=8")
        #expect(store.received.count == 2)
    }

    @Test func syncKeepsFetchingWhileAPageIsFull() async throws {
        let net = channel(StubServer.start { call in
            switch call.line {
            case "POST /register":
                .init(status: 201, json: registerReply)
            case "GET /groups/1/messages?since=0":
                .init(json: #"{"messages":[\#((1...100).map { messageJSON(id: $0) }.joined(separator: ","))]}"#)
            case "GET /groups/1/messages?since=100":
                .init(json: #"{"messages":[\#(messageJSON(id: 101))]}"#)
            default:
                .init(json: #"{"messages":[]}"#)
            }
        })
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        #expect(store.received.count == 101)
        let fetches = StubServer.calls.map(\.line).filter { $0.hasPrefix("GET /groups/1/messages") }
        #expect(fetches == ["GET /groups/1/messages?since=0", "GET /groups/1/messages?since=100"])
    }

    @Test func overlappingSyncsDoNotStoreAnEamTwice() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        // A new EAM arrives; the server now returns it for any `since` below 9.
        _ = StubServer.start { call in
            if call.line.hasPrefix("GET /groups/1/messages"), !call.path.hasSuffix("since=9") {
                return .init(json: #"{"messages":[\#(messageJSON(id: 9))]}"#)
            }
            return .init(json: #"{"messages":[]}"#)
        }
        async let first = net.sync()
        async let second = net.sync()
        async let third = net.sync()
        let results = try await [first, second, third]

        #expect(results.map(\.count).reduce(0, +) == 1)
        #expect(store.received.count == 1)
    }

    @Test func aFailedSyncChangesNothingAndTheNextOneRecovers() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        _ = StubServer.start { _ in .init(offline: true) }
        await #expect(throws: URLError.self) { try await net.sync() }
        #expect(net.registered)

        _ = StubServer.start(server(messages: [messageJSON(id: 3)]))
        let recovered = try await net.sync()
        #expect(recovered == [.init(senderName: "ALPHA 1", eamNumber: 3, groupName: "Home")])
    }

    @Test func a401ReturnsTheAppToNotJoined() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        _ = StubServer.start { _ in .init(status: 401, json: #"{"error":"Unknown device"}"#) }
        await #expect(throws: ApiError(code: 401, message: "Unknown device")) { try await net.sync() }

        #expect(!net.registered)
        #expect(net.groups.isEmpty)
        #expect(net.activeGroup == nil)
        #expect(tokens.get() == nil)
        #expect(defaults.dictionaryRepresentation().keys.filter { $0.hasPrefix("net.") }.isEmpty)
    }

    @Test func leavingDropsTheGroup() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")
        try await net.leave(groupId: 1)

        #expect(StubServer.calls.last?.line == "DELETE /groups/1/membership")
        #expect(net.groups.isEmpty)
        #expect(net.activeGroup == nil)
        #expect(net.registered, "leaving a group does not unregister the device")
    }

    @Test func aTokenLeftAfterReinstallRestoresTheDevice() async throws {
        try tokens.set("secret-token")   // Keychain kept it; everything else is gone
        let net = channel(StubServer.start { call in
            switch call.line {
            case "GET /groups": .init(json: #"{"deviceId":42,"name":"BRAVO 2","groups":[{"groupId":1,"name":"Home"}]}"#)
            default: .init(json: #"{"messages":[]}"#)
            }
        })
        #expect(!net.registered)
        try await net.sync()

        #expect(net.deviceId == 42)
        #expect(net.deviceName == "BRAVO 2")
        #expect(net.groups == [.init(id: 1, name: "Home")])
    }

    @Test func inviteCodeIsFetchedForAJoinedGroup() async throws {
        let net = channel(StubServer.start { call in
            switch call.line {
            case "POST /register": .init(status: 201, json: registerReply)
            case "GET /groups/1/invite": .init(json: #"{"groupId":1,"name":"Home","inviteCode":"ABCDEFGHJK"}"#)
            default: .init(json: #"{"messages":[]}"#)
            }
        })
        let model = AppModel(net: net, defaults: defaults, store: store)
        await model.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        let invite = await model.invite(for: .init(id: 1, name: "Home"))
        #expect(invite == .init(groupName: "Home", code: "ABCDEFGHJK"))
        #expect(StubServer.calls.last?.token == "secret-token")

        _ = StubServer.start { _ in .init(offline: true) }
        #expect(await model.invite(for: .init(id: 1, name: "Home")) == nil)
        #expect(model.status == "Could not load the invite: no connection to the server")
    }

    @Test func scannedTextFillsTheCodeOnlyIfItIsAnInvite() async {
        let model = AppModel(net: channel(StubServer.start(server())), defaults: defaults, store: store)
        #expect(model.inviteScanned("cageam-invite:abcdefghjk") == "ABCDEFGHJK")
        #expect(model.status == "Invite scanned. Tap Join Group.")
        #expect(model.inviteScanned("https://example.com") == nil)
        #expect(model.status == "That QR code is not a CAG-EAM invite.")
    }

    // MARK: - Push

    @Test func joiningRegistersThePushTokenWhenThereIsOne() async throws {
        let net = channel(StubServer.start(server()))
        net.pushTokenProvider = { "fcm-token-1" }
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        #expect(StubServer.calls.first?.json["pushToken"] == "fcm-token-1")
        // The server already has it, so opening the app sends nothing more.
        try await net.updatePushToken()
        #expect(!StubServer.calls.contains { $0.line == "PUT /device" })
    }

    @Test func aPushTokenThatArrivesLaterOrChangesIsSentOnce() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")   // no token yet
        #expect(StubServer.calls.first?.json["pushToken"] == "")

        try await net.updatePushToken("fcm-token-1")
        try await net.updatePushToken("fcm-token-1")
        net.pushTokenProvider = { "fcm-token-2" }
        try await net.updatePushToken()

        let updates = StubServer.calls.filter { $0.line == "PUT /device" }
        #expect(updates.map { $0.json } == [["pushToken": "fcm-token-1"], ["pushToken": "fcm-token-2"]])
        #expect(updates.allSatisfy { $0.token == "secret-token" })
    }

    @Test func aPushTokenIsNotSentBeforeJoining() async throws {
        let net = channel(StubServer.start(server()))
        try await net.updatePushToken("fcm-token-1")
        #expect(StubServer.calls.isEmpty)
    }

    @Test func aFailedTokenUpdateIsRetriedNextTime() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        _ = StubServer.start { _ in .init(offline: true) }
        await #expect(throws: URLError.self) { try await net.updatePushToken("fcm-token-1") }

        _ = StubServer.start(server())
        try await net.updatePushToken("fcm-token-1")
        #expect(StubServer.calls.map(\.line) == ["PUT /device"])
    }

    private func push(id: Int64, senderId: Int64 = 7, body: String? = "CAG-EAM #4\nCallsign: ALPHA 1") -> [String: String] {
        var data = [
            "type": "eam", "messageId": "\(id)", "groupId": "1", "senderId": "\(senderId)",
            "senderName": "ALPHA 1", "createdAt": "1766000000000", "eamNumber": "4",
        ]
        data["body"] = body
        return data
    }

    @Test func aPushFetchesTheEamFromTheServer() async throws {
        let net = channel(StubServer.start(server(messages: [messageJSON(id: 5)])))
        try tokens.set("secret-token")
        _ = StubServer.start { call in
            switch call.line {
            case "GET /groups": .init(json: #"{"deviceId":42,"name":"BRAVO 2","groups":[{"groupId":1,"name":"Home"}]}"#)
            case "GET /groups/1/messages?since=0": .init(json: #"{"messages":[\#(messageJSON(id: 5))]}"#)
            default: .init(json: #"{"messages":[]}"#)
            }
        }
        let incoming = await net.handlePush(push(id: 5))

        #expect(incoming.count == 1)
        #expect(store.received.map(\.body) == ["CAG-EAM #5\nCallsign: ALPHA 1"], "the server's copy, not the push's")
    }

    @Test func aPushWhileOfflineStoresItsOwnCopyAndTheNextSyncSkipsIt() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        _ = StubServer.start { _ in .init(offline: true) }
        let incoming = await net.handlePush(push(id: 5))
        #expect(incoming == [.init(senderName: "ALPHA 1", eamNumber: 4, groupName: "Home")])
        #expect(store.received == [.init(senderId: 7, senderName: "ALPHA 1", body: "CAG-EAM #4\nCallsign: ALPHA 1",
                                        timestampMillis: 1_766_000_000_000)])
        // The same push delivered twice is stored once.
        #expect(await net.handlePush(push(id: 5)).isEmpty)
        #expect(store.received.count == 1)

        // Back online: the server returns message 5 and a newer one. Only the newer one is new.
        _ = StubServer.start(server(messages: [messageJSON(id: 5), messageJSON(id: 6)]))
        let synced = try await net.sync()
        #expect(synced.map(\.eamNumber) == [6])
        #expect(store.received.count == 2)
    }

    @Test func pushesThatMustNotBeStored() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")
        _ = StubServer.start { _ in .init(offline: true) }

        var other = push(id: 5)
        other["type"] = "something-else"
        #expect(await net.handlePush(other).isEmpty, "not an EAM push")
        #expect(await net.handlePush(push(id: 6, senderId: 42)).isEmpty, "this device's own EAM")
        #expect(await net.handlePush(push(id: 7, body: nil)).isEmpty, "too large to carry its body")
        #expect(await net.handlePush(push(id: 8, body: "Not an EAM")).isEmpty)
        #expect(store.received.isEmpty)
    }

    @Test func aPushToARemovedDeviceStoresNothing() async throws {
        let net = channel(StubServer.start(server()))
        _ = try await net.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        _ = StubServer.start { _ in .init(status: 401, json: #"{"error":"Unknown device"}"#) }
        #expect(await net.handlePush(push(id: 5)).isEmpty)
        #expect(store.received.isEmpty)
        #expect(!net.registered)
    }

    @Test func pushPayloadKeepsOnlyItsStringValues() {
        let userInfo: [AnyHashable: Any] = [
            "aps": ["alert": ["title": "EAM #4", "body": "From ALPHA 1"], "sound": "default", "mutable-content": 1],
            "type": "eam", "messageId": "5", "gcm.message_id": "1766000000000000", 7: "ignored",
        ]
        #expect(PushManager.data(from: userInfo) == ["type": "eam", "messageId": "5", "gcm.message_id": "1766000000000000"])
    }

    // MARK: - Sending, through AppModel

    @Test func sendNumbersTheEamAndLogsIt() async throws {
        let net = channel(StubServer.start { call in
            switch call.line {
            case "POST /register": .init(status: 201, json: registerReply)
            case "POST /groups/1/messages":
                .init(status: 201, json: #"{"messageId":9,"createdAt":1,"recipients":3,"push":{"configured":true,"sent":2,"failed":1}}"#)
            default: .init(json: #"{"messages":[]}"#)
            }
        })
        let model = AppModel(net: net, defaults: defaults, store: store)
        await model.join(inviteCode: " abcdefghjk ", name: " BRAVO 2 ")
        #expect(model.status == "Joined internet group \"Home\".")

        #expect(await model.sendForm())
        #expect(await model.sendForm())

        let posts = StubServer.calls.filter { $0.line == "POST /groups/1/messages" }
        #expect(posts.map { $0.json["eamNumber"] } == ["1", "2"])
        #expect(posts[0].json["body"] == EamForm().body.replacingOccurrences(of: "CAG-EAM", with: "CAG-EAM #1"))
        #expect(posts[0].token == "secret-token")
        #expect(store.sent.map(\.eamNumber) == [1, 2])
        #expect(store.sent.allSatisfy { $0.sent && $0.groupName == "Home" })
        #expect(model.status == "Internet: sent to 3 member(s) of Home (1 not notified).")
    }

    @Test func aFailedSendIsLoggedAsFailed() async throws {
        let net = channel(StubServer.start(server()))
        let model = AppModel(net: net, defaults: defaults, store: store)
        await model.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        _ = StubServer.start { _ in .init(offline: true) }
        #expect(await model.sendForm() == false)

        #expect(store.sent == [.init(
            eamNumber: 1, body: EamText.numbered(EamForm().body, number: 1),
            groupName: "Home", sent: false, error: "no connection to the server"
        )])
        #expect(model.status == "Internet send failed: no connection to the server")
    }

    @Test func textThatIsNotAnEamIsNotSent() async throws {
        let net = channel(StubServer.start(server()))
        let model = AppModel(net: net, defaults: defaults, store: store)
        await model.join(inviteCode: "ABCDEFGHJK", name: "BRAVO 2")

        #expect(await model.sendEam("hello") == false)
        #expect(!StubServer.calls.contains { $0.line == "POST /groups/1/messages" })
        #expect(store.sent.isEmpty)
    }

    @Test func wrongCodeIsReportedPlainly() async {
        let net = channel(StubServer.start { _ in .init(status: 403, json: #"{"error":"Invalid invite code"}"#) })
        let model = AppModel(net: net, defaults: defaults, store: store)
        await model.join(inviteCode: "WRONGCODE1", name: "BRAVO 2")
        #expect(model.status == "Invite code not recognised.")
    }
}
