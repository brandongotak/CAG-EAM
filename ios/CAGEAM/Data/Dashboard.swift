import Foundation

/// One sender's latest value for a status line.
struct EamContributor: Equatable, Sendable {
    let callsign: String
    let eamNumber: Int64?
    let timestamp: Date
    /// `Red`, `Yellow`, `Green` or `Green+`.
    let statusValue: String
}

/// One status line summed over every sender's latest EAM.
struct CategorySummary: Equatable, Sendable, Identifiable {
    let label: String
    /// 0 to 100.
    let percentage: Double
    /// `RED`, `ORANGE`, `YELLOW`, `GREEN` or `GREEN+`.
    let aggregateLabel: String
    let redCount: Int
    let yellowCount: Int
    let greenCount: Int
    let greenPlusCount: Int
    let contributors: [EamContributor]

    var id: String { label }
    /// The percentage as shown: the fraction is dropped, not rounded, as on Android.
    var wholePercentage: Int { Int(percentage) }
}

struct DashboardState: Equatable, Sendable {
    var categories: [CategorySummary] = []
    /// The number of senders counted, one latest EAM each.
    var totalEams = 0
    var lastUpdate: Date?

    var isEmpty: Bool { totalEams == 0 }
}

/// Team status worked out from the received EAMs. The scoring is Android's
/// `computeDashboard` in ui/AppViewModel.kt and must give the same numbers.
enum Dashboard {
    /// What the dashboard reads from a received EAM.
    struct Row: Equatable, Sendable {
        var callsign: String?
        var senderName: String?
        var senderNumber: String
        var eamNumber: Int64?
        var timestamp: Date
        var securityStatus: String?
        var securityCapability: String?
        var preparedness: String?
        var medicalStatus: String?
        var mobilityStatus: String?
        var commsStatus: String?

        fileprivate var hasStatus: Bool {
            securityStatus != nil || securityCapability != nil || preparedness != nil
                || medicalStatus != nil || mobilityStatus != nil || commsStatus != nil
        }

        fileprivate var nonBlankCallsign: String? {
            guard let callsign, !callsign.allSatisfy(\.isWhitespace) else { return nil }
            return callsign
        }
    }

    /// `rows` in inbox order, newest first.
    static func compute(_ rows: [Row]) -> DashboardState {
        let withStatus = rows.filter(\.hasStatus)
        guard !withStatus.isEmpty else { return DashboardState() }

        // The latest EAM per callsign, or per sender where the EAM has no callsign.
        // "Latest" is the highest EAM number, then the newest; unnumbered EAMs rank last.
        var keys: [String] = []
        var latestByKey: [String: Row] = [:]
        for row in withStatus {
            let key = row.nonBlankCallsign ?? row.senderNumber
            guard let current = latestByKey[key] else {
                keys.append(key)
                latestByKey[key] = row
                continue
            }
            if isLater(row, than: current) { latestByKey[key] = row }
        }
        let latest = keys.compactMap { latestByKey[$0] }

        return DashboardState(
            categories: [
                category("Security Status", latest, \.securityStatus),
                category("Security Capability", latest, \.securityCapability),
                category("Preparedness", latest, \.preparedness),
                category("Medical Status", latest, \.medicalStatus),
                category("Mobility Status", latest, \.mobilityStatus),
                category("Comms Status", latest, \.commsStatus),
            ],
            totalEams: latest.count,
            lastUpdate: latest.map(\.timestamp).max()
        )
    }

    private static func isLater(_ a: Row, than b: Row) -> Bool {
        switch (a.eamNumber, b.eamNumber) {
        case let (x?, y?) where x != y: return x > y
        case (.some, nil): return true
        case (nil, .some): return false
        default: return a.timestamp > b.timestamp
        }
    }

    private static func category(_ label: String, _ rows: [Row], _ value: KeyPath<Row, String?>) -> CategorySummary {
        let contributors = rows.compactMap { row -> EamContributor? in
            guard let status = row[keyPath: value] else { return nil }
            return EamContributor(
                callsign: row.nonBlankCallsign ?? row.senderName ?? row.senderNumber,
                eamNumber: row.eamNumber,
                timestamp: row.timestamp,
                statusValue: status
            )
        }
        let average = contributors.isEmpty
            ? 0
            : contributors.map { score($0.statusValue) }.reduce(0, +) / Double(contributors.count)
        func count(_ status: String) -> Int { contributors.count { $0.statusValue == status } }
        return CategorySummary(
            label: label,
            percentage: average,
            aggregateLabel: scoreLabel(average),
            redCount: count("Red"),
            yellowCount: count("Yellow"),
            greenCount: count("Green"),
            greenPlusCount: count("Green+"),
            contributors: contributors
        )
    }

    private static func score(_ status: String) -> Double {
        switch status {
        case "Green+": 100
        case "Green": 75
        case "Yellow": 50
        default: 0
        }
    }

    static func scoreLabel(_ percentage: Double) -> String {
        switch percentage {
        case 85...: "GREEN+"
        case 70...: "GREEN"
        case 50...: "YELLOW"
        case 25...: "ORANGE"
        default: "RED"
        }
    }
}

extension ReceivedMessage {
    var dashboardRow: Dashboard.Row {
        Dashboard.Row(
            callsign: callsign, senderName: senderName, senderNumber: senderNumber,
            eamNumber: eamNumber, timestamp: timestamp,
            securityStatus: securityStatus, securityCapability: securityCapability,
            preparedness: preparedness, medicalStatus: medicalStatus,
            mobilityStatus: mobilityStatus, commsStatus: commsStatus
        )
    }
}
