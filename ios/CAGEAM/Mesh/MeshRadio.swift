import CoreBluetooth
import Observation
import UIKit
import UserNotifications

/// Something that can broadcast a text over the mesh. A protocol so tests can stand in for the radio.
@MainActor
protocol MeshLink: AnyObject {
    /// True once a radio is connected and has sent its configuration.
    var isReady: Bool { get }
    /// Hands a text to the radio to broadcast on a channel. Returns once the radio has taken it.
    func broadcast(text: String, channel: Int) async throws
}

struct MeshError: Error, Equatable {
    let message: String
}

/// A Meshtastic radio reached directly over Bluetooth LE. On Android the app goes through
/// the Meshtastic app's service; iOS has no such thing, so this does what the Meshtastic
/// app does: write `ToRadio` messages, and read `FromRadio` messages until none are left
/// whenever the radio signals there are more.
@MainActor
@Observable
final class MeshRadio: NSObject, MeshLink {
    enum State: Equatable {
        /// No radio chosen.
        case idle
        /// Bluetooth cannot be used; the text says why.
        case unavailable(String)
        case scanning
        /// Waiting for the chosen radio to come into range.
        case connecting(String)
        /// Connected; reading the radio's configuration.
        case configuring(String)
        case ready(String)
    }

    struct Found: Identifiable, Equatable {
        let id: UUID
        var name: String
    }

    private(set) var state = State.idle
    /// Radios seen while scanning.
    private(set) var found: [Found] = []
    private(set) var lastError: String?
    /// Called with every text message the radio receives.
    @ObservationIgnored var onText: ((MeshSession.IncomingText) -> Void)?

    var isReady: Bool {
        if case .ready = state { return true }
        return false
    }

    // Meshtastic's Bluetooth service and characteristics.
    private static let service = CBUUID(string: "6ba1b218-15a8-461f-9fa8-5dcae273eafd")
    private static let toRadioID = CBUUID(string: "f75c76d2-129e-4dad-a1dd-7866124401e7")
    private static let fromRadioID = CBUUID(string: "2c55e69e-4993-11ed-b878-0242ac120002")
    private static let fromNumID = CBUUID(string: "ed9da18c-a800-4f66-a670-aa7547e34453")
    private static let savedIdKey = "mesh.radio_id"
    private static let savedNameKey = "mesh.radio_name"
    private static let heartbeatSeconds: UInt64 = 300

    @ObservationIgnored private let defaults: UserDefaults
    @ObservationIgnored private var central: CBCentralManager?
    @ObservationIgnored private var seen: [UUID: CBPeripheral] = [:]
    @ObservationIgnored private var peripheral: CBPeripheral?
    @ObservationIgnored private var toRadio: CBCharacteristic?
    @ObservationIgnored private var fromRadio: CBCharacteristic?
    @ObservationIgnored private var session = MeshSession()
    @ObservationIgnored private var wantsScan = false
    @ObservationIgnored private var draining = false
    @ObservationIgnored private var readAgain = false
    /// One entry per write the radio has not yet acknowledged; nil for the app's own housekeeping.
    @ObservationIgnored private var writes: [CheckedContinuation<Void, Error>?] = []
    @ObservationIgnored private var heartbeat: Task<Void, Never>?

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    private var savedId: UUID? {
        defaults.string(forKey: Self.savedIdKey).flatMap(UUID.init)
    }

    private var radioName: String {
        defaults.string(forKey: Self.savedNameKey) ?? peripheral?.name ?? "radio"
    }

    // MARK: - Control

    /// Reconnects to the radio chosen earlier, if there is one. Does nothing otherwise, so
    /// a phone that never uses mesh is never asked for Bluetooth access.
    func start() {
        guard savedId != nil, central == nil else { return }
        state = .connecting(radioName)
        makeCentral()
    }

    func scan() {
        wantsScan = true
        lastError = nil
        found = []
        if central == nil { makeCentral() }
        beginScanIfPossible()
    }

    func stopScan() {
        wantsScan = false
        central?.stopScan()
        if state == .scanning { state = peripheral == nil ? .idle : .connecting(radioName) }
    }

