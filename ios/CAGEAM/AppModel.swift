import Foundation
import Observation

enum AppTab: Hashable {
    case dashboard, send, inbox, sent, settings
}

enum NotificationState: Equatable {
    /// This build has no push set up (no Firebase configuration file).
    case unavailable
    /// The user has not been asked yet.
    case notAsked
    case allowed
    case denied
}

/// App state behind the screens: the internet channel, the EAM counter, and the status
/// line. Status wording follows the Android app's `AppViewModel`.
@MainActor
@Observable
final class AppModel {
    let net: NetChannel
    private(set) var status = "Ready"
    private(set) var busy = false
    /// The tab on screen. A tapped notification switches it to the inbox.
    var selectedTab = AppTab.dashboard
    /// Whether this phone can be alerted to new EAMs. Kept up to date by the push code.
    var notifications = NotificationState.unavailable
    /// The EAM being written. Kept here so it survives switching tabs.
    var form = EamForm()
    /// Saved as soon as it changes.
    var defaults = EamDefaults() {
        didSet { saveDefaults() }
    }

    @ObservationIgnored private let storage: UserDefaults
    @ObservationIgnored private let store: MessageStore

    private static let nextEamNumberKey = "eam.next_number"
    private static let defaultCallsignKey = "defaults.callsign"
    private static let defaultLocationKey = "defaults.location"
    private static let defaultCommsMethodKey = "defaults.comms_method"
    private static let defaultGpsFormatKey = "defaults.gps_format"
    private static let noConnection = "no connection to the server"

    init(net: NetChannel, defaults: UserDefaults, store: MessageStore) {
        self.net = net
        self.storage = defaults
        self.store = store
        self.defaults = EamDefaults(
            callsign: defaults.string(forKey: Self.defaultCallsignKey) ?? "",
            location: defaults.string(forKey: Self.defaultLocationKey) ?? "",
            commsMethod: defaults.string(forKey: Self.defaultCommsMethodKey) ?? "",
            gpsFormat: defaults.string(forKey: Self.defaultGpsFormatKey).flatMap(GpsFormat.init) ?? .decimalDegrees
        )
        // Each session starts with the default callsign and comms method filled in.
        form.callsign = self.defaults.callsign
        if !self.defaults.commsMethod.isEmpty {
            form.commsMethods = [CommsEntry(type: .other, detail: self.defaults.commsMethod)]
        }
    }

    private func saveDefaults() {
        storage.set(defaults.callsign, forKey: Self.defaultCallsignKey)
        storage.set(defaults.location, forKey: Self.defaultLocationKey)
        storage.set(defaults.commsMethod, forKey: Self.defaultCommsMethodKey)
        storage.set(defaults.gpsFormat.rawValue, forKey: Self.defaultGpsFormatKey)
    }

    // MARK: - Form

    /// Copies the non-blank defaults into the form.
    func applyDefaults() {
        func isBlank(_ text: String) -> Bool { text.allSatisfy(\.isWhitespace) }
        if !isBlank(defaults.callsign) { form.callsign = defaults.callsign }
        if !isBlank(defaults.location) { form.location = defaults.location }
        if !isBlank(defaults.commsMethod) {
            form.commsMethods = [CommsEntry(type: .other, detail: defaults.commsMethod)]
        }
        status = "Defaults applied."
    }

    func clearForm() {
        form = EamForm()
        form.callsign = defaults.callsign
        status = "EAM form cleared."
    }

    /// Sends the EAM in the form. The form is left as it is, ready for the next update.
    @discardableResult
    func sendForm() async -> Bool {
        await sendEam(form.body)
    }

    private func reason(_ error: Error) -> String {
        (error as? ApiError)?.message ?? Self.noConnection
    }

    /// Per-device EAM counter, starting at 1. One number is used per send.
    private func reserveEamNumber() -> Int64 {
        let next = max((storage.object(forKey: Self.nextEamNumberKey) as? NSNumber)?.int64Value ?? 1, 1)
        storage.set(NSNumber(value: next + 1), forKey: Self.nextEamNumberKey)
        return next
    }

    // MARK: - Membership

