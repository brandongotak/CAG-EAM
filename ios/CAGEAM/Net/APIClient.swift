import Foundation

/// An error reported by the server: an HTTP status and the server's message.
struct ApiError: Error, LocalizedError, Equatable {
    let code: Int
    let message: String

    var errorDescription: String? { message }
}

/// JSON over HTTPS to the CAG-EAM server. The API is described in the server repo's README.
struct APIClient: Sendable {
    let baseURL: URL
    var session: URLSession = .shared

    func request<Response: Decodable & Sendable>(
        _ method: String,
        _ path: String,
        token: String?,
        body: (any Encodable & Sendable)? = nil
    ) async throws -> Response {
        guard let url = URL(string: baseURL.absoluteString + path) else {
            throw ApiError(code: 0, message: "Bad server address.")
        }
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.timeoutInterval = 10
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let token {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        if let body {
            request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            request.httpBody = try JSONEncoder().encode(body)
        }

        let (data, response) = try await session.data(for: request)
        let code = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard (200...299).contains(code) else {
            let message = (try? JSONDecoder().decode(ErrorBody.self, from: data))?.error
            throw ApiError(code: code, message: message ?? "Server error \(code)")
        }
        do {
            return try JSONDecoder().decode(Response.self, from: data)
        } catch {
            throw ApiError(code: code, message: "Unexpected reply from the server.")
        }
    }

    private struct ErrorBody: Decodable {
        let error: String
    }
}

// MARK: - Request and response bodies

enum API {
    struct Group: Decodable, Sendable {
        let groupId: Int64
        let name: String
    }

    struct RegisterRequest: Encodable, Sendable {
        let inviteCode: String
        let name: String
        let platform: String
        let pushToken: String
    }

    struct RegisterResponse: Decodable, Sendable {
        let deviceId: Int64
        let token: String
        let group: Group
    }

    struct JoinRequest: Encodable, Sendable {
        let inviteCode: String
    }

    struct JoinResponse: Decodable, Sendable {
        let group: Group
    }

    struct GroupsResponse: Decodable, Sendable {
        let deviceId: Int64
        let name: String
        let groups: [Group]
    }

    struct InviteResponse: Decodable, Sendable {
        let inviteCode: String
    }

    struct DeviceUpdate: Encodable, Sendable {
        let pushToken: String
    }

    struct SendRequest: Encodable, Sendable {
        let body: String
        let eamNumber: Int64
    }

    struct SendResponse: Decodable, Sendable {
        struct Push: Decodable, Sendable {
            let sent: Int?
            let failed: Int?
        }
        let recipients: Int?
        let push: Push?
    }

    struct Message: Decodable, Sendable {
        let messageId: Int64
        let senderId: Int64
        let senderName: String?
        let eamNumber: Int64?
        let body: String
        let createdAt: Int64?
    }

    struct MessagesResponse: Decodable, Sendable {
        let messages: [Message]
    }

    struct ReceiptRequest: Encodable, Sendable {
        let status: String
    }

    /// For replies whose content is not needed, such as `{ "ok": true }`.
    struct Ignored: Decodable, Sendable {}
}
