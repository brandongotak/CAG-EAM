import Foundation

/// What the receive path stores for an EAM. Mirrors the fields the Android app keeps
/// (`recordIncomingNet`, `parseEamFields` and `parseLatLon` in data/Repository.kt) and
/// the `parsed` entries of docs/eam-test-vectors.json.
struct ParsedEam: Equatable, Sendable {
    var eamNumber: Int64?
    /// Empty when the line is present but blank; nil when there is no callsign line.
    var callsign: String?
    var latitude: Double?
    var longitude: Double?
    /// Each status is `Red`, `Yellow`, `Green` or `Green+`, or nil if missing or anything else.
    var securityStatus: String?
    var securityCapability: String?
    var preparedness: String?
    var medicalStatus: String?
    var mobilityStatus: String?
    var commsStatus: String?
}

enum EamParser {
    // Android's regex engine treats `\s`, `\d` and `.` as ASCII-oriented classes. They are
    // spelled out here so both apps accept exactly the same text.
    private static let space = "[ \\t\\n\\x0B\\f\\r]"
    private static let rest = "([^\\n\\r\\u0085\\u2028\\u2029]+)"
    private static let number = "([-+]?[0-9]{1,3}\\.[0-9]+)"

    /// Parses a received body, or returns nil if it is not an EAM and must not be stored.
    static func parse(_ body: String) -> ParsedEam? {
        guard EamText.isEam(body) else { return nil }
        var parsed = ParsedEam(eamNumber: EamText.eamNumber(in: body))
        parsed.callsign = firstGroup("Callsign:[ \\t]*\(rest)", in: body).map(trimmed)
        parsed.securityStatus = status("3\\.\(space)*Security Status:", in: body)
        parsed.securityCapability = status("4\\.\(space)*Security Capability:", in: body)
        parsed.preparedness = status("5\\.\(space)*Preparedness Status:", in: body)
        parsed.medicalStatus = status("6\\.\(space)*Medical Status:", in: body)
        parsed.mobilityStatus = status("7\\.\(space)*Mobility Status:", in: body)
        parsed.commsStatus = status("8\\.\(space)*Comms Status:", in: body)
        if let (latitude, longitude) = coordinates(in: body) {
            parsed.latitude = latitude
            parsed.longitude = longitude
        }
        return parsed
    }

    /// Decimal coordinates at the start of line 1, as in `1. Location: 38.8977, -77.0365`.
    static func coordinates(in body: String) -> (Double, Double)? {
        // Case-sensitive, unlike the other fields, because the Android pattern is.
        let pattern = "1\\.\(space)*Location:\(space)*\(number)\(space)*,\(space)*\(number)"
        guard let groups = groups(pattern, in: body, caseInsensitive: false),
              let latitude = Double(groups[0]), let longitude = Double(groups[1]),
              (-90.0...90.0).contains(latitude), (-180.0...180.0).contains(longitude) else { return nil }
        return (latitude, longitude)
    }

    private static func status(_ label: String, in body: String) -> String? {
        guard let raw = firstGroup("\(label)[ \\t]*\(rest)", in: body) else { return nil }
        switch trimmed(raw).lowercased() {
        case "red": return "Red"
        case "yellow": return "Yellow"
        case "green": return "Green"
        case "green+": return "Green+"
        default: return nil
        }
    }

    private static func firstGroup(_ pattern: String, in body: String) -> String? {
        groups(pattern, in: body, caseInsensitive: true)?.first
    }

    private static func groups(_ pattern: String, in body: String, caseInsensitive: Bool) -> [String]? {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: caseInsensitive ? [.caseInsensitive] : []),
              let match = regex.firstMatch(in: body, range: NSRange(body.startIndex..., in: body)) else { return nil }
        return (1..<match.numberOfRanges).map { index in
            Range(match.range(at: index), in: body).map { String(body[$0]) } ?? ""
        }
    }

    /// Kotlin's `trim()`: Unicode white space plus the four ASCII separator controls.
    private static func trimmed(_ text: String) -> String {
        func isSpace(_ character: Character) -> Bool {
            character.isWhitespace || character.unicodeScalars.allSatisfy { (0x1C...0x1F).contains($0.value) }
        }
        var slice = Substring(text)
        while let first = slice.first, isSpace(first) { slice.removeFirst() }
        while let last = slice.last, isSpace(last) { slice.removeLast() }
        return String(slice)
    }
}
