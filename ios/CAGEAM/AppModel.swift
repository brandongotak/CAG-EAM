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
    /// Whether Send posts to the active internet group. On unless the user turns it off.
    var sendViaInternet = true
    /// How a group is texted: one Messages sheet per person, or one group message.
    var smsOneGroupMessage: Bool {
        didSet { storage.set(smsOneGroupMessage, forKey: Self.smsOneGroupMessageKey) }
    }
    /// Whether Send also broadcasts over the Meshtastic radio. Off until the user turns it on.
    var sendViaMesh = false
    /// The Meshtastic channel EAMs are broadcast on, 0 to 7.
    var meshChannel: Int {
        didSet { storage.set(meshChannel, forKey: Self.meshChannelKey) }
    }
    /// The Meshtastic radio. Nil where the app has none, as in unit tests.
    @ObservationIgnored var mesh: MeshLink?
    /// Opens the Messages sheet. Nil where the app has none, as in unit tests.
    @ObservationIgnored var smsSender: SmsSender?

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
    private static let smsOneGroupMessageKey = "sms.one_group_message"
    private static let meshChannelKey = "mesh.channel_index"
    private static let noConnection = "no connection to the server"

    init(net: NetChannel, defaults: UserDefaults, store: MessageStore) {
        self.net = net
        self.storage = defaults
        self.store = store
        self.smsOneGroupMessage = defaults.bool(forKey: Self.smsOneGroupMessageKey)
        self.meshChannel = min(max(defaults.integer(forKey: Self.meshChannelKey), 0), 7)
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
    func sendForm(sms: SmsTarget? = nil) async -> Bool {
        await sendEam(form.body, sms: sms)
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

    // MARK: - Mesh

    /// Takes a text message the radio received. A compact EAM is expanded to the verbose
    /// text first; anything that is not an EAM is ignored. Returns the stored text, or nil.
    @discardableResult
    func handleMeshText(_ incoming: MeshSession.IncomingText) -> String? {
        let body = EamCompactCodec.expand(incoming.text)
        guard store.recordIncomingMesh(senderId: incoming.senderId, senderName: incoming.senderName, body: body) else {
            return nil
        }
        status = "Received an EAM over mesh from \(incoming.senderName ?? incoming.senderId)."
        return body
    }

    // MARK: - Paste-in

    /// Stores an EAM that arrived some other way, such as a text message, in the inbox.
    @discardableResult
    func pasteInEam(_ text: String) -> Bool {
        let saved = store.pasteInEam(text)
        status = saved ? "Pasted EAM saved to Received." : "Text must start with CAG-EAM to save."
        return saved
    }

    // MARK: - Send

    /// Who an EAM is texted to, as chosen on the Send tab.
    enum SmsTarget: Equatable, Sendable {
        case group(name: String, members: [SmsRecipient])
        case individual(SmsRecipient)
        case number(String)

        fileprivate var recipients: [SmsRecipient] {
            switch self {
            case .group(_, let members): members
            case .individual(let recipient): [recipient]
            case .number(let number):
                [SmsRecipient(name: number, number: number)]
            }
        }
    }

    /// Numbers the EAM and sends it on every channel that is ready: the active internet
    /// group, then the Meshtastic radio, then SMS to the chosen target. One number covers all channels. Every send
    /// is logged in the Sent list. Returns true if any channel sent it.
    @discardableResult
    func sendEam(_ body: String, sms: SmsTarget? = nil) async -> Bool {
        let group = sendViaInternet ? net.activeGroup : nil
        let radio = sendViaMesh && mesh?.isReady == true ? mesh : nil
        guard group != nil || sms != nil || radio != nil else {
            if sendViaMesh {
                status = "Meshtastic radio not connected and no other way to send selected."
            } else {
                status = net.activeGroup == nil
                    ? "Join an internet group or choose who to text before sending."
                    : "Select a send target before sending."
            }
            return false
        }
        var smsTarget = sms
        if case .number(let number) = sms {
            let trimmed = number.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { status = "Enter a phone number first."; return false }
            smsTarget = .number(trimmed)
        }
        // Leading blank space and trailing line breaks are dropped. Trailing spaces stay:
        // an empty last field ends in "9. Comms Method: ", exactly as Android sends it.
        var text = String(body.drop(while: \.isWhitespace))
        while text.last?.isNewline == true { text.removeLast() }
        guard text.hasPrefix(EamText.marker) else {
            status = "An EAM must start with \(EamText.marker)."
            return false
        }
        var results: [String] = []
        if sendViaMesh && radio == nil { results.append("Mesh skipped: radio not connected.") }
        if let target = smsTarget {
            if target.recipients.isEmpty {
                guard group != nil || radio != nil else { status = "Selected group is empty."; return false }
                results.append("SMS skipped: selected group is empty.")
                smsTarget = nil
            } else if smsSender?.canSend != true {
                guard group != nil || radio != nil else {
                    status = "This device cannot send text messages."
                    return false
                }
                results.append("SMS skipped: this device cannot send text messages.")
                smsTarget = nil
            }
        }

        busy = true
        defer { busy = false }
        let eamNumber = reserveEamNumber()
        let numberedBody = EamText.numbered(text, number: eamNumber)
        var anySent = false

        // Internet first: it needs nothing more from the user.
        if let group {
            status = "Sending via Internet..."
            do {
                let result = try await net.send(groupId: group.id, body: numberedBody, eamNumber: eamNumber)
                store.logNetSend(eamNumber: eamNumber, body: numberedBody, groupName: group.name, sent: true, error: nil)
                results.append("Internet: sent to \(result.recipients) member(s) of \(group.name)"
                    + (result.pushFailed > 0 ? " (\(result.pushFailed) not notified)." : "."))
                anySent = true
            } catch {
                let why = reason(error)
                store.logNetSend(eamNumber: eamNumber, body: numberedBody, groupName: group.name, sent: false, error: why)
                results.append("Internet send failed: \(why)")
            }
        }

        // Mesh: the compact form, broadcast to every node on the channel.
        if let radio {
            status = (results + ["Sending via Mesh..."]).joined(separator: "\n")
            let payload = EamCompactCodec.meshPayload(EamCompactCodec.encode(numberedBody))
            do {
                try await radio.broadcast(text: payload.text, channel: meshChannel)
                store.logMeshBroadcast(eamNumber: eamNumber, body: numberedBody, channelIndex: meshChannel, sent: true, error: nil)
                results.append(payload.cutFrom.map {
                    "EAM sent via Mesh (EAM truncated: \($0)b → \(payload.text.utf8.count)b for LoRa MTU)"
                } ?? "EAM sent via Mesh.")
                anySent = true
            } catch {
                let why = (error as? MeshError)?.message ?? error.localizedDescription
                store.logMeshBroadcast(eamNumber: eamNumber, body: numberedBody, channelIndex: meshChannel, sent: false, error: why)
                results.append("Mesh send failed: \(why)")
            }
        }

        if let target = smsTarget, let sender = smsSender {
            status = (results + ["Sending via SMS..."]).joined(separator: "\n")
            let summary = await sendSms(numberedBody, eamNumber: eamNumber, to: target, with: sender)
            results.append(summary.message)
            if summary.sent > 0 { anySent = true }
        }

        // Show every channel's outcome, not just the last one to finish.
        status = results.joined(separator: "\n")
        return anySent
    }

    /// Opens the Messages sheet for each recipient in turn, or once for the whole group,
    /// and logs what the user did with each.
    private func sendSms(_ body: String, eamNumber: Int64, to target: SmsTarget,
                         with sender: SmsSender) async -> (sent: Int, message: String) {
        let recipients = target.recipients
        var outcomes: [SmsOutcome] = []
        if recipients.count > 1 && smsOneGroupMessage {
            let outcome = await sender.send(body: body, to: recipients.map(\.number))
            outcomes = Array(repeating: outcome, count: recipients.count)
        } else {
            for recipient in recipients {
                let outcome = await sender.send(body: body, to: [recipient.number])
                outcomes.append(outcome)
                // Cancelling one sheet stops the rest, so a long list can be abandoned.
                if outcome == .cancelled {
                    outcomes += Array(repeating: .cancelled, count: recipients.count - outcomes.count)
                    break
                }
            }
        }
        for (recipient, outcome) in zip(recipients, outcomes) {
            store.logSmsSend(
                eamNumber: eamNumber, body: body, recipient: recipient, sent: outcome == .sent,
                error: outcome == .sent ? nil : (outcome == .cancelled ? "Cancelled" : "Messages could not send it")
            )
        }
        let sent = outcomes.count { $0 == .sent }
        let cancelled = outcomes.count { $0 == .cancelled }
        let failed = outcomes.count - sent - cancelled
        if case .group = target {
            var message = "EAM #\(eamNumber) sent: \(sent) succeeded, \(failed) failed"
            if cancelled > 0 { message += ", \(cancelled) cancelled" }
            return (sent, message + ".")
        }
        let outcome = switch outcomes[0] {
        case .sent: "sent."
        case .cancelled: "cancelled."
        case .failed: "FAILED."
        }
        return (sent, "EAM #\(eamNumber) to \(recipients[0].name): \(outcome)")
    }
}
