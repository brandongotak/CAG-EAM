import Foundation

/// The ways of making contact offered for line 9. Same list and labels as Android's `CommsType`.
enum CommsType: String, CaseIterable, Identifiable, Sendable {
    case frs, gmrs, murs, hamSimplex, hamRepeater, hfVoice, hfDigital, phone
    case signal, telegram, winlink, inReach, other

    var id: String { rawValue }

    var label: String {
        switch self {
        case .frs: "FRS"
        case .gmrs: "GMRS"
        case .murs: "MURS"
        case .hamSimplex: "Ham Simplex"
        case .hamRepeater: "Ham Repeater"
        case .hfVoice: "HF Voice"
        case .hfDigital: "HF Digital"
        case .phone: "Phone/SMS"
        case .signal: "Signal"
        case .telegram: "Telegram"
        case .winlink: "Winlink"
        case .inReach: "inReach"
        case .other: "Other"
        }
    }

    /// The prompt for the extra detail, or nil if the method needs none.
    var detailHint: String? {
        switch self {
        case .frs: "Channel (1–22)"
        case .gmrs: "Channel (1–30)"
        case .murs: "Channel (1–5)"
        case .hamSimplex: "Frequency, e.g. 146.520"
        case .hamRepeater: "Freq + PL tone, e.g. 147.120 PL 123.0"
        case .hfVoice: "Frequency, e.g. 14.250"
        case .hfDigital: "Freq + mode, e.g. 14.080 JS8Call"
        case .phone: "Phone number"
        case .other: "Describe method"
        case .signal, .telegram, .winlink, .inReach: nil
        }
    }
}

struct CommsEntry: Identifiable, Equatable, Sendable {
    let id = UUID()
    var type: CommsType
    var detail = ""

    var label: String {
        detail.allSatisfy(\.isWhitespace) ? type.label : "\(type.label) \(detail)"
    }

    static func == (a: CommsEntry, b: CommsEntry) -> Bool {
        a.type == b.type && a.detail == b.detail
    }
}

/// The 9-line EAM form and the text it produces. The text must match Android's
/// `buildEamBody` in SendEamScreen.kt exactly, because the receiving side reads the
/// fields back with patterns keyed on these labels.
struct EamForm: Equatable, Sendable {
    static let statusChoices = ["Red", "Yellow", "Green"]

    var callsign = ""
    var location = ""
    var people = ""
    var defenseCapable = ""
    var securityStatus = "Green"
    var securityCapability = "Green"
    var preparedness = "Green"
    var medical = "Green"
    var mobility = "Green"
    var commsStatus = "Yellow"
    /// In priority order.
    var commsMethods: [CommsEntry] = []

    /// One method is written as its label alone; several are numbered in priority order.
    var commsLine: String {
        switch commsMethods.count {
        case 0: ""
        case 1: commsMethods[0].label
        default: commsMethods.enumerated().map { "\($0 + 1)° \($1.label)" }.joined(separator: " | ")
        }
    }

    /// The verbose EAM text, not yet numbered.
    var body: String {
        [
            "CAG-EAM",
            "Callsign: \(callsign)",
            "1. Location: \(location)",
            "2. Group #: \(people) / \(defenseCapable) defense capable",
            "3. Security Status: \(securityStatus)",
            "4. Security Capability: \(securityCapability)",
            "5. Preparedness Status: \(preparedness)",
            "6. Medical Status: \(medical)",
            "7. Mobility Status: \(mobility)",
            "8. Comms Status: \(commsStatus)",
            "9. Comms Method: \(commsLine)",
        ].joined(separator: "\n")
    }
}

/// Values that pre-fill the form. Set on the Settings tab.
struct EamDefaults: Equatable, Sendable {
    var callsign = ""
    var location = ""
    var commsMethod = ""
    /// How the live GPS position is shown on the Send tab.
    var gpsFormat = GpsFormat.decimalDegrees
}
