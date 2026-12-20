import Foundation
@testable import CAGEAM

/// In-memory stand-in for the SwiftData store.
@MainActor
final class FakeStore: MessageStore {
    struct Received: Equatable {
        let senderId: Int64
        let senderName: String
        let body: String
        let timestampMillis: Int64
    }

    struct Sent: Equatable {
        let eamNumber: Int64
        let body: String
        let groupName: String
        let sent: Bool
        let error: String?
    }

    struct SmsSent: Equatable {
        let eamNumber: Int64
        let body: String
        let recipient: SmsRecipient
        let sent: Bool
        let error: String?
    }

    var received: [Received] = []
    var sent: [Sent] = []
    var smsSent: [SmsSent] = []
    var pasted: [String] = []

    struct MeshReceived: Equatable {
        let senderId: String
        let senderName: String?
        let body: String
    }

    struct MeshSent: Equatable {
        let eamNumber: Int64
        let body: String
        let channelIndex: Int
        let sent: Bool
        let error: String?
    }

    var meshReceived: [MeshReceived] = []
    var meshSent: [MeshSent] = []

    func recordIncomingMesh(senderId: String, senderName: String?, body: String) -> Bool {
        guard EamText.isEam(body) else { return false }
        meshReceived.append(MeshReceived(senderId: senderId, senderName: senderName, body: body))
        return true
    }

    func logMeshBroadcast(eamNumber: Int64, body: String, channelIndex: Int, sent: Bool, error: String?) {
        meshSent.append(MeshSent(eamNumber: eamNumber, body: body, channelIndex: channelIndex, sent: sent, error: error))
    }

    func logSmsSend(eamNumber: Int64, body: String, recipient: SmsRecipient, sent: Bool, error: String?) {
        smsSent.append(SmsSent(eamNumber: eamNumber, body: body, recipient: recipient, sent: sent, error: error))
    }

    func pasteInEam(_ text: String) -> Bool {
        guard EamText.isEam(text) else { return false }
        pasted.append(text)
        return true
    }

    func recordIncomingNet(senderId: Int64, senderName: String, body: String, timestampMillis: Int64) -> Bool {
        guard EamText.isEam(body) else { return false }
        received.append(Received(senderId: senderId, senderName: senderName, body: body, timestampMillis: timestampMillis))
        return true
    }

    func logNetSend(eamNumber: Int64, body: String, groupName: String, sent: Bool, error: String?) {
        self.sent.append(Sent(eamNumber: eamNumber, body: body, groupName: groupName, sent: sent, error: error))
    }
}

/// Stands in for a Meshtastic radio.
@MainActor
final class FakeMesh: MeshLink {
    var isReady = true
    var failure: MeshError?
    private(set) var broadcasts: [(text: String, channel: Int)] = []

    func broadcast(text: String, channel: Int) async throws {
        if let failure { throw failure }
        broadcasts.append((text, channel))
    }
}

/// Stands in for the Messages sheet: answers each message with the next scripted outcome.
@MainActor
final class FakeSmsSender: SmsSender {
    var canSend = true
    var outcomes: [SmsOutcome] = []
    private(set) var messages: [(body: String, numbers: [String])] = []

    func send(body: String, to numbers: [String]) async -> SmsOutcome {
        messages.append((body, numbers))
        return outcomes.isEmpty ? .sent : outcomes.removeFirst()
    }
}

/// A fresh, empty UserDefaults that no other test shares.
func emptyDefaults() -> UserDefaults {
    let name = "cageam-tests-\(UUID().uuidString)"
    let defaults = UserDefaults(suiteName: name)!
    defaults.removePersistentDomain(forName: name)
    return defaults
}

/// A scripted server. Requests are answered by `handler`, and every request is recorded.
final class StubServer: URLProtocol, @unchecked Sendable {
    struct Call: Sendable {
        let method: String
        let path: String
        let token: String?
        let json: [String: String]

        var line: String { "\(method) \(path)" }
    }

    struct Reply: Sendable {
        var status = 200
        var json = "{}"
        /// Simulates the phone being offline.
        var offline = false
    }

    private static let lock = NSLock()
    nonisolated(unsafe) private static var handler: (@Sendable (Call) -> Reply)?
    nonisolated(unsafe) private static var recorded: [Call] = []

    static var calls: [Call] {
        lock.withLock { recorded }
    }

    /// Installs a handler and returns a client that talks to it.
    static func start(_ handler: @escaping @Sendable (Call) -> Reply) -> APIClient {
        lock.withLock {
            self.handler = handler
            recorded = []
        }
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [StubServer.self]
        return APIClient(baseURL: URL(string: "https://stub.invalid")!, session: URLSession(configuration: configuration))
    }

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func stopLoading() {}

    override func startLoading() {
        var bodyData = request.httpBody ?? Data()
        if let stream = request.httpBodyStream {
            stream.open()
            var buffer = [UInt8](repeating: 0, count: 4096)
            while stream.hasBytesAvailable {
                let read = stream.read(&buffer, maxLength: buffer.count)
                if read <= 0 { break }
                bodyData.append(buffer, count: read)
            }
            stream.close()
        }
        var fields: [String: String] = [:]
        if let object = try? JSONSerialization.jsonObject(with: bodyData) as? [String: Any] {
            for (key, value) in object { fields[key] = "\(value)" }
        }
        let url = request.url!
        let call = Call(
            method: request.httpMethod ?? "GET",
            path: url.path + (url.query.map { "?\($0)" } ?? ""),
            token: request.value(forHTTPHeaderField: "Authorization")?.replacingOccurrences(of: "Bearer ", with: ""),
            json: fields
        )
        let handler = Self.lock.withLock { () -> (@Sendable (Call) -> Reply)? in
            Self.recorded.append(call)
            return Self.handler
        }
        let reply = handler?(call) ?? Reply(status: 500)
        if reply.offline {
            client?.urlProtocol(self, didFailWithError: URLError(.notConnectedToInternet))
            return
        }
        let response = HTTPURLResponse(url: url, statusCode: reply.status, httpVersion: "HTTP/1.1",
                                       headerFields: ["Content-Type": "application/json"])!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Data(reply.json.utf8))
        client?.urlProtocolDidFinishLoading(self)
    }
}

/// A server message as JSON, for stubbed `GET /groups/:id/messages` replies.
func messageJSON(id: Int64, senderId: Int64 = 7, sender: String = "ALPHA 1", body: String? = nil) -> String {
    let text = body ?? "CAG-EAM #\(id)\nCallsign: \(sender)"
    let encoded = String(data: try! JSONEncoder().encode(text), encoding: .utf8)!
    return """
    {"messageId":\(id),"groupId":1,"senderId":\(senderId),"senderName":"\(sender)","eamNumber":\(id),"body":\(encoded),"createdAt":1766000000000}
    """
}
