import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        TabView {
            SendView()
                .tabItem { Label("Send", systemImage: "paperplane") }
            InboxView()
                .tabItem { Label("Inbox", systemImage: "tray.and.arrow.down") }
            SentView()
                .tabItem { Label("Sent", systemImage: "tray.and.arrow.up") }
            InternetView()
                .tabItem { Label("Internet", systemImage: "network") }
        }
        // There is no push yet, so sync whenever the app is opened or brought back.
        .onChange(of: scenePhase, initial: true) { _, phase in
            if phase == .active {
                Task { await model.syncOnOpen() }
            }
        }
    }
}

/// The one-line outcome of the last action, shown at the foot of a screen.
struct StatusLine: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        Text(model.status)
            .font(.footnote)
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityIdentifier("status")
    }
}
