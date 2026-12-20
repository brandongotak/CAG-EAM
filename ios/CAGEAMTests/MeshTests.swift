import Foundation
import Testing
@testable import CAGEAM

private func hex(_ data: Data) -> String {
    data.map { String(format: "%02x", $0) }.joined()
}

private func bytes(_ hex: String) -> Data {
    var data = Data()
    var index = hex.startIndex
    while index < hex.endIndex {
        let next = hex.index(index, offsetBy: 2)
        data.append(UInt8(hex[index..<next], radix: 16)!)
        index = next
    }
    return data
}

/// Steps 1 to 4 of "Using the vectors on iOS" in the handoff.
struct EamCompactCodecTests {
    @Test func matchesEveryTestVector() throws {
        let vectors = try TestVector.loadAll()
        #expect(vectors.count >= 11)
        for vector in vectors {
            let verbose = try vector.text("verbose")
            let compact = try vector.text("compact")
            let meshPayload = try vector.text("meshPayload")
            #expect(EamCompactCodec.encode(verbose) == compact, "\(vector.name) encode")

            let cut = EamCompactCodec.meshPayload(compact)
            #expect(cut.text == meshPayload, "\(vector.name) meshPayload")
            #expect(cut.text.utf8.count == (vector.raw["meshPayloadBytes"] as? Int), "\(vector.name) meshPayloadBytes")
            #expect((cut.cutFrom != nil) == (vector.raw["truncated"] as? Bool), "\(vector.name) truncated")
            if let from = cut.cutFrom { #expect(from == (vector.raw["compactBytes"] as? Int), "\(vector.name) compactBytes") }

            #expect(EamCompactCodec.decode(meshPayload) == (try vector.text("decoded")), "\(vector.name) decode")
            #expect(!EamCompactCodec.isCompact(verbose), "\(vector.name) verbose is not compact")
            #expect(EamCompactCodec.isCompact(compact), "\(vector.name) compact")
            #expect(EamCompactCodec.isCompact(meshPayload), "\(vector.name) meshPayload is compact")
            #expect(EamCompactCodec.expand(meshPayload) == (try vector.text("decoded")))
            #expect(EamCompactCodec.expand(verbose) == verbose)
        }
    }

    @Test func theVectorsAgreeOnTheByteLimit() throws {
        let file = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("docs/eam-test-vectors.json")
        let root = try #require(try JSONSerialization.jsonObject(with: Data(contentsOf: file)) as? [String: Any])
        #expect(root["maxMeshBytes"] as? Int == EamCompactCodec.maxMeshBytes)
    }

    @Test func detectsCompactByItsSecondLine() {
        #expect(EamCompactCodec.isCompact("CAG-EAM\r\nCS:X"))
        #expect(EamCompactCodec.isCompact("anything\rCS:"))
        #expect(!EamCompactCodec.isCompact("CAG-EAM"))
        #expect(!EamCompactCodec.isCompact("CAG-EAM\n\nCS:X"))
        #expect(!EamCompactCodec.isCompact("CAG-EAM\ncs:X"))
    }

    @Test func cutsOnACharacterBoundary() {
        #expect(EamCompactCodec.meshPayload("abé", maxBytes: 3).text == "ab")
        #expect(EamCompactCodec.meshPayload("abé", maxBytes: 4).cutFrom == nil)
        #expect(EamCompactCodec.meshPayload("a😀b", maxBytes: 4).text == "a")
        #expect(EamCompactCodec.meshPayload("a😀b", maxBytes: 5).text == "a😀")
    }
}

/// The expected bytes were produced by Meshtastic's own Python library (meshtastic 2.7.11).
struct MeshProtoTests {
    @Test func writesWhatMeshtasticWrites() {
        #expect(hex(MeshProto.wantConfig(nonce: 0x1234_5678)) == "18f8acd19101")
        #expect(hex(MeshProto.heartbeat()) == "3a00")
        #expect(hex(MeshProto.textBroadcast("CAG-EAM #1\nCS:ALPHA é", channel: 2, id: 0x0ABC_DEF1, hopLimit: 3))
            == "0a2c15ffffffff1802221a080112164341472d45414d2023310a43533a414c50484120c3a935f1debc0a48035001")
        #expect(hex(MeshProto.textBroadcast("hi", channel: 0, id: 0x401, hopLimit: 7))
            == "0a1615ffffffff2206080112026869350104000048075001")
    }

    @Test func readsWhatMeshtasticWrites() {
        #expect(MeshProto.fromRadio(bytes("08011a0808d487cb8d0a4007")) == .myInfo(nodeNum: 0xA1B2_C3D4))
        #expect(MeshProto.fromRadio(bytes("0802222c088de0b75d121b0a09213062616466303064120a427261766f20426173651a024242250000b0402d00f15365"))
            == .node(num: 0x0BAD_F00D, name: "Bravo Base"))
        #expect(MeshProto.fromRadio(bytes("08032a083206080138014005")) == .hopLimit(5))
        #expect(MeshProto.fromRadio(bytes("08042a050a03388407")) == .other, "a config section other than LoRa")
        #expect(MeshProto.fromRadio(bytes("080538f8acd19101")) == .configComplete(nonce: 0x1234_5678))
        let compact = "CAG-EAM #7\nCS:BRAVO 2\nL1:\nL2:\nL3:G L4:G L5:Y L6:R L7:G L8:G+\nL9:"
        let textPacket = bytes("080612700d0df0ad0b15ffffffff18012244080112404341472d45414d2023370a43533a425241564f20320a4c313a0a4c323a0a4c333a47204c343a47204c353a59204c363a52204c373a47204c383a472b0a4c393a35630000003d7bf1536545000050c04802609fffffffffffffffff017803")
        #expect(MeshProto.fromRadio(textPacket) == .text(from: 0x0BAD_F00D, to: 0xFFFF_FFFF, channel: 1, text: compact))
        #expect(MeshProto.fromRadio(bytes("080712170d0df0ad0b15ffffffff18082a04010203043564000000")) == .other, "encrypted")
        #expect(MeshProto.fromRadio(bytes("0808121a0d4433221115d4c3b2a12209080312050d010203043565000000")) == .other, "a position")
        #expect(MeshProto.fromRadio(bytes("080912340d4433221115ffffffff22230804121f0a09213131323233333434120e436861726c6965204d6f62696c651a02434d3566000000"))
            == .node(num: 0x1122_3344, name: "Charlie Mobile"))
        #expect(MeshProto.fromRadio(bytes("080a5a09100f181020f1bdf355")) == .other, "queue status")
        #expect(MeshProto.fromRadio(bytes("080b4001")) == .rebooted)
    }

    @Test func rejectsBytesThatAreNotAMessage() {
        #expect(MeshProto.fromRadio(Data()) == .other)
        #expect(MeshProto.fromRadio(bytes("0a05")) == nil, "length runs past the end")
        #expect(MeshProto.fromRadio(bytes("ff")) == nil, "unfinished number")
        #expect(MeshProto.fromRadio(bytes("0b")) == nil, "unsupported wire type")
        #expect(MeshProto.nodeId(0x0BAD_F00D) == "!0badf00d")
    }
}

