import Foundation
import Observation

/// App state behind the screens: the internet channel, the EAM counter, and the status
/// line. Status wording follows the Android app's `AppViewModel`.
@MainActor
@Observable
final class AppModel {
    let net: NetChannel
    private(set) var status = "Ready"
    private(set) var busy = false

    @ObservationIgnored private let defaults: UserDefaults
    @ObservationIgnored private let store: MessageStore

    private static let nextEamNumberKey = "eam.next_number"
    private static let noConnection = "no connection to the server"

    init(net: NetChannel, defaults: UserDefaults, store: MessageStore) {
        self.net = net
        self.defaults = defaults
        self.store = store
    }

    private func reason(_ error: Error) -> String {
        (error as? ApiError)?.message ?? Self.noConnection
    }

    /// Per-device EAM counter, starting at 1. One number is used per send.
    private func reserveEamNumber() -> Int64 {
        let next = max((defaults.object(forKey: Self.nextEamNumberKey) as? NSNumber)?.int64Value ?? 1, 1)
        defaults.set(NSNumber(value: next + 1), forKey: Self.nextEamNumberKey)
        return next
    }

    // MARK: - Membership

    func join(inviteCode: String, name: String) async {
        let code = inviteCode.trimmingCharacters(in: .whitespacesAndNewlines)
        let displayName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !code.isEmpty else { status = "Enter an invite code."; return }
        guard !displayName.isEmpty || net.registered else { status = "Enter a name first."; return }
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

    /// Sync run when the app opens, to catch anything missed while it was closed.
    func syncOnOpen() async {
        if let count = try? await net.sync().count, count > 0 {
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
