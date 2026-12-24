import SwiftUI

/// EAM defaults, and joining, switching between and leaving internet groups.
struct SettingsView: View {
    @Environment(AppModel.self) private var model
    @Environment(MeshRadio.self) private var radio
    @State private var name = ""
    @State private var inviteCode = ""
    @State private var leaving: NetChannel.Group?
    @State private var invite: AppModel.Invite?
    @State private var scanning = false
    @FocusState private var typing: Bool

    /// iPhones text Android phones over RCS or MMS, which Android hands only to its messaging app.
    private static let androidCapture = "To save your texts to the CAG-EAM inbox automatically, an Android phone needs RCS & MMS Capture turned on in its CAG-EAM Settings. Otherwise its user pastes them in."

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            Form {
                Section {
                    TextField("Default callsign", text: $model.defaults.callsign)
                        .textInputAutocapitalization(.characters)
                        .accessibilityIdentifier("defaultCallsign")
                    TextField("Default location: coords, MGRS, or address", text: $model.defaults.location)
                    TextField("Default comms method, e.g. FRS ch 3", text: $model.defaults.commsMethod)
                    Picker("GPS Format", selection: $model.defaults.gpsFormat) {
                        ForEach(GpsFormat.allCases) { Text($0.rawValue).tag($0) }
                    }
                } header: {
                    Text("EAM Defaults")
                } footer: {
                    Text("The callsign and comms method pre-fill the Send form each session. Use Defaults on the Send tab applies all three. GPS Format sets how the Send tab shows your position.")
                }
                .autocorrectionDisabled()
                .focused($typing)

                Section("Internet Channel") {
                    Text(model.net.registered
                         ? "Joined as \"\(model.net.deviceName)\". EAMs sent to a group reach every member's phone."
                         : "Join a group with an invite code to send and receive EAMs over cell data or Wi-Fi.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }

                if !model.net.groups.isEmpty {
                    Section {
                        ForEach(model.net.groups) { group in
                            HStack {
                                Button {
                                    model.net.setActiveGroup(group.id)
                                } label: {
                                    HStack {
                                        Image(systemName: model.net.activeGroup?.id == group.id ? "checkmark.circle.fill" : "circle")
                                            .accessibilityLabel(model.net.activeGroup?.id == group.id ? "Selected" : "Not selected")
                                        Text(group.name).foregroundStyle(.primary)
                                        Spacer()
                                    }
                                    .contentShape(Rectangle())
                                }
                                Button("Invite QR", systemImage: "qrcode") {
                                    Task { invite = await model.invite(for: group) }
                                }
                                .disabled(model.busy)
                            }
                            .buttonStyle(.borderless)
                            .swipeActions {
                                Button("Leave", role: .destructive) { leaving = group }
                            }
                        }
                    } header: {
                        Text("Groups")
                    } footer: {
                        Text(model.net.groups.count > 1
                             ? "Send posts to the selected group. Invite QR shows a code another device can scan to join. Swipe a group to leave it."
                             : "Invite QR shows a code another device can scan to join. Swipe the group to leave it.")
                    }
                }

                Section(model.net.registered ? "Join another group" : "Join a group") {
                    if !model.net.registered {
                        TextField("Your name (default callsign if blank)", text: $name)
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
                    Button("Scan Invite QR", systemImage: "qrcode.viewfinder") {
                        typing = false
                        Task {
                            if let problem = await InviteScanner.problem() {
                                model.report(problem)
                            } else {
                                scanning = true
                            }
                        }
                    }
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
                    Section("Notifications") {
                        switch model.notifications {
                        case .allowed:
                            Label("On. New EAMs alert this device.", systemImage: "bell.badge")
                        case .denied:
                            Label("Off. New EAMs arrive only when you open the app.", systemImage: "bell.slash")
                            Button("Open iOS Settings") {
                                if let url = URL(string: UIApplication.openNotificationSettingsURLString) {
                                    UIApplication.shared.open(url)
                                }
                            }
                        case .notAsked:
                            Button("Turn On Notifications") { Task { await PushManager.shared.askPermission() } }
                        case .unavailable:
                            Label("Not set up in this build. New EAMs arrive when you open the app.", systemImage: "bell.slash")
                        }
                    }
                }

                Section {
                    NavigationLink("Groups & Contacts") { ContactsView() }
                    Toggle("Text a group as one group message", isOn: $model.smsOneGroupMessage)
                } header: {
                    Text("SMS")
                } footer: {
                    Text(model.smsOneGroupMessage
                         ? "One Messages sheet addressed to everyone, sent as a group message. \(Self.androidCapture)"
                         : "One Messages sheet per person. Cancelling a sheet stops the rest. \(Self.androidCapture)")
                }

                Section {
                    switch radio.state {
                    case .idle:
                        Button("Find Radios", systemImage: "antenna.radiowaves.left.and.right") { radio.scan() }
                    case .unavailable(let reason):
                        Label(reason, systemImage: "exclamationmark.triangle")
                            .accessibilityIdentifier("meshUnavailable")
                        Button("Find Radios", systemImage: "antenna.radiowaves.left.and.right") { radio.scan() }
                    case .scanning:
                        HStack {
                            ProgressView()
                            Text("Searching for radios…").foregroundStyle(.secondary)
                            Spacer()
                            Button("Stop") { radio.stopScan() }
                        }
                        ForEach(radio.found) { found in
                            Button(found.name) { radio.connect(found.id) }
                        }
                    case .connecting(let name):
                        Label("Waiting for \(name) to come into range…", systemImage: "antenna.radiowaves.left.and.right.slash")
                        Button("Forget Radio", role: .destructive) { radio.forget() }
                    case .configuring(let name):
                        Label("Connected to \(name). Reading its settings…", systemImage: "antenna.radiowaves.left.and.right")
                        Button("Forget Radio", role: .destructive) { radio.forget() }
                    case .ready(let name):
                        Label("Connected to \(name).", systemImage: "antenna.radiowaves.left.and.right")
                        Button("Forget Radio", role: .destructive) { radio.forget() }
                    }
                    if let error = radio.lastError {
                        Text(error).font(.footnote).foregroundStyle(.red)
                    }
                    Picker("Channel Index", selection: $model.meshChannel) {
                        ForEach(0..<8, id: \.self) { Text("\($0)").tag($0) }
                    }
                } header: {
                    Text("Meshtastic Radio")
                } footer: {
                    Text("CAG-EAM talks to the radio directly over Bluetooth. Only one app can use a radio at a time, so disconnect the Meshtastic app from it first. The first connection asks for the radio's pairing PIN. EAMs are broadcast to every node on the chosen channel, in a compact form the Android app also reads.")
                }
                .buttonStyle(.borderless)

                Section {
                } footer: {
                    Text(AppConfig.versionText)
                        .frame(maxWidth: .infinity)
                        .textSelection(.enabled)
                        .accessibilityIdentifier("version")
                }
            }
            .scrollDismissesKeyboard(.interactively)
            .statusBar()
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.inline)
            .sheet(item: $invite) { InviteQrSheet(invite: $0) }
            .sheet(isPresented: $scanning) {
                InviteScannerSheet { text in
                    scanning = false
                    if let text {
                        if let code = model.inviteScanned(text) { inviteCode = code }
                    } else {
                        model.report("No QR code scanned.")
                    }
                }
            }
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