struct MeshSessionTests {
    private let text = "080612700d0df0ad0b15ffffffff18012244080112404341472d45414d2023370a43533a425241564f20320a4c313a0a4c323a0a4c333a47204c343a47204c353a59204c363a52204c373a47204c383a472b0a4c393a35630000003d7bf1536545000050c04802609fffffffffffffffff017803"

    @Test func configuresThenReceives() {
        var session = MeshSession(nonce: 0x1234_5678)
        #expect(hex(session.start) == "18f8acd19101")
        #expect(session.receive(bytes("08011a0808d487cb8d0a4007")) == nil)
        #expect(session.receive(bytes("08032a083206080138014005")) == nil)
        #expect(!session.ready)
        // A text can arrive before the radio knows who sent it.
        let compact = "CAG-EAM #7\nCS:BRAVO 2\nL1:\nL2:\nL3:G L4:G L5:Y L6:R L7:G L8:G+\nL9:"
        let expected = MeshSession.IncomingText(senderId: "!0badf00d", senderName: nil, channel: 1, text: compact)
        #expect(session.receive(bytes(text)) == .text(expected))
        #expect(session.receive(bytes("0802222c088de0b75d121b0a09213062616466303064120a427261766f20426173651a024242250000b0402d00f15365")) == nil)
        #expect(session.receive(bytes("080538f8acd19101")) == .ready)
        #expect(session.ready)
        #expect(session.myNodeNum == 0xA1B2_C3D4)
        #expect(session.hopLimit == 5)

        guard case .text(let incoming) = session.receive(bytes(text)) else {
            Issue.record("expected a text")
            return
        }
        #expect(incoming.senderName == "Bravo Base")
        // The radio's hop limit goes into what is sent.
        #expect(hex(session.broadcast("hi", channel: 0, id: 0x401))
            == "0a1615ffffffff2206080112026869350104000048055001")
    }

    @Test func ignoresAnotherRequestsCompletionAndNoticesARestart() {
        var session = MeshSession(nonce: 1)
        #expect(session.receive(bytes("080538f8acd19101")) == nil)
        #expect(!session.ready)
        #expect(session.hopLimit == 3, "Meshtastic's default until the radio says otherwise")
        #expect(session.receive(bytes("080b4001")) == .restarted)
        #expect(session.receive(bytes("0a05")) == nil)
    }
}


