import Foundation
import Testing

/// docs/eam-test-vectors.json: example EAMs with the values the Android app produces for them.
struct TestVector {
    let name: String
    let raw: [String: Any]

    func text(_ key: String) throws -> String {
        try #require(raw[key] as? String, "\(name).\(key)")
    }

    /// A `parsed` or `parsedFromDecoded` entry; nil when the text is not an EAM.
    func parsed(_ key: String) -> [String: Any]? {
        raw[key] as? [String: Any]
    }

    static func loadAll() throws -> [TestVector] {
        let file = URL(fileURLWithPath: #filePath)   // ios/CAGEAMTests/TestVectors.swift
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("docs/eam-test-vectors.json")
        let root = try #require(try JSONSerialization.jsonObject(with: Data(contentsOf: file)) as? [String: Any])
        let vectors = try #require(root["vectors"] as? [[String: Any]])
        return vectors.map { TestVector(name: $0["name"] as? String ?? "?", raw: $0) }
    }

    static func named(_ name: String) throws -> TestVector {
        try #require(try loadAll().first { $0.name == name }, "no vector named \(name)")
    }
}
