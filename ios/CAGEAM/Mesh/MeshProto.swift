import Foundation

/// The few Meshtastic protobuf messages this app exchanges with a radio, written and
/// read by hand so the app needs no protobuf library. Field numbers are from
/// Meshtastic's `mesh.proto`, `config.proto` and `portnums.proto`; the tests compare the
/// bytes with ones produced by Meshtastic's own Python library.
enum MeshProto {
    static let broadcast: UInt32 = 0xFFFF_FFFF
    static let textMessagePort: UInt64 = 1
    static let nodeInfoPort: UInt64 = 4

    // MARK: - To the radio

    /// Asks the radio to send its configuration, ending with `configComplete(nonce)`.
    static func wantConfig(nonce: UInt32) -> Data {
        var out = Writer()
        out.varint(field: 3, UInt64(nonce))
        return out.data
    }

    /// Tells the radio the phone is still there.
    static func heartbeat() -> Data {
        var out = Writer()
        out.bytes(field: 7, Data())
        return out.data
    }

    /// A text message broadcast to every node on a channel.
    static func textBroadcast(_ text: String, channel: Int, id: UInt32, hopLimit: Int) -> Data {
        var decoded = Writer()
        decoded.varint(field: 1, textMessagePort)
        decoded.bytes(field: 2, Data(text.utf8))

        var packet = Writer()
        packet.fixed32(field: 2, broadcast)
        if channel != 0 { packet.varint(field: 3, UInt64(channel)) }
        packet.bytes(field: 4, decoded.data)
        packet.fixed32(field: 6, id)
        if hopLimit != 0 { packet.varint(field: 9, UInt64(hopLimit)) }
        packet.varint(field: 10, 1)   // want_ack

        var out = Writer()
        out.bytes(field: 1, packet.data)
        return out.data
    }

    // MARK: - From the radio

    /// What a `FromRadio` message means to this app. Everything else is `other`.
    enum FromRadio: Equatable, Sendable {
        case myInfo(nodeNum: UInt32)
        case node(num: UInt32, name: String)
        case hopLimit(Int)
        case configComplete(nonce: UInt32)
        case text(from: UInt32, to: UInt32, channel: Int, text: String)
        case rebooted
        case other
    }

    /// Reads one `FromRadio` message. Returns nil if the bytes are not a protobuf message.
    static func fromRadio(_ data: Data) -> FromRadio? {
        guard let fields = Reader.fields(data) else { return nil }
        for field in fields {
            switch (field.number, field.value) {
            case (2, .bytes(let packet)): return meshPacket(packet)
            case (3, .bytes(let info)):
                guard let num = Reader.fields(info)?.varint(1) else { return .other }
                return .myInfo(nodeNum: UInt32(truncatingIfNeeded: num))
            case (4, .bytes(let info)):
                guard let node = Reader.fields(info), let num = node.varint(1),
                      let name = node.bytes(2).flatMap(userName) else { return .other }
                return .node(num: UInt32(truncatingIfNeeded: num), name: name)
            case (5, .bytes(let config)):
                guard let lora = Reader.fields(config)?.bytes(6), let fields = Reader.fields(lora) else { return .other }
                return .hopLimit(Int(fields.varint(8) ?? 0))
            case (7, .varint(let nonce)): return .configComplete(nonce: UInt32(truncatingIfNeeded: nonce))
            case (8, .varint(let flag)) where flag != 0: return .rebooted
            default: continue
            }
        }
        return .other
    }

    private static func meshPacket(_ data: Data) -> FromRadio {
        // An encrypted packet is one the radio has no key for; there is nothing to read.
        guard let packet = Reader.fields(data), let decoded = packet.bytes(4).flatMap(Reader.fields),
              let payload = decoded.bytes(2) else { return .other }
        let from = packet.fixed32(1) ?? 0
        switch decoded.varint(1) {
        case textMessagePort:
            return .text(from: from, to: packet.fixed32(2) ?? 0, channel: Int(packet.varint(3) ?? 0),
                         text: String(decoding: payload, as: UTF8.self))
        case nodeInfoPort:
            // A node announcing its name over the air.
            return userName(payload).map { .node(num: from, name: $0) } ?? .other
        default:
            return .other
        }
    }

