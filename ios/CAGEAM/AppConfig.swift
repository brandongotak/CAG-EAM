import Foundation

enum AppConfig {
    /// The CAG-EAM server (Cloudflare Worker) used by the internet channel.
    static let productionServer = URL(string: "https://cag-eam-server.cag-eam-server.workers.dev")!

    /// Debug builds can point at another server (for example a local `wrangler dev`)
    /// by setting CAGEAM_SERVER_URL in the scheme's environment. Release builds ignore it.
    static var serverURL: URL {
        #if DEBUG
        if let text = ProcessInfo.processInfo.environment["CAGEAM_SERVER_URL"],
           let url = URL(string: text) {
            return url
        }
        #endif
        return productionServer
    }

    /// The version and build number, as TestFlight lists them: `CAG-EAM 0.1.1 (3)`.
    static var versionText: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "?"
        let build = info?["CFBundleVersion"] as? String ?? "?"
        return "CAG-EAM \(version) (\(build))"
    }
}
