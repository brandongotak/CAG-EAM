import Foundation
import Observation

/// Internet channel: app-to-app EAM delivery through the CAG-EAM server.
/// This is the iOS counterpart of `net/NetChannel.kt` in the Android app, which is the
/// reference for its behaviour. Push is not handled here yet (stage 3 of the build order).
@MainActor
@Observable
final class NetChannel {
    struct Group: Codable, Identifiable, Hashable, Sendable {
        let id: Int64
        let name: String
    }

    struct SendResult: Equatable {
        let recipients: Int
        let pushSent: Int
        let pushFailed: Int
    }

    struct Incoming: Equatable {
        let senderName: String
        let eamNumber: Int64?
        let groupName: String
    }

    private(set) var deviceId: Int64?
    private(set) var deviceName = ""
    private(set) var groups: [Group] = []
    private(set) var activeGroupId: Int64?

    var registered: Bool { deviceId != nil }

    /// The group that Send posts to.
    var activeGroup: Group? {
        groups.first { $0.id == activeGroupId } ?? groups.first
    }

    @ObservationIgnored private let api: APIClient
    @ObservationIgnored private let tokens: TokenStore
    @ObservationIgnored private let defaults: UserDefaults
    @ObservationIgnored private let store: MessageStore
    /// The most recent sync. Each new sync waits for it, so two never run at once.
    @ObservationIgnored private var lastSync: Task<Void, Never>?

    private enum Key {
        static let prefix = "net."
        static let deviceId = "net.device_id"
        static let deviceName = "net.device_name"
        static let groups = "net.groups"
        static let activeGroup = "net.active_group"
        static func lastId(_ groupId: Int64) -> String { "net.last_id_\(groupId)" }
    }

    init(api: APIClient, tokens: TokenStore, defaults: UserDefaults, store: MessageStore) {
        self.api = api
        self.tokens = tokens
        self.defaults = defaults
        self.store = store
        load()
    }

    // MARK: - Saved state

    private func load() {
        deviceId = (defaults.object(forKey: Key.deviceId) as? NSNumber)?.int64Value
        deviceName = defaults.string(forKey: Key.deviceName) ?? ""
        groups = defaults.data(forKey: Key.groups)
            .flatMap { try? JSONDecoder().decode([Group].self, from: $0) } ?? []
        activeGroupId = (defaults.object(forKey: Key.activeGroup) as? NSNumber)?.int64Value
    }

    private func saveGroups(_ newGroups: [Group]) {
        groups = newGroups
        defaults.set(try? JSONEncoder().encode(newGroups), forKey: Key.groups)
    }

    private func clearRegistration() {
        tokens.clear()
        for key in defaults.dictionaryRepresentation().keys where key.hasPrefix(Key.prefix) {
            defaults.removeObject(forKey: key)
        }
        load()
    }

    /// Authenticated request. A 401 means this device was removed, so the saved
    /// registration is dropped and the app returns to the not-joined state.
    private func authed<Response: Decodable & SendableMetatype>(
        _ method: String, _ path: String, body: (any Encodable & Sendable)? = nil
    ) async throws -> Response {
        guard let token = tokens.get() else {
            throw ApiError(code: 401, message: "Not joined to an internet group.")
        }
        do {
            return try await api.request(method, path, token: token, body: body)
        } catch let error as ApiError where error.code == 401 {
            clearRegistration()
            throw error
        }
    }

    /// The token lives in the Keychain and outlasts a reinstall, but the rest of the saved
    /// state does not. If only the token is left, ask the server who this device is.
    private func restoreIfNeeded() async throws {
        guard tokens.get() != nil, deviceId == nil else { return }
        let me: API.GroupsResponse = try await authed("GET", "/groups")
        deviceId = me.deviceId
        deviceName = me.name
        defaults.set(NSNumber(value: me.deviceId), forKey: Key.deviceId)
        defaults.set(me.name, forKey: Key.deviceName)
        saveGroups(me.groups.map { Group(id: $0.groupId, name: $0.name) })
    }

    // MARK: - Membership