/// Sending and receiving EAMs over mesh, through AppModel with a stand-in radio.
@MainActor
struct MeshFlowTests {
    private let body = "CAG-EAM\nCallsign: ALPHA 1\n1. Location: 38.8977, -77.0365\n2. Group #: 4 / 2 defense capable\n"
        + "3. Security Status: Green\n4. Security Capability: Green\n5. Preparedness Status: Yellow\n"
        + "6. Medical Status: Red\n7. Mobility Status: Green\n8. Comms Status: Green\n9. Comms Method: GMRS 15"

    private func make() -> (model: AppModel, store: FakeStore, mesh: FakeMesh) {
        let store = FakeStore()
        let defaults = emptyDefaults()
        let net = NetChannel(api: APIClient(baseURL: URL(string: "https://unused.invalid")!),
                             tokens: InMemoryTokenStore(), defaults: defaults, store: store)
        let model = AppModel(net: net, defaults: defaults, store: store)
        let mesh = FakeMesh()
        model.mesh = mesh
        return (model, store, mesh)
    }

    @Test func broadcastsTheCompactFormOnTheChosenChannel() async {
        let (model, store, mesh) = make()
        model.sendViaMesh = true
        model.meshChannel = 2
        #expect(await model.sendEam(body))
        #expect(mesh.broadcasts.count == 1)
        #expect(mesh.broadcasts[0].channel == 2)
        #expect(mesh.broadcasts[0].text
            == "CAG-EAM #1\nCS:ALPHA 1\nL1:38.8977, -77.0365\nL2:4/2\nL3:G L4:G L5:Y L6:R L7:G L8:G\nL9:GMRS 15")
        // The Sent list keeps the full text, as Android's does.
        #expect(store.meshSent == [.init(eamNumber: 1, body: "CAG-EAM #1" + body.dropFirst(7), channelIndex: 2, sent: true, error: nil)])
        #expect(model.status == "EAM sent via Mesh.")
    }

    @Test func aLongEamIsCutToFitAndSaysSo() async throws {
        let (model, _, mesh) = make()
        model.sendViaMesh = true
        let long = try TestVector.named("long-truncated")
        #expect(await model.sendEam(try long.text("verbose")))
        // The vector's number is replaced by this phone's, so compare sizes, not text.
        #expect(mesh.broadcasts[0].text.utf8.count <= 200)
        #expect(model.status.hasPrefix("EAM sent via Mesh (EAM truncated: "))
        #expect(model.status.hasSuffix("b for LoRa MTU)"))
    }

    @Test func meshIsOffUntilTurnedOnAndNeedsARadio() async {
        let (model, store, mesh) = make()
        #expect(await model.sendEam(body) == false)
        #expect(mesh.broadcasts.isEmpty)

        model.sendViaMesh = true
        mesh.isReady = false
        #expect(await model.sendEam(body) == false)
        #expect(model.status == "Meshtastic radio not connected and no other way to send selected.")
        #expect(store.meshSent.isEmpty)
    }

    @Test func aFailedBroadcastIsLoggedAndReported() async {
        let (model, store, mesh) = make()
        model.sendViaMesh = true
        mesh.failure = MeshError(message: "Radio disconnected.")
        #expect(await model.sendEam(body) == false)
        #expect(store.meshSent.map(\.sent) == [false])
        #expect(store.meshSent.map(\.error) == ["Radio disconnected."])
        #expect(model.status == "Mesh send failed: Radio disconnected.")
    }

    @Test func meshAndSmsShareOneNumber() async {
        let (model, store, mesh) = make()
        let sms = FakeSmsSender()
        model.smsSender = sms
        model.sendViaMesh = true
        #expect(await model.sendEam(body, sms: .number("555-0101")))
        #expect(mesh.broadcasts[0].text.hasPrefix("CAG-EAM #1\nCS:"))
        #expect(sms.messages[0].body.hasPrefix("CAG-EAM #1\nCallsign:"))
        #expect(store.meshSent.map(\.eamNumber) == [1])
        #expect(model.status == "EAM sent via Mesh.\nEAM #1 to 555-0101: sent.")

        mesh.isReady = false
        #expect(await model.sendEam(body, sms: .number("555-0101")))
        #expect(model.status == "Mesh skipped: radio not connected.\nEAM #2 to 555-0101: sent.")
    }

    @Test func aReceivedCompactEamIsExpandedAndStored() {
        let (model, store, _) = make()
        let compact = "CAG-EAM #7\nCS:BRAVO 2\nL1:\nL2:\nL3:G L4:G L5:Y L6:R L7:G L8:G+\nL9:"
        let stored = model.handleMeshText(.init(senderId: "!0badf00d", senderName: "Bravo Base", channel: 0, text: compact))
        #expect(stored == EamCompactCodec.decode(compact))
        #expect(store.meshReceived == [.init(senderId: "!0badf00d", senderName: "Bravo Base", body: EamCompactCodec.decode(compact))])
        #expect(EamParser.parse(store.meshReceived[0].body)?.medicalStatus == "Red")
        #expect(model.status == "Received an EAM over mesh from Bravo Base.")
    }

    @Test func verboseEamsAreKeptAndOtherTextIsIgnored() {
        let (model, store, _) = make()
        #expect(model.handleMeshText(.init(senderId: "!00000001", senderName: nil, channel: 0, text: "hello mesh")) == nil)
        #expect(model.handleMeshText(.init(senderId: "!00000001", senderName: nil, channel: 3, text: "CAG-EAM #2\nCallsign: X")) != nil)
        #expect(store.meshReceived.map(\.body) == ["CAG-EAM #2\nCallsign: X"])
        #expect(model.status == "Received an EAM over mesh from !00000001.")
    }

    @Test func theChannelIsRememberedAndKeptInRange() {
        let defaults = emptyDefaults()
        let store = FakeStore()
        func model() -> AppModel {
            AppModel(net: NetChannel(api: APIClient(baseURL: URL(string: "https://unused.invalid")!),
                                     tokens: InMemoryTokenStore(), defaults: defaults, store: store),
                     defaults: defaults, store: store)
        }
        let first = model()
        #expect(first.meshChannel == 0)
        first.meshChannel = 5
        #expect(model().meshChannel == 5)
        defaults.set(42, forKey: "mesh.channel_index")
        #expect(model().meshChannel == 7)
    }
}