    /// The long name in a `User` message, or its short name, or nil if it has neither.
    private static func userName(_ data: Data) -> String? {
        guard let user = Reader.fields(data) else { return nil }
        for number in [2, 3] {
            if let name = user.bytes(number).map({ String(decoding: $0, as: UTF8.self) }), !name.isEmpty { return name }
        }
        return nil
    }

    /// A node number as Meshtastic writes it: `!0badf00d`.
    static func nodeId(_ num: UInt32) -> String {
        "!" + String(format: "%08x", num)
    }

    // MARK: - Wire format

    struct Writer {
        private(set) var data = Data()

        private mutating func raw(_ value: UInt64) {
            var value = value
            while value >= 0x80 {
                data.append(UInt8(value & 0x7F) | 0x80)
                value >>= 7
            }
            data.append(UInt8(value))
        }

        mutating func varint(field: Int, _ value: UInt64) {
            raw(UInt64(field) << 3)
            raw(value)
        }

        mutating func fixed32(field: Int, _ value: UInt32) {
            raw(UInt64(field) << 3 | 5)
            withUnsafeBytes(of: value.littleEndian) { data.append(contentsOf: $0) }
        }

        mutating func bytes(field: Int, _ value: Data) {
            raw(UInt64(field) << 3 | 2)
            raw(UInt64(value.count))
            data.append(value)
        }
    }

    struct Field {
        enum Value {
            case varint(UInt64)
            case fixed32(UInt32)
            case fixed64(UInt64)
            case bytes(Data)
        }

        let number: Int
        let value: Value
    }

    enum Reader {
        /// Every field of a message, in order. Nil if the bytes are malformed.
        static func fields(_ data: Data) -> [Field]? {
            let bytes = [UInt8](data)
            var index = 0
            var result: [Field] = []

            func varint() -> UInt64? {
                var value: UInt64 = 0
                var shift: UInt64 = 0
                while index < bytes.count, shift < 64 {
                    let byte = bytes[index]
                    index += 1
                    value |= UInt64(byte & 0x7F) << shift
                    if byte & 0x80 == 0 { return value }
                    shift += 7
                }
                return nil
            }

            while index < bytes.count {
                guard let key = varint(), key >> 3 > 0, key >> 3 <= UInt64(Int32.max) else { return nil }
                let number = Int(key >> 3)
                switch key & 7 {
                case 0:
                    guard let value = varint() else { return nil }
                    result.append(Field(number: number, value: .varint(value)))
                case 1:
                    guard index + 8 <= bytes.count else { return nil }
                    let value = bytes[index..<index + 8].reversed().reduce(UInt64(0)) { $0 << 8 | UInt64($1) }
                    index += 8
                    result.append(Field(number: number, value: .fixed64(value)))
                case 2:
                    guard let length = varint(), length <= UInt64(bytes.count - index) else { return nil }
                    result.append(Field(number: number, value: .bytes(Data(bytes[index..<index + Int(length)]))))
                    index += Int(length)
                case 5:
                    guard index + 4 <= bytes.count else { return nil }
                    let value = bytes[index..<index + 4].reversed().reduce(UInt32(0)) { $0 << 8 | UInt32($1) }
                    index += 4
                    result.append(Field(number: number, value: .fixed32(value)))
                default:
                    return nil
                }
            }
            return result
        }
    }
}

extension [MeshProto.Field] {
    // The last occurrence wins, as protobuf requires for a repeated scalar field.
    func varint(_ number: Int) -> UInt64? {
        for field in reversed() where field.number == number {
            if case .varint(let value) = field.value { return value }
        }
        return nil
    }

    func fixed32(_ number: Int) -> UInt32? {
        for field in reversed() where field.number == number {
            if case .fixed32(let value) = field.value { return value }
        }
        return nil
    }

    func bytes(_ number: Int) -> Data? {
        for field in reversed() where field.number == number {
            if case .bytes(let value) = field.value { return value }
        }
        return nil
    }
}