    /// Joins a group by invite code, registering this device first if needed.
    /// Returns the group's name.
    func join(inviteCode: String, name: String) async throws -> String {
        let joined: API.Group
        if tokens.get() == nil {
            let response: API.RegisterResponse = try await api.request(
                "POST", "/register", token: nil,
                // No push token until push is built (stage 3); the server treats it as optional.
                body: API.RegisterRequest(inviteCode: inviteCode, name: name, platform: "ios", pushToken: "")
            )
            do {
                try tokens.set(response.token)
            } catch {
                throw ApiError(code: 0, message: "Could not save the device token on this phone.")
            }
            deviceId = response.deviceId
            deviceName = name
            defaults.set(NSNumber(value: response.deviceId), forKey: Key.deviceId)
            defaults.set(name, forKey: Key.deviceName)
            joined = response.group
        } else {
            try await restoreIfNeeded()
            let response: API.JoinResponse = try await authed(
                "POST", "/groups/join", body: API.JoinRequest(inviteCode: inviteCode)
            )
            joined = response.group
        }

        let group = Group(id: joined.groupId, name: joined.name)
        saveGroups(groups.filter { $0.id != group.id } + [group])
        if activeGroupId == nil {
            setActiveGroup(group.id)
        }
        _ = try? await sync()   // pull the group's recent EAMs
        return group.name
    }

    func leave(groupId: Int64) async throws {
        let _: API.Ignored = try await authed("DELETE", "/groups/\(groupId)/membership")
        saveGroups(groups.filter { $0.id != groupId })
        // The last-seen id is kept on purpose: the group's EAMs stay in the inbox, so
        // rejoining must not fetch them a second time.
        if activeGroupId == groupId {
            activeGroupId = nil
            defaults.removeObject(forKey: Key.activeGroup)
        }
    }

    func setActiveGroup(_ groupId: Int64) {
        activeGroupId = groupId
        defaults.set(NSNumber(value: groupId), forKey: Key.activeGroup)
    }

    // MARK: - Send

    func send(groupId: Int64, body: String, eamNumber: Int64) async throws -> SendResult {
        let response: API.SendResponse = try await authed(
            "POST", "/groups/\(groupId)/messages",
            body: API.SendRequest(body: body, eamNumber: eamNumber)
        )
        return SendResult(
            recipients: response.recipients ?? 0,
            pushSent: response.push?.sent ?? 0,
            pushFailed: response.push?.failed ?? 0
        )
    }

    // MARK: - Receive

    /// Fetches EAMs this device has not stored yet from every joined group and saves them
    /// to the inbox. Returns the newly stored messages. Calls made while a sync is running
    /// wait their turn, so the same message is never stored twice.
    @discardableResult
    func sync() async throws -> [Incoming] {
        let previous = lastSync
        let work = Task { () -> Result<[Incoming], Error> in
            await previous?.value
            do {
                return .success(try await self.performSync())
            } catch {
                return .failure(error)
            }
        }
        lastSync = Task { _ = await work.value }
        return try await work.value.get()
    }

    private func performSync() async throws -> [Incoming] {
        guard tokens.get() != nil else { return [] }
        try await restoreIfNeeded()
        var stored: [Incoming] = []
        for group in groups {
            while true {
                let since = (defaults.object(forKey: Key.lastId(group.id)) as? NSNumber)?.int64Value ?? 0
                let page: API.MessagesResponse = try await authed(
                    "GET", "/groups/\(group.id)/messages?since=\(since)"
                )
                if page.messages.isEmpty { break }
                var last = since
                for message in page.messages {
                    last = max(last, message.messageId)
                    if message.senderId == deviceId { continue }
                    let senderName = message.senderName ?? "Unknown"
                    let saved = store.recordIncomingNet(
                        senderId: message.senderId,
                        senderName: senderName,
                        body: message.body,
                        timestampMillis: message.createdAt ?? Int64(Date().timeIntervalSince1970 * 1000)
                    )
                    if saved {
                        stored.append(Incoming(
                            senderName: senderName, eamNumber: message.eamNumber, groupName: group.name
                        ))
                        // A failed receipt must not stop the sync; the EAM is already stored.
                        let _: API.Ignored? = try? await authed(
                            "POST", "/messages/\(message.messageId)/receipts",
                            body: API.ReceiptRequest(status: "delivered")
                        )
                    }
                }
                // A receipt can reveal that this device was removed. Stop without saving
                // progress, or the cleared registration would be left with a stray entry.
                guard tokens.get() != nil else {
                    throw ApiError(code: 401, message: "Not joined to an internet group.")
                }
                defaults.set(NSNumber(value: last), forKey: Key.lastId(group.id))
                if page.messages.count < 100 { break }
            }
        }
        return stored
    }
}