    func connect(_ id: UUID) {
        guard let chosen = seen[id] else { return }
        wantsScan = false
        central?.stopScan()
        defaults.set(id.uuidString, forKey: Self.savedIdKey)
        defaults.set(found.first { $0.id == id }?.name ?? chosen.name ?? "radio", forKey: Self.savedNameKey)
        connect(to: chosen)
    }

    /// Disconnects and stops reconnecting to the chosen radio.
    func forget() {
        defaults.removeObject(forKey: Self.savedIdKey)
        defaults.removeObject(forKey: Self.savedNameKey)
        if let peripheral { central?.cancelPeripheralConnection(peripheral) }
        peripheral = nil
        linkLost(MeshError(message: "Radio disconnected."))
        lastError = nil
        if case .unavailable = state { return }
        state = .idle
    }

    func broadcast(text: String, channel: Int) async throws {
        guard isReady, let peripheral, let toRadio else { throw MeshError(message: "Not connected") }
        let message = session.broadcast(text, channel: channel)
        try await withCheckedThrowingContinuation { continuation in
            writes.append(continuation)
            peripheral.writeValue(message, for: toRadio, type: .withResponse)
        }
    }

    // MARK: - Connection

    private func makeCentral() {
        central = CBCentralManager(delegate: self, queue: nil)
    }

    private func beginScanIfPossible() {
        guard wantsScan, let central, central.state == .poweredOn else { return }
        state = .scanning
        // A radio that iOS is already connected to does not advertise, so ask for those too.
        for known in central.retrieveConnectedPeripherals(withServices: [Self.service]) { note(known, name: nil) }
        central.scanForPeripherals(withServices: [Self.service])
    }

    private func note(_ peripheral: CBPeripheral, name: String?) {
        seen[peripheral.identifier] = peripheral
        let name = name ?? peripheral.name ?? "Meshtastic radio"
        if let index = found.firstIndex(where: { $0.id == peripheral.identifier }) {
            found[index].name = name
        } else {
            found.append(Found(id: peripheral.identifier, name: name))
        }
    }

    private func connect(to chosen: CBPeripheral) {
        if let peripheral, peripheral !== chosen { central?.cancelPeripheralConnection(peripheral) }
        peripheral = chosen
        chosen.delegate = self
        state = .connecting(radioName)
        // A connection request does not time out: it completes when the radio is in range.
        central?.connect(chosen)
    }

    private func reconnectSaved() {
        guard let central, let savedId, peripheral == nil else { return }
        if let known = central.retrievePeripherals(withIdentifiers: [savedId]).first {
            connect(to: known)
        } else {
            // iOS no longer knows the radio; it has to be found again.
            forget()
            lastError = "The saved radio was not found. Use Find Radios to choose it again."
        }
    }

    /// Clears everything tied to the current link and fails the sends waiting on it.
    private func linkLost(_ error: Error) {
        heartbeat?.cancel()
        heartbeat = nil
        toRadio = nil
        fromRadio = nil
        draining = false
        readAgain = false
        let waiting = writes
        writes = []
        for continuation in waiting { continuation?.resume(throwing: error) }
    }

    private func write(_ data: Data) {
        guard let peripheral, let toRadio else { return }
        writes.append(nil)
        peripheral.writeValue(data, for: toRadio, type: .withResponse)
    }

    /// Reads messages from the radio until it has none left.
    private func drain() {
        guard let peripheral, let fromRadio else { return }
        if draining {
            readAgain = true
            return
        }
        draining = true
        peripheral.readValue(for: fromRadio)
    }

    private func handle(_ event: MeshSession.Event?) {
        switch event {
        case .ready:
            state = .ready(radioName)
            lastError = nil
            heartbeat?.cancel()
            heartbeat = Task { [weak self] in
                while !Task.isCancelled {
                    try? await Task.sleep(nanoseconds: Self.heartbeatSeconds * 1_000_000_000)
                    guard !Task.isCancelled, let self, self.isReady else { return }
                    self.write(MeshProto.heartbeat())
                }
            }
            Task { await MeshAlerts.askPermission() }
        case .text(let incoming):
            onText?(incoming)
        case .restarted:
            state = .configuring(radioName)
            session = MeshSession()
            write(session.start)
        case nil:
            break
        }
    }

