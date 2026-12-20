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
    var latitude: Double?
    var longitude: Double?
    // Fields parsed from the body. Nil means the field was missing or not recognised.
    var callsign: String?
    var securityStatus: String?
    var securityCapability: String?
    var preparedness: String?
    var medicalStatus: String?
    var mobilityStatus: String?
    var commsStatus: String?

    init(senderNumber: String, senderName: String?, body: String, timestamp: Date, parsed: ParsedEam) {
        self.senderNumber = senderNumber
        self.senderName = senderName
        self.body = body
        self.timestamp = timestamp
        apply(parsed)
    }

    func apply(_ parsed: ParsedEam) {
        eamNumber = parsed.eamNumber
        latitude = parsed.latitude
        longitude = parsed.longitude
        callsign = parsed.callsign
        securityStatus = parsed.securityStatus
        securityCapability = parsed.securityCapability
        preparedness = parsed.preparedness
        medicalStatus = parsed.medicalStatus
        mobilityStatus = parsed.mobilityStatus
        commsStatus = parsed.commsStatus
    }

    /// The six status lines in EAM order, with the short labels used in lists.
    var statuses: [(line: Int, name: String, short: String, value: String?)] {
        [
            (3, "Security Status", "SEC", securityStatus),
            (4, "Security Capability", "CAP", securityCapability),
            (5, "Preparedness Status", "PREP", preparedness),
            (6, "Medical Status", "MED", medicalStatus),
            (7, "Mobility Status", "MOB", mobilityStatus),
            (8, "Comms Status", "COMMS", commsStatus),
        ]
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
