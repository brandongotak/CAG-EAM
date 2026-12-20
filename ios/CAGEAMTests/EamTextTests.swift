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
}
