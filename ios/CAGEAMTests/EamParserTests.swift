import Foundation
import Testing
@testable import CAGEAM

struct EamParserTests {
    /// Step 5 of "Using the vectors on iOS" in the handoff: parsing `verbose` gives `parsed`,
    /// and parsing `decoded` gives `parsedFromDecoded`.
    @Test func parsesEveryTestVectorAsAndroidDoes() throws {
        let vectors = try TestVector.loadAll()
        #expect(vectors.count >= 11)
        for vector in vectors {
            for (textKey, parsedKey) in [("verbose", "parsed"), ("decoded", "parsedFromDecoded")] {
                let label = "\(vector.name).\(textKey)"
                let actual = EamParser.parse(try vector.text(textKey))
                guard let expected = vector.parsed(parsedKey) else {
                    #expect(actual == nil, "\(label) is not an EAM and must not be stored")
                    continue
                }
                let parsed = try #require(actual, "\(label) should parse")
                #expect(parsed.eamNumber == (expected["eamNumber"] as? NSNumber)?.int64Value, "\(label) eamNumber")
                #expect(parsed.latitude == (expected["latitude"] as? NSNumber)?.doubleValue, "\(label) latitude")
                #expect(parsed.longitude == (expected["longitude"] as? NSNumber)?.doubleValue, "\(label) longitude")
                let texts: [(String, String?)] = [
                    ("callsign", parsed.callsign),
                    ("securityStatus", parsed.securityStatus),
                    ("securityCapability", parsed.securityCapability),
                    ("preparedness", parsed.preparedness),
                    ("medicalStatus", parsed.medicalStatus),
                    ("mobilityStatus", parsed.mobilityStatus),
                    ("commsStatus", parsed.commsStatus),
                ]
                for (key, value) in texts {
                    // A null text field and an empty one both mean "missing".
                    #expect((value ?? "") == (expected[key] as? String ?? ""), "\(label) \(key)")
                }
            }
        }
    }

    @Test func anEmptyFieldDoesNotSwallowTheNextLine() throws {
        // The bug fixed in Android commit 7e1ae8d.
        let parsed = try #require(EamParser.parse("CAG-EAM\nCallsign:\n1. Location: \n3. Security Status:\n4. Security Capability: Red"))
        #expect(parsed.callsign == nil)
        #expect(parsed.securityStatus == nil)
        #expect(parsed.securityCapability == "Red")
    }

    @Test func coordinatesMustBeDecimalAndInRange() {
        #expect(EamParser.coordinates(in: "1. Location: 38.8977, -77.0365 near the bridge")?.0 == 38.8977)
        #expect(EamParser.coordinates(in: "1. Location: +10.5,20.25")?.1 == 20.25)
        #expect(EamParser.coordinates(in: "1. Location: 91.0, 10.0") == nil)
        #expect(EamParser.coordinates(in: "1. Location: 10.0, 181.0") == nil)
        #expect(EamParser.coordinates(in: "1. Location: 38, -77") == nil)
        #expect(EamParser.coordinates(in: "1. location: 38.8977, -77.0365") == nil, "the label is case-sensitive")
        #expect(EamParser.coordinates(in: "1. Location: 18S UJ 23371 06519") == nil)
    }

    @Test func labelsAreMatchedWithoutRegardToCase() throws {
        let parsed = try #require(EamParser.parse("cag-eam #2\nCALLSIGN:  kilo  \n3. security status:\tYELLOW "))
        #expect(parsed.eamNumber == 2)
        #expect(parsed.callsign == "kilo")
        #expect(parsed.securityStatus == "Yellow")
    }
}

func == (a: (Double, Double)?, b: (Double, Double)?) -> Bool {
    switch (a, b) {
    case (nil, nil): true
    case let (a?, b?): a.0 == b.0 && a.1 == b.1
    default: false
    }
}
