import Foundation

/// The text inside an invite QR code. Must match `inviteQrText` and `parseInviteQr` in
/// Android's net/NetChannel.kt, so either app can scan the other's code.
enum InviteQr {
    static let prefix = "CAGEAM-INVITE:"

    /// The text to encode for a group's invite code.
    static func text(for inviteCode: String) -> String {
        prefix + inviteCode
    }

    /// Extracts an invite code from scanned text. The prefix is matched without regard to
    /// case, and a bare code is accepted too. Returns nil unless the result is 6 to 32
    /// letters and digits.
    static func parse(_ scanned: String) -> String? {
        var text = scanned.trimmingCharacters(in: .whitespacesAndNewlines)
        if text.count >= prefix.count, text.prefix(prefix.count).lowercased() == prefix.lowercased() {
            text = String(text.dropFirst(prefix.count))
        }
        let code = text.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let isLetterOrDigit: (Unicode.Scalar) -> Bool = {
            $0.properties.isAlphabetic && CharacterSet.letters.contains($0)
                || $0.properties.generalCategory == .decimalNumber
        }
        guard (6...32).contains(code.utf16.count), code.unicodeScalars.allSatisfy(isLetterOrDigit) else { return nil }
        return code
    }
}
