import Foundation
import Testing
@testable import CAGEAM

/// The form must produce the same text as Android's `buildEamBody`. The expected texts are
/// the `verbose` entries of the shared test vectors, which Android generated.
@MainActor
struct EamFormTests {
    @Test func untouchedFormMatchesAndroidsBlankForm() throws {
        let expected = try TestVector.named("blank-form").text("verbose")
        #expect(EamText.numbered(EamForm().body, number: 1) == expected)
    }

    @Test func typicalEamWithOneCommsMethod() throws {
        var form = EamForm()
        form.callsign = "ALPHA 1"
        form.location = "38.8977, -77.0365"
        form.people = "4"
        form.defenseCapable = "2"
        form.commsStatus = "Green"
        form.commsMethods = [CommsEntry(type: .gmrs, detail: "15")]
        let expected = try TestVector.named("all-green-numbered").text("verbose")
        #expect(EamText.numbered(form.body, number: 12) == expected)
    }

    @Test func severalCommsMethodsAreNumberedInPriorityOrder() throws {
        var form = EamForm()
        form.callsign = "BRAVO"
        form.location = "18S UJ 23371 06519"
        form.people = "6"
        form.defenseCapable = "3"
        form.securityStatus = "Red"
        form.securityCapability = "Yellow"
        form.preparedness = "Green+"
        form.medical = "Green"
        form.mobility = "Yellow"
        form.commsStatus = "Red"
        form.commsMethods = [
            CommsEntry(type: .frs, detail: "3"),
            CommsEntry(type: .hamSimplex, detail: "146.520"),
            CommsEntry(type: .signal),
        ]
        let expected = try TestVector.named("mixed-statuses-multiple-comms").text("verbose")
        #expect(EamText.numbered(form.body, number: 7) == expected)
    }

    @Test func commsMethodLabels() {
        #expect(CommsEntry(type: .signal).label == "Signal")
        #expect(CommsEntry(type: .signal, detail: "   ").label == "Signal")
        #expect(CommsEntry(type: .phone, detail: "555-0100").label == "Phone/SMS 555-0100")
        #expect(CommsType.allCases.map(\.label) == [
            "FRS", "GMRS", "MURS", "Ham Simplex", "Ham Repeater", "HF Voice", "HF Digital",
            "Phone/SMS", "Signal", "Telegram", "Winlink", "inReach", "Other",
        ])
        #expect(CommsType.allCases.filter { $0.detailHint == nil } == [.signal, .telegram, .winlink, .inReach])
    }

    @Test func whatTheFormBuildsParsesBackToTheSameValues() throws {
        var form = EamForm()
        form.callsign = "LIMA 6"
        form.location = "-33.8688, 151.2093"
        form.securityStatus = "Red"
        form.mobility = "Yellow"
        let parsed = try #require(EamParser.parse(EamText.numbered(form.body, number: 5)))
        #expect(parsed == ParsedEam(
            eamNumber: 5, callsign: "LIMA 6", latitude: -33.8688, longitude: 151.2093,
            securityStatus: "Red", securityCapability: "Green", preparedness: "Green",
            medicalStatus: "Green", mobilityStatus: "Yellow", commsStatus: "Yellow"
        ))
    }

    // MARK: - Defaults, through AppModel

    private func model(defaults: UserDefaults) -> AppModel {
        let store = FakeStore()
        let net = NetChannel(api: APIClient(baseURL: URL(string: "https://unused.invalid")!),
                             tokens: InMemoryTokenStore(), defaults: defaults, store: store)
        return AppModel(net: net, defaults: defaults, store: store)
    }

    @Test func defaultsAreSavedAndPrefillTheNextSession() {
        let defaults = emptyDefaults()
        let first = model(defaults: defaults)
        #expect(first.form == EamForm())
        first.defaults.callsign = "MIKE 7"
        first.defaults.location = "Rally point 2"
        first.defaults.commsMethod = "FRS ch 3"

        let next = model(defaults: defaults)
        #expect(next.defaults == EamDefaults(callsign: "MIKE 7", location: "Rally point 2", commsMethod: "FRS ch 3"))
        #expect(next.form.callsign == "MIKE 7")
        #expect(next.form.location == "", "the default location is applied only on request")
        #expect(next.form.commsLine == "Other FRS ch 3")

        next.applyDefaults()
        #expect(next.form.location == "Rally point 2")
    }

    @Test func clearingTheFormKeepsTheDefaultCallsign() {
        let defaults = emptyDefaults()
        let model = model(defaults: defaults)
        model.defaults.callsign = "MIKE 7"
        model.form.callsign = "SOMEONE ELSE"
        model.form.location = "here"
        model.form.securityStatus = "Red"
        model.form.commsMethods = [CommsEntry(type: .signal)]
        model.clearForm()

        var expected = EamForm()
        expected.callsign = "MIKE 7"
        #expect(model.form == expected)
    }
}
