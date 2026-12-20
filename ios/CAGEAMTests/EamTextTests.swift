import Foundation
import Testing
@testable import CAGEAM

struct EamTextTests {
    @Test func recognisesAnEam() {
        #expect(EamText.isEam("CAG-EAM #4\nCallsign: X"))
        #expect(EamText.isEam("  \n\tcag-eam\nCallsign: X"))
        #expect(!EamText.isEam("Hello"))
        #expect(!EamText.isEam("Re: CAG-EAM #4"))
        #expect(!EamText.isEam(""))
    }

    @Test func readsTheEamNumber() {
        #expect(EamText.eamNumber(in: "CAG-EAM #12\nCallsign: X") == 12)
        #expect(EamText.eamNumber(in: "cag-eam   #7") == 7)
        #expect(EamText.eamNumber(in: "CAG-EAM\nCallsign: X") == nil)
        #expect(EamText.eamNumber(in: "CAG-EAM #99999999999999999999999") == nil)
    }

    @Test func numbersOnlyTheFirstMarker() {
        #expect(EamText.numbered("CAG-EAM\nCallsign: CAG-EAM", number: 3) == "CAG-EAM #3\nCallsign: CAG-EAM")
    }

    @Test func blankTemplateMatchesAndroid() {
        // What Android's buildEamBody returns when every field is empty.
        let expected = "CAG-EAM\nCallsign: \n1. Location: \n2. Group #:  /  defense capable\n"
            + "3. Security Status: \n4. Security Capability: \n5. Preparedness Status: \n"
            + "6. Medical Status: \n7. Mobility Status: \n8. Comms Status: \n9. Comms Method: "
        #expect(EamText.blankTemplate == expected)
    }

    /// Checks the parts of the format built so far against docs/eam-test-vectors.json,
    /// which the Android app generates. The codec and field parser join it in later stages.
    @Test func agreesWithTheSharedTestVectors() throws {
        let file = URL(fileURLWithPath: #filePath)   // ios/CAGEAMTests/EamTextTests.swift
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("docs/eam-test-vectors.json")
        let root = try #require(try JSONSerialization.jsonObject(with: Data(contentsOf: file)) as? [String: Any])
        let vectors = try #require(root["vectors"] as? [[String: Any]])
        #expect(vectors.count >= 11)
        for vector in vectors {
            let name = vector["name"] as? String ?? "?"
            for (textKey, parsedKey) in [("verbose", "parsed"), ("decoded", "parsedFromDecoded")] {
                let text = try #require(vector[textKey] as? String, "\(name).\(textKey)")
                let parsed = vector[parsedKey] as? [String: Any]
                #expect(EamText.isEam(text) == (parsed != nil), "\(name).\(textKey): stored or not")
                if let parsed {
                    let expected = (parsed["eamNumber"] as? NSNumber)?.int64Value
                    #expect(EamText.eamNumber(in: text) == expected, "\(name).\(textKey): EAM number")
                }
            }
        }
    }
}
