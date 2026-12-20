import Foundation

/// The compact form of an EAM sent over Meshtastic, which carries one packet of about
/// 200 bytes. A port of Android's `mesh/EamCompactCodec.kt`; the output must be
/// byte-identical, and docs/eam-test-vectors.json holds what Android produces.
enum EamCompactCodec {
    /// The most UTF-8 bytes a mesh EAM may have (`MAX_MESH_BYTES` in MeshtasticHelper.kt).
    static let maxMeshBytes = 200

    private static let statusToCode = ["Green+": "G+", "Green": "G", "Yellow": "Y", "Red": "R"]
    private static let codeToStatus = Dictionary(uniqueKeysWithValues: statusToCode.map { ($1, $0) })

    // Android's regex classes, spelled out so both apps match exactly the same text.
    private static let s = "[ \\t\\n\\x0B\\f\\r]"
    private static let notS = "[^ \\t\\n\\x0B\\f\\r]"
    private static let d = "[0-9]"
    private static let rest = "([^\\n\\r\\u0085\\u2028\\u2029]+)"

    /// True if the text is the compact mesh form: its second line starts with `CS:`.
    static func isCompact(_ body: String) -> Bool {
        let lines = body.replacingOccurrences(of: "\r\n", with: "\n")
            .split(omittingEmptySubsequences: false) { $0 == "\n" || $0 == "\r" }
        return lines.count > 1 && lines[1].hasPrefix("CS:")
    }

    /// Verbose EAM text to the compact form.
    static func encode(_ verbose: String) -> String {
        func field(_ pattern: String) -> String {
            groups(pattern, in: verbose, caseInsensitive: true).map { trimmed($0[0]) } ?? ""
        }
        func status(_ pattern: String) -> String {
            let word = field(pattern)
            return statusToCode[word] ?? word
        }
        let number = self.number(in: verbose)
        let callsign = field("Callsign:[ \\t]*\(rest)")
        let location = field("1\\.\(s)*Location:[ \\t]*\(rest)")
        let group = groups("2\\.\(s)*Group #:\(s)*(\(d)+)\(s)*/\(s)*(\(d)+)\(s)*defense capable",
                           in: verbose, caseInsensitive: true).map { "\($0[0])/\($0[1])" } ?? ""
        let sec = status("3\\.\(s)*Security Status:[ \\t]*\(rest)")
        let secCap = status("4\\.\(s)*Security Capability:[ \\t]*\(rest)")
        let prep = status("5\\.\(s)*Preparedness Status:[ \\t]*\(rest)")
        let med = status("6\\.\(s)*Medical Status:[ \\t]*\(rest)")
        let mob = status("7\\.\(s)*Mobility Status:[ \\t]*\(rest)")
        let comms = status("8\\.\(s)*Comms Status:[ \\t]*\(rest)")
        let method = field("9\\.\(s)*Comms Method:[ \\t]*\(rest)")
        return "CAG-EAM\(number)\nCS:\(callsign)\nL1:\(location)\nL2:\(group)\n"
            + "L3:\(sec) L4:\(secCap) L5:\(prep) L6:\(med) L7:\(mob) L8:\(comms)\nL9:\(method)"
    }

    /// Compact form back to the verbose text, for storing, showing and parsing.
    static func decode(_ compact: String) -> String {
        func field(_ pattern: String) -> String {
            groups(pattern, in: compact, caseInsensitive: true).map { trimmed($0[0]) } ?? ""
        }
        let number = self.number(in: compact)
        let callsign = field("CS:\(rest)")
        let location = field("L1:\(rest)")
        let group = groups("L2:(\(d)+)/(\(d)+)", in: compact, caseInsensitive: false)
            .map { "\($0[0]) / \($0[1]) defense capable" } ?? ""
        let codes = groups("L3:(\(notS)+)\(s)+L4:(\(notS)+)\(s)+L5:(\(notS)+)\(s)+L6:(\(notS)+)\(s)+L7:(\(notS)+)\(s)+L8:(\(notS)+)",
                           in: compact, caseInsensitive: false)
        let statuses = codes.map { $0.map { code in codeToStatus[trimmed(code)] ?? trimmed(code) } }
            ?? Array(repeating: "", count: 6)
        let method = field("L9:\(rest)")
        return [
            "CAG-EAM\(number)",
            "Callsign: \(callsign)",
            "1. Location: \(location)",
            "2. Group #: \(group)",
            "3. Security Status: \(statuses[0])",
            "4. Security Capability: \(statuses[1])",
            "5. Preparedness Status: \(statuses[2])",
            "6. Medical Status: \(statuses[3])",
            "7. Mobility Status: \(statuses[4])",
            "8. Comms Status: \(statuses[5])",
            "9. Comms Method: \(method)",
        ].joined(separator: "\n")
    }

    /// Cuts the text to `maxBytes` of UTF-8 without splitting a character. Meshtastic
    /// silently drops a message that is too long, so a cut EAM is better than none.
    static func meshPayload(_ compact: String, maxBytes: Int = maxMeshBytes) -> (text: String, cutFrom: Int?) {
        let bytes = Array(compact.utf8)
        guard bytes.count > maxBytes else { return (compact, nil) }
        var end = maxBytes
        while end > 0 && bytes[end] & 0xC0 == 0x80 { end -= 1 }
        return (String(decoding: bytes[..<end], as: UTF8.self), bytes.count)
    }

    /// The text a received mesh message stands for: decoded if compact, otherwise as it is.
    static func expand(_ received: String) -> String {
        isCompact(received) ? decode(received) : received
    }

    private static func number(in body: String) -> String {
        groups("CAG-EAM\(s)*#(\(d)+)", in: body, caseInsensitive: true).map { " #\($0[0])" } ?? ""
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
