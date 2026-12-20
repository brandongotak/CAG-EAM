import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        @Bindable var model = model
        TabView(selection: $model.selectedTab) {
            DashboardView()
                .tabItem { Label("Dashboard", systemImage: "gauge.with.dots.needle.50percent") }
                .tag(AppTab.dashboard)
            SendView()
                .tabItem { Label("Send", systemImage: "paperplane") }
                .tag(AppTab.send)
            InboxView()
                .tabItem { Label("Inbox", systemImage: "tray.and.arrow.down") }
                .tag(AppTab.inbox)
            SentView()
                .tabItem { Label("Sent", systemImage: "tray.and.arrow.up") }
                .tag(AppTab.sent)
            SettingsView()
                .tabItem { Label("Settings", systemImage: "gearshape") }
                .tag(AppTab.settings)
        }
        // Sync whenever the app is opened or brought back. A push only wakes the app
        // while it is on screen, so this is what fills the inbox after a notification.
        .onChange(of: scenePhase, initial: true) { _, phase in
            if phase == .active {
                Task {
                    await PushManager.shared.refreshPermission()
                    await model.syncOnOpen()
                }
            }
        }
        // Ask to send notifications once the phone belongs to a group, not before.
        .onChange(of: model.net.registered, initial: true) { _, registered in
            if registered {
                Task { await PushManager.shared.askPermission() }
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
