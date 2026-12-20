import Foundation

/// The parts of the EAM text format needed to send and store messages.
/// The Android source is the specification: see `buildEamBody` in SendEamScreen.kt,
/// `recordIncomingNet` in Repository.kt and `sendEam` in AppViewModel.kt.
enum EamText {
    static let marker = "CAG-EAM"

    /// The verbose EAM with every field blank, as the Android form produces it.
    static let blankTemplate = [
        "CAG-EAM",
        "Callsign: ",
        "1. Location: ",
        "2. Group #:  /  defense capable",
        "3. Security Status: ",
        "4. Security Capability: ",
        "5. Preparedness Status: ",
        "6. Medical Status: ",
        "7. Mobility Status: ",
        "8. Comms Status: ",
        "9. Comms Method: ",
    ].joined(separator: "\n")

    /// A received body is kept only if it starts with `CAG-EAM`
    /// (case-insensitive, after leading whitespace).
    static func isEam(_ body: String) -> Bool {
        body.drop(while: \.isWhitespace).prefix(marker.count).lowercased() == marker.lowercased()
    }

    /// The number in the first `CAG-EAM #<n>`, or nil if there is none.
    static func eamNumber(in body: String) -> Int64? {
        // Explicit character classes: Android's regex engine treats \s and \d as ASCII only.
        guard let regex = try? NSRegularExpression(
            pattern: "CAG-EAM[ \\t\\n\\x0B\\f\\r]*#([0-9]+)", options: [.caseInsensitive]
        ) else { return nil }
        let range = NSRange(body.startIndex..., in: body)
        guard let match = regex.firstMatch(in: body, range: range),
              let digits = Range(match.range(at: 1), in: body) else { return nil }
        return Int64(body[digits])
    }

    /// Stamps the EAM number into the body: the first `CAG-EAM` becomes `CAG-EAM #<n>`.
    static func numbered(_ body: String, number: Int64) -> String {
        guard let range = body.range(of: marker) else { return body }
        return body.replacingCharacters(in: range, with: "\(marker) #\(number)")
    }
}