    private func describe(_ error: Error) -> String {
        if let error = error as? CBATTError,
           [.insufficientAuthentication, .insufficientEncryption, .insufficientAuthorization].contains(error.code) {
            return "Pairing failed. Enter the PIN shown on the radio when iOS asks for it."
        }
        return error.localizedDescription
    }
}

// Core Bluetooth calls its delegates on the main queue, because the manager is made with none.
extension MeshRadio: @preconcurrency CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        switch central.state {
        case .poweredOn:
            if case .unavailable = state { state = .idle }
            if wantsScan { beginScanIfPossible() } else { reconnectSaved() }
        case .poweredOff:
            unavailable("Bluetooth is turned off.")
        case .unauthorized:
            unavailable("Bluetooth access is off for CAG-EAM. Allow it in iOS Settings.")
        case .unsupported:
            unavailable("Bluetooth is not available on this device.")
        default:
            break
        }
    }

    private func unavailable(_ reason: String) {
        peripheral = nil
        linkLost(MeshError(message: reason))
        state = .unavailable(reason)
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral,
                        advertisementData: [String: Any], rssi RSSI: NSNumber) {
        note(peripheral, name: advertisementData[CBAdvertisementDataLocalNameKey] as? String)
    }

    func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        guard peripheral === self.peripheral else { return }
        state = .configuring(radioName)
        peripheral.discoverServices([Self.service])
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        guard peripheral === self.peripheral else { return }
        lastError = error.map(describe) ?? "Could not connect to the radio."
        state = .connecting(radioName)
        central.connect(peripheral)
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        guard peripheral === self.peripheral else { return }
        linkLost(MeshError(message: "Radio disconnected."))
        // Keep asking: iOS reconnects when the radio is back in range or switched on.
        state = .connecting(radioName)
        central.connect(peripheral)
    }
}

extension MeshRadio: @preconcurrency CBPeripheralDelegate {
    func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        guard let service = peripheral.services?.first(where: { $0.uuid == Self.service }) else {
            lastError = error.map(describe) ?? "That device is not a Meshtastic radio."
            return
        }
        peripheral.discoverCharacteristics([Self.toRadioID, Self.fromRadioID, Self.fromNumID], for: service)
    }

    func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        let all = service.characteristics ?? []
        guard let to = all.first(where: { $0.uuid == Self.toRadioID }),
              let from = all.first(where: { $0.uuid == Self.fromRadioID }) else {
            lastError = error.map(describe) ?? "The radio's firmware is too old for CAG-EAM. Update it with the Meshtastic app."
            return
        }
        toRadio = to
        fromRadio = from
        if let num = all.first(where: { $0.uuid == Self.fromNumID }) { peripheral.setNotifyValue(true, for: num) }
        session = MeshSession()
        write(session.start)
    }

    func peripheral(_ peripheral: CBPeripheral, didWriteValueFor characteristic: CBCharacteristic, error: Error?) {
        guard characteristic.uuid == Self.toRadioID, !writes.isEmpty else { return }
        let continuation = writes.removeFirst()
        if let error {
            lastError = describe(error)
            continuation?.resume(throwing: MeshError(message: describe(error)))
        } else {
            continuation?.resume()
        }
        // The radio may have an answer waiting.
        drain()
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        if characteristic.uuid == Self.fromNumID {
            drain()
            return
        }
        guard characteristic.uuid == Self.fromRadioID else { return }
        if let error {
            draining = false
            lastError = describe(error)
            return
        }
        guard let data = characteristic.value, !data.isEmpty else {
            // Empty means the radio has nothing more for now.
            draining = false
            if readAgain {
                readAgain = false
                drain()
            }
            return
        }
        handle(session.receive(data))
        peripheral.readValue(for: characteristic)
    }
}

/// Alerts for EAMs that arrive over mesh while the app is in the background.
enum MeshAlerts {
    static func askPermission() async {
        let center = UNUserNotificationCenter.current()
        if await center.notificationSettings().authorizationStatus == .notDetermined {
            _ = try? await center.requestAuthorization(options: [.alert, .sound, .badge])
        }
    }

    @MainActor
    static func post(title: String, body: String) {
        guard UIApplication.shared.applicationState != .active else { return }
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: UUID().uuidString, content: content, trigger: nil))
    }
}
