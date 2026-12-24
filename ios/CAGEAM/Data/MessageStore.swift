import Foundation
import SwiftData

/// Where the internet channel puts EAMs. A protocol so tests can use an in-memory store.
@MainActor
protocol MessageStore: AnyObject {
    /// Stores an EAM received from the server. Returns false if the body is not an EAM.
    func recordIncomingNet(senderId: Int64, senderName: String, body: String, timestampMillis: Int64) -> Bool

    /// Logs an internet send attempt in the Sent list.
    func logNetSend(eamNumber: Int64, body: String, groupName: String, sent: Bool, error: String?)

    /// Logs one recipient of an SMS send in the Sent list.
    func logSmsSend(eamNumber: Int64, body: String, recipient: SmsRecipient, sent: Bool, error: String?)

    /// Stores an EAM received over mesh, already expanded to verbose text. Returns false
    /// if the text is not an EAM.
    func recordIncomingMesh(senderId: String, senderName: String?, body: String) -> Bool

    /// Logs a mesh broadcast in the Sent list.
    func logMeshBroadcast(eamNumber: Int64, body: String, channelIndex: Int, sent: Bool, error: String?)

    /// Stores an EAM the user pasted in. Returns false if the text is not an EAM.
    func pasteInEam(_ text: String) -> Bool
}

@MainActor
final class SwiftDataMessageStore: MessageStore {
    private let context: ModelContext

    init(context: ModelContext) {
        self.context = context
    }

    func recordIncomingNet(senderId: Int64, senderName: String, body: String, timestampMillis: Int64) -> Bool {
        guard let parsed = EamParser.parse(body) else { return false }
        context.insert(ReceivedMessage(
            senderNumber: "net:\(senderId)",
            senderName: senderName,
            body: body,
            timestamp: Date(timeIntervalSince1970: Double(timestampMillis) / 1000),
            parsed: parsed,
            channel: .internet
        ))
        try? context.save()
        return true
    }

    /// Records how EAMs arrived that were stored before the app kept track of it.
    func fillInMissingChannels() {
        let missing = FetchDescriptor<ReceivedMessage>(predicate: #Predicate { $0.receiveChannel == "" })
        guard let messages = try? context.fetch(missing), !messages.isEmpty else { return }
        for message in messages {
            message.receiveChannel = ReceiveChannel(sender: message.senderNumber).rawValue
        }
        try? context.save()
    }

    /// Fills in the parsed fields of EAMs stored before the app could parse them.
    func parseStoredMessagesMissingFields() {
        // The inbox is small, so every row is checked rather than querying for the gaps.
        guard let messages = try? context.fetch(FetchDescriptor<ReceivedMessage>()) else { return }
        var changed = false
        for message in messages where message.callsign == nil && message.statuses.allSatisfy({ $0.value == nil }) {
            guard let parsed = EamParser.parse(message.body) else { continue }
            let hasFields = parsed.callsign != nil || parsed.securityStatus != nil
                || parsed.securityCapability != nil || parsed.preparedness != nil
                || parsed.medicalStatus != nil || parsed.mobilityStatus != nil || parsed.commsStatus != nil
            if hasFields {
                message.apply(parsed)
                changed = true
            }
        }
        guard changed else { return }
        try? context.save()
    }

    func logSmsSend(eamNumber: Int64, body: String, recipient: SmsRecipient, sent: Bool, error: String?) {
        context.insert(SentMessage(
            eamNumber: eamNumber,
            recipientName: recipient.name,
            recipientNumber: recipient.number,
            body: body,
            status: sent ? "SENT" : "FAILED",
            sendChannel: "SMS",
            errorText: error
        ))
        try? context.save()
    }

    func recordIncomingMesh(senderId: String, senderName: String?, body: String) -> Bool {
        guard let parsed = EamParser.parse(body) else { return false }
        context.insert(ReceivedMessage(
            senderNumber: senderId,
            senderName: senderName ?? senderId,
            body: body,
            timestamp: .now,
            parsed: parsed,
            channel: .mesh
        ))
        try? context.save()
        return true
    }

    func logMeshBroadcast(eamNumber: Int64, body: String, channelIndex: Int, sent: Bool, error: String?) {
        context.insert(SentMessage(
            eamNumber: eamNumber,
            recipientName: "Mesh ch\(channelIndex) broadcast",
            recipientNumber: "^all",
            body: body,
            status: sent ? "SENT" : "FAILED",
            sendChannel: "Mesh",
            errorText: error
        ))
        try? context.save()
    }

    func pasteInEam(_ text: String) -> Bool {
        guard let parsed = EamParser.parse(text) else { return false }
        context.insert(ReceivedMessage(
            senderNumber: "MANUAL_PASTE",
            senderName: "Pasted",
            body: text.trimmingCharacters(in: .whitespacesAndNewlines),
            timestamp: .now,
            parsed: parsed,
            channel: .pasted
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
