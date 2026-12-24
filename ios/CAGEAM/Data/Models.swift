import Foundation
import SwiftData

/// How a received EAM arrived. The stored values and the labels are the ones Android uses
/// (`ReceiveChannel` in `data/Entities.kt`).
enum ReceiveChannel: String, CaseIterable, Sendable {
    case internet = "Internet"
    case mesh = "Mesh"
    /// iOS cannot receive these two. They are here so the values stay the same as Android's.
    case sms = "SMS"
    case rcs = "RCS"
    case pasted = "Pasted"

    var label: String {
        switch self {
        case .internet: "Internet"
        case .mesh: "Mesh"
        case .sms: "Text (SMS)"
        case .rcs: "Text (RCS/MMS)"
        case .pasted: "Pasted"
        }
    }

    /// Works the channel out from the sender, for EAMs stored before it was recorded.
    /// The same rules as Android's database migration 7 to 8.
    init(sender: String) {
        if sender.hasPrefix("net:") {
            self = .internet
        } else if sender == "MANUAL_PASTE" {
            self = .pasted
        } else if sender.hasPrefix("!") || sender == "mesh" {
            self = .mesh
        } else {
            self = .sms
        }
    }
}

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
    /// A `ReceiveChannel` value. Empty only in EAMs stored before version 0.1.1, until
    /// `fillInMissingChannels` runs at launch.
    var receiveChannel: String = ""

    init(senderNumber: String, senderName: String?, body: String, timestamp: Date, parsed: ParsedEam,
         channel: ReceiveChannel) {
        receiveChannel = channel.rawValue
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

    /// How it arrived, in words. A value this version does not know is shown as it is.
    var channelLabel: String {
        ReceiveChannel(rawValue: receiveChannel)?.label ?? receiveChannel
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
