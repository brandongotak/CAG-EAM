import Foundation
import SwiftData

/// Where the internet channel puts EAMs. A protocol so tests can use an in-memory store.
@MainActor
protocol MessageStore: AnyObject {
    /// Stores an EAM received from the server. Returns false if the body is not an EAM.
    func recordIncomingNet(senderId: Int64, senderName: String, body: String, timestampMillis: Int64) -> Bool

    /// Logs an internet send attempt in the Sent list.
    func logNetSend(eamNumber: Int64, body: String, groupName: String, sent: Bool, error: String?)
}

@MainActor
final class SwiftDataMessageStore: MessageStore {
    private let context: ModelContext

    init(context: ModelContext) {
        self.context = context
    }

    func recordIncomingNet(senderId: Int64, senderName: String, body: String, timestampMillis: Int64) -> Bool {
        guard EamText.isEam(body) else { return false }
        context.insert(ReceivedMessage(
            eamNumber: EamText.eamNumber(in: body),
            senderNumber: "net:\(senderId)",
            senderName: senderName,
            body: body,
            timestamp: Date(timeIntervalSince1970: Double(timestampMillis) / 1000)
        ))
        try? context.save()
        return true
    }

    func logNetSend(eamNumber: Int64, body: String, groupName: String, sent: Bool, error: String?) {
        context.insert(SentMessage(
            eamNumber: eamNumber,
            recipientName: "Internet: \(groupName)",
            recipientNumber: "net",
            body: body,
            status: sent ? "SENT" : "FAILED",
            sendChannel: "Net",
            errorText: error
        ))
        try? context.save()
    }
}
