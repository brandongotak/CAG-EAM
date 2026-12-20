import Foundation
import SwiftData

/// An EAM received on any channel. Mirrors `received_messages` in the Android app.
@Model
final class ReceivedMessage {
    var eamNumber: Int64?
    /// Where it came from. Internet EAMs use `net:<sender device id>`.
    var senderNumber: String
    var senderName: String?
    var body: String
    var timestamp: Date

    init(eamNumber: Int64?, senderNumber: String, senderName: String?, body: String, timestamp: Date) {
        self.eamNumber = eamNumber
        self.senderNumber = senderNumber
        self.senderName = senderName
        self.body = body
        self.timestamp = timestamp
    }
}

/// One send attempt. Mirrors `sent_messages` in the Android app.
@Model
final class SentMessage {
    var eamNumber: Int64
    var recipientName: String
    var recipientNumber: String
    var body: String
    /// `SENT` or `FAILED`.
    var status: String
    /// `Net` for the internet channel.
    var sendChannel: String
    var timestamp: Date
    var errorText: String?

    init(eamNumber: Int64, recipientName: String, recipientNumber: String, body: String,
         status: String, sendChannel: String, timestamp: Date = .now, errorText: String? = nil) {
        self.eamNumber = eamNumber
        self.recipientName = recipientName
        self.recipientNumber = recipientNumber
        self.body = body
        self.status = status
        self.sendChannel = sendChannel
        self.timestamp = timestamp
        self.errorText = errorText
    }
}