    func join(inviteCode: String, name: String) async {
        let code = inviteCode.trimmingCharacters(in: .whitespacesAndNewlines)
        var displayName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        if displayName.isEmpty {
            displayName = defaults.callsign.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        guard !code.isEmpty else { status = "Enter an invite code."; return }
        guard !displayName.isEmpty || net.registered else {
            status = "Enter a name or set a default callsign first."
            return
        }
        busy = true
        status = "Joining internet group..."
        do {
            let groupName = try await net.join(inviteCode: code, name: displayName)
            status = "Joined internet group \"\(groupName)\"."
        } catch let error as ApiError {
            status = error.code == 403 ? "Invite code not recognised." : "Join failed: \(error.message)"
        } catch {
            status = "Join failed: \(Self.noConnection)."
        }
        busy = false
    }

    func leave(_ group: NetChannel.Group) async {
        busy = true
        do {
            try await net.leave(groupId: group.id)
            status = "Left internet group."
        } catch {
            status = "Could not leave group: \(reason(error))"
        }
        busy = false
    }

    /// A group's invite, ready to show as a QR code.
    struct Invite: Identifiable, Equatable {
        let groupName: String
        let code: String
        var id: String { code }
    }

    /// Loads a group's invite code from the server. Reports a failure on the status line.
    func invite(for group: NetChannel.Group) async -> Invite? {
        busy = true
        defer { busy = false }
        do {
            return Invite(groupName: group.name, code: try await net.inviteCode(groupId: group.id))
        } catch {
            status = "Could not load the invite: \(reason(error))"
            return nil
        }
    }

    /// Handles the text of a scanned QR code. Returns the invite code if it is an invite.
    func inviteScanned(_ text: String) -> String? {
        guard let code = InviteQr.parse(text) else {
            status = "That QR code is not a CAG-EAM invite."
            return nil
        }
        status = "Invite scanned. Tap Join Group."
        return code
    }

    func report(_ message: String) {
        status = message
    }

    // MARK: - Receive

    /// Sync asked for by the user; reports the outcome on the status line.
    func syncNow() async {
        do {
            let count = try await net.sync().count
            status = count > 0 ? "Received \(count) new EAM(s) from the server." : "Internet inbox is up to date."
        } catch {
            status = "Sync failed: \(reason(error))"
        }
    }

    /// Run when the app opens: catch up on anything missed while it was closed, and
    /// repair a push token the server does not have.
    func syncOnOpen() async {
        try? await net.updatePushToken()
        if let count = try? await net.sync().count, count > 0 {
            status = "Received \(count) new EAM(s) from the server."
        }
    }

    /// Called with the data of a push that arrived while the app is open, or was tapped.
    func handlePush(_ data: [String: String]) async {
        let count = await net.handlePush(data).count
        if count > 0 {
            status = "Received \(count) new EAM(s) from the server."
        }
    }

    // MARK: - Send

    /// Numbers the EAM, posts it to the active group, and logs it in the Sent list.
    /// Returns true if the server accepted it.
    @discardableResult
    func sendEam(_ body: String) async -> Bool {
        guard let group = net.activeGroup else {
            status = "Join an internet group before sending."
            return false
        }
        // Leading blank space and trailing line breaks are dropped. Trailing spaces stay:
        // an empty last field ends in "9. Comms Method: ", exactly as Android sends it.
        var text = String(body.drop(while: \.isWhitespace))
        while text.last?.isNewline == true { text.removeLast() }
        guard text.hasPrefix(EamText.marker) else {
            status = "An EAM must start with \(EamText.marker)."
            return false
        }
        busy = true
        defer { busy = false }
        let eamNumber = reserveEamNumber()
        let numberedBody = EamText.numbered(text, number: eamNumber)
        status = "Sending via Internet..."
        do {
            let result = try await net.send(groupId: group.id, body: numberedBody, eamNumber: eamNumber)
            store.logNetSend(eamNumber: eamNumber, body: numberedBody, groupName: group.name, sent: true, error: nil)
            status = "Internet: sent to \(result.recipients) member(s) of \(group.name)"
                + (result.pushFailed > 0 ? " (\(result.pushFailed) not notified)." : ".")
            return true
        } catch {
            let why = reason(error)
            store.logNetSend(eamNumber: eamNumber, body: numberedBody, groupName: group.name, sent: false, error: why)
            status = "Internet send failed: \(why)"
            return false
        }
    }
}
