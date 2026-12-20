import SwiftUI

/// Join, switch between and leave internet groups.
struct InternetView: View {
    @Environment(AppModel.self) private var model
    @State private var name = ""
    @State private var inviteCode = ""
    @State private var leaving: NetChannel.Group?
    @FocusState private var typing: Bool

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text(model.net.registered
                         ? "Joined as \"\(model.net.deviceName)\". EAMs sent to a group reach every member's phone."
                         : "Join a group with an invite code to send and receive EAMs over cell data or Wi-Fi.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }

                if !model.net.groups.isEmpty {
                    Section {
                        ForEach(model.net.groups) { group in
                            Button {
                                model.net.setActiveGroup(group.id)
                            } label: {
                                HStack {
                                    Text(group.name).foregroundStyle(.primary)
                                    Spacer()
                                    if model.net.activeGroup?.id == group.id {
                                        Image(systemName: "checkmark").accessibilityLabel("Selected")
                                    }
                                }
                            }
                            .swipeActions {
                                Button("Leave", role: .destructive) { leaving = group }
                            }
                        }
                    } header: {
                        Text("Groups")
                    } footer: {
                        Text(model.net.groups.count > 1
                             ? "Send posts to the selected group. Swipe a group to leave it."
                             : "Swipe the group to leave it.")
                    }
                }

                Section(model.net.registered ? "Join another group" : "Join a group") {
                    if !model.net.registered {
                        TextField("Your name or callsign", text: $name)
                            .autocorrectionDisabled()
                            .focused($typing)
                            .accessibilityIdentifier("name")
                    }
                    TextField("Invite code", text: $inviteCode)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.characters)
                        .font(.system(.body, design: .monospaced))
                        .focused($typing)
                        .onChange(of: inviteCode) { _, value in
                            if value != value.uppercased() { inviteCode = value.uppercased() }
                        }
                        .accessibilityIdentifier("inviteCode")
                    Button("Join Group") {
                        let code = inviteCode
                        inviteCode = ""
                        typing = false   // put the keyboard away so the result is visible
                        Task { await model.join(inviteCode: code, name: name) }
                    }
                    .disabled(inviteCode.trimmingCharacters(in: .whitespaces).isEmpty || model.busy)
                }

                if model.net.registered {
                    Section {
                        Button("Sync Now") { Task { await model.syncNow() } }
                    }
                }

                Section {
                    StatusLine()
                }
            }
            .scrollDismissesKeyboard(.interactively)
            .navigationTitle("Internet Channel")
            .navigationBarTitleDisplayMode(.inline)
            .confirmationDialog(
                "Leave \"\(leaving?.name ?? "")\"?",
                isPresented: Binding(get: { leaving != nil }, set: { if !$0 { leaving = nil } }),
                titleVisibility: .visible,
                presenting: leaving
            ) { group in
                Button("Leave Group", role: .destructive) {
                    Task { await model.leave(group) }
                }
            } message: { _ in
                Text("You will stop receiving its EAMs and need an invite code to rejoin.")
            }
        }
    }
}
