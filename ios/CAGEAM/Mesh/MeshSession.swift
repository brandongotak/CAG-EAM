import Foundation

/// What the app knows about the radio it is talking to, built up from the messages the
/// radio sends. Holds no Bluetooth code, so it can be tested with recorded bytes.
struct MeshSession: Equatable, Sendable {
    /// A text message that arrived over the mesh.
    struct IncomingText: Equatable, Sendable {
        /// The sending node, as `!0badf00d`.
        var senderId: String
        /// The node's name, if the radio knows it.
        var senderName: String?
        var channel: Int
        var text: String
    }

    enum Event: Equatable, Sendable {
        /// The radio has sent all its configuration and is ready to send and receive.
        case ready
        case text(IncomingText)
        /// The radio restarted and must be asked for its configuration again.
        case restarted
    }

    /// The number sent with the configuration request; the radio echoes it when done.
    let nonce: UInt32
    private(set) var ready = false
    private(set) var myNodeNum: UInt32?
    /// How many times other nodes may relay a message this radio sends. Meshtastic's
    /// default is 3; the radio reports its own setting during configuration.
    private(set) var hopLimit = 3
    private(set) var nodeNames: [UInt32: String] = [:]

    init(nonce: UInt32 = .random(in: 1...UInt32.max)) {
        self.nonce = nonce
    }

    /// The first message to write to the radio.
    var start: Data { MeshProto.wantConfig(nonce: nonce) }

    /// Takes one message read from the radio.
    mutating func receive(_ data: Data) -> Event? {
        switch MeshProto.fromRadio(data) {
        case .myInfo(let nodeNum):
            myNodeNum = nodeNum
        case .node(let num, let name):
            nodeNames[num] = name
        case .hopLimit(let limit):
            if limit > 0 { hopLimit = limit }
        case .configComplete(let echoed) where echoed == nonce:
            ready = true
            return .ready
        case .text(let from, _, let channel, let text):
            // A radio does not hand back its own messages, but be sure.
            guard from != myNodeNum || myNodeNum == nil else { return nil }
            return .text(IncomingText(senderId: MeshProto.nodeId(from), senderName: nodeNames[from],
                                      channel: channel, text: text))
        case .rebooted:
            ready = false
            return .restarted
        default:
            break
        }
        return nil
    }

    /// A text message to every node on a channel, ready to write to the radio.
    func broadcast(_ text: String, channel: Int, id: UInt32 = .random(in: 1...UInt32.max)) -> Data {
        MeshProto.textBroadcast(text, channel: channel, id: id, hopLimit: hopLimit)
    }
}
