import Foundation
import Security

/// Holds the device token the server returns once at registration.
protocol TokenStore: AnyObject {
    func get() -> String?
    func set(_ token: String) throws
    func clear()
}

struct TokenStoreError: Error {
    let status: OSStatus
}

/// Keeps the token in the Keychain. It survives deleting and reinstalling the app,
/// so a reinstalled app is still the same device to the server.
final class KeychainTokenStore: TokenStore {
    private let service: String
    private let account = "device-token"

    init(service: String = "com.cag.emergencyactionmessenger.net") {
        self.service = service
    }

    private var baseQuery: [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
    }

    func get() -> String? {
        var query = baseQuery
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess,
              let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func set(_ token: String) throws {
        SecItemDelete(baseQuery as CFDictionary)
        var query = baseQuery
        query[kSecValueData as String] = Data(token.utf8)
        // Readable while the phone is locked (after its first unlock), which the push
        // handling in a later stage needs, and never copied to another device.
        query[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        let status = SecItemAdd(query as CFDictionary, nil)
        guard status == errSecSuccess else { throw TokenStoreError(status: status) }
    }

    func clear() {
        SecItemDelete(baseQuery as CFDictionary)
    }
}

/// For tests.
final class InMemoryTokenStore: TokenStore {
    private var token: String?

    init(token: String? = nil) {
        self.token = token
    }

    func get() -> String? { token }
    func set(_ token: String) throws { self.token = token }
    func clear() { token = nil }
}
