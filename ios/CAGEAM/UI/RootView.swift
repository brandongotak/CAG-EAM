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
            SettingsView()
                .tabItem { Label("Settings", systemImage: "gearshape") }
        }
        // There is no push yet, so sync whenever the app is opened or brought back.
        .onChange(of: scenePhase, initial: true) { _, phase in
            if phase == .active {
                Task { await model.syncOnOpen() }
            }
        }
    }
}

/// The outcome of the last action, pinned above the tab bar so it is visible wherever
/// the screen is scrolled to.
private struct StatusBar: ViewModifier {
    @Environment(AppModel.self) private var model

    func body(content: Content) -> some View {
        content.safeAreaInset(edge: .bottom, spacing: 0) {
            Text(model.status)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal)
                .padding(.vertical, 6)
                .background(.bar)
                .accessibilityIdentifier("status")
        }
    }
}

extension View {
    func statusBar() -> some View {
        modifier(StatusBar())
    }
}
