import CoreImage
import Foundation
import Testing
@testable import CAGEAM

struct InviteQrTests {
    @Test func qrTextIsThePrefixAndTheCode() {
        #expect(InviteQr.text(for: "ABCDEFGHJK") == "CAGEAM-INVITE:ABCDEFGHJK")
    }

    @Test func acceptsThePrefixedFormAndABareCode() {
        #expect(InviteQr.parse("CAGEAM-INVITE:ABCDEFGHJK") == "ABCDEFGHJK")
        #expect(InviteQr.parse("  cageam-invite: abcdefghjk \n") == "ABCDEFGHJK", "prefix in any case; result uppercased")
        #expect(InviteQr.parse("abcdefghjk") == "ABCDEFGHJK")
        #expect(InviteQr.parse("ABC234") == "ABC234", "6 is the shortest")
        #expect(InviteQr.parse(String(repeating: "A", count: 32)) != nil, "32 is the longest")
    }

    @Test func rejectsAnythingElse() {
        #expect(InviteQr.parse("") == nil)
        #expect(InviteQr.parse("CAGEAM-INVITE:") == nil)
        #expect(InviteQr.parse("ABC23") == nil, "too short")
        #expect(InviteQr.parse(String(repeating: "A", count: 33)) == nil, "too long")
        #expect(InviteQr.parse("https://example.com/join") == nil)
        #expect(InviteQr.parse("ABCDE-FGHJK") == nil, "only letters and digits")
        #expect(InviteQr.parse("CAGEAM-INVITE:ABCDE FGHJK") == nil)
    }

    /// What the app draws must read back as the invite text, and parse to the code.
    @Test func generatedQrCodeReadsBackAsTheInvite() throws {
        let image = try #require(QRCode.uiImage(for: InviteQr.text(for: "6F8PVQGSZ8"))?.cgImage)
        let detector = try #require(CIDetector(ofType: CIDetectorTypeQRCode, context: nil,
                                               options: [CIDetectorAccuracy: CIDetectorAccuracyHigh]))
        let found = detector.features(in: CIImage(cgImage: image)).compactMap { ($0 as? CIQRCodeFeature)?.messageString }
        #expect(found == ["CAGEAM-INVITE:6F8PVQGSZ8"])
        #expect(found.first.flatMap(InviteQr.parse) == "6F8PVQGSZ8")
    }
}
