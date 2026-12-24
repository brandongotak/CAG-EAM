import SwiftData
import SwiftUI
import UIKit

/// The 9-line EAM builder. Follows the Android app's Send EAM screen.
struct SendView: View {
    @Environment(AppModel.self) private var model
    @Environment(LocationProvider.self) private var location
    @Environment(Speaker.self) private var speaker
    @Environment(MeshRadio.self) private var radio
    @Query(sort: [SortDescriptor(\ContactGroup.name, comparator: .localizedStandard)])
    private var smsGroups: [ContactGroup]
    @Query(sort: [SortDescriptor(\Contact.displayName, comparator: .localizedStandard)])
    private var smsContacts: [Contact]
    @State private var smsMode = SmsMode.off
    @State private var smsGroup: PersistentIdentifier?
    @State private var smsContact: PersistentIdentifier?
    @State private var smsNumber = ""
    @State private var phonePicker = PhoneNumberPicker()
    @Environment(\.modelContext) private var context
    @State private var addingComms = false
    @State private var fillingLocation = false
    @State private var showingCompass = false
    @State private var showingMap = false
    @FocusState private var typing: Bool

    var body: some View {
        @Bindable var model = model
        NavigationStack {
            Form {
                Section {
                    sendButton
                } footer: {
                    Text(destination).accessibilityIdentifier("destination")
                }

                Section {
                    Toggle(isOn: $model.sendViaInternet) {
                        Text("Send via Internet")
                        Text(model.net.activeGroup.map { "Group: \($0.name)" }
                             ?? "Not joined. Add an invite code on the Settings tab.")
                    }
                    .disabled(model.net.activeGroup == nil)
                    Toggle(isOn: $model.sendViaMesh) {
                        Text("Send via Meshtastic")
                        Text(meshCaption)
                    }
                    .disabled(!radio.isReady && !model.sendViaMesh)
                    Picker("Send by SMS", selection: $smsMode) {
                        ForEach(SmsMode.allCases) { Text($0.rawValue).tag($0) }
                    }
                    switch smsMode {
                    case .off:
                        EmptyView()
                    case .group:
                        Picker("Group", selection: $smsGroup) {
                            Text("None").tag(PersistentIdentifier?.none)
                            ForEach(smsGroups) { Text($0.name).tag(Optional($0.persistentModelID)) }
                        }
                    case .individual:
                        Picker("Contact", selection: $smsContact) {
                            Text(smsContacts.isEmpty ? "No contacts yet" : "None").tag(PersistentIdentifier?.none)
                            ForEach(smsContacts) {
                                Text("\($0.displayName) — \($0.phoneNumber)").tag(Optional($0.persistentModelID))
                            }
                        }
                        Button("Pick from Phone Contacts…", systemImage: "person.crop.circle.badge.plus") {
                            typing = false
                            Task { await pickPhoneContact() }
                        }
                    case .manual:
                        TextField("Phone number", text: $smsNumber)
                            .keyboardType(.phonePad)
                            .focused($typing)
                            .accessibilityIdentifier("smsNumber")
                    }
                } footer: {
                    if smsMode != .off {
                        Text("SMS opens a Messages sheet for you to send. Groups and contacts are kept on the Settings tab.")
                    }
                }

                Section {
                    gpsRow
                }

                Section {
                    LabeledField("Callsign") {
                        TextField("Callsign", text: $model.form.callsign)
                            .textInputAutocapitalization(.characters)
                            .accessibilityIdentifier("callsign")
                    }
                    LabeledField("Line 1: Location") {
                        TextField("GPS, address, or grid", text: $model.form.location)
                            .accessibilityIdentifier("location")
                    }
                    LabeledField("Line 2: Group") {
                        HStack {
                            TextField("Total", text: $model.form.people)
                                .keyboardType(.numberPad)
                                .accessibilityIdentifier("people")
                            Divider()
                            TextField("Defense capable", text: $model.form.defenseCapable)
                                .keyboardType(.numberPad)
                                .accessibilityIdentifier("defenseCapable")
                        }
                    }
                }
                .autocorrectionDisabled()
                .focused($typing)

                Section {
                    StatusPicker(title: "Line 3: Security Status", selection: $model.form.securityStatus)
                    StatusPicker(title: "Line 4: Security Capability", selection: $model.form.securityCapability)
                    StatusPicker(title: "Line 5: Preparedness Status", selection: $model.form.preparedness)
                    StatusPicker(title: "Line 6: Medical Status", selection: $model.form.medical)
                    StatusPicker(title: "Line 7: Mobility Status", selection: $model.form.mobility)
                    StatusPicker(title: "Line 8: Comms Status", selection: $model.form.commsStatus)
                }

                Section {
                    ForEach(Array(model.form.commsMethods.enumerated()), id: \.element.id) { index, entry in
                        commsRow(index: index, entry: entry)
                    }
                    .onDelete { model.form.commsMethods.remove(atOffsets: $0) }
                    Button("Add Comms Method", systemImage: "plus") { addingComms = true }
                } header: {
                    Text("Line 9: Comms Method")
                } footer: {
                    if model.form.commsMethods.count > 1 {
                        Text("Listed in priority order. Use the arrows to reorder.")
                    }
                }

                Section("Live EAM Preview") {
                    Text(model.form.body)
                        .font(.system(.footnote, design: .monospaced))
                        .textSelection(.enabled)
                        .accessibilityIdentifier("preview")
                }

                Section {
                    sendButton
                }

                Section {
                    Button("Copy EAM") {
                        UIPasteboard.general.string = model.form.body
                    }
                    Button("Use Defaults") { model.applyDefaults() }
                    Button("Clear Form", role: .destructive) { model.clearForm() }
                }

                Section {
                    HStack(spacing: 8) {
                        toolButton(speaker.speaking ? "Stop" : "Speak") {
                            if speaker.speaking {
                                speaker.stop()
                            } else {
                                speaker.speak(model.form.body)
                                model.report("Speaking EAM...")
                            }
                        }
                        toolButton("Compass") {
                            if LocationProvider.compassAvailable {
                                showingCompass = true
                            } else {
                                model.report("Compass sensor not available on this device.")
                            }
                        }
                        toolButton("Map") { showingMap = true }
                    }
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                }
            }
            .onAppear { location.startLocation() }
            .onDisappear { location.stopLocation() }
            .scrollDismissesKeyboard(.interactively)
            .statusBar()
            .navigationTitle("EAM Builder")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") { typing = false }
                }
            }
            .sheet(isPresented: $addingComms) {
                AddCommsSheet { model.form.commsMethods.append($0) }
            }
            .sheet(isPresented: $fillingLocation) {
                FillLocationSheet { model.form.location = $0 }
            }
            .sheet(isPresented: $showingCompass) { CompassSheet() }
            .fullScreenCover(isPresented: $showingMap) { EamMapView() }
        }
    }

    private enum SmsMode: String, CaseIterable, Identifiable {
        case off = "Off", group = "Group", individual = "Individual", manual = "Manual"
        var id: String { rawValue }
    }

    /// Texts someone from the phone's contacts, and keeps them in the app's own list.
    private func pickPhoneContact() async {
        guard let entry = await phonePicker.pick() else { return }
        smsContact = ContactBook.savePicked(entry, in: context).persistentModelID
    }

    private var viaInternet: Bool { model.sendViaInternet && model.net.activeGroup != nil }
    private var viaMesh: Bool { model.sendViaMesh && radio.isReady }

    private var meshCaption: String {
        switch radio.state {
        case .ready(let name): "Radio: \(name), channel \(model.meshChannel)"
        case .configuring(let name): "Connecting to \(name)…"
        case .connecting(let name): "Waiting for \(name) to come into range."
        case .scanning: "Searching for radios…"
        case .unavailable(let reason): reason
        case .idle: "No radio. Choose one on the Settings tab."
        }
    }

    /// Who the EAM will be texted to, or nil if SMS is off or nobody is chosen yet.
    private var smsTarget: AppModel.SmsTarget? {
        switch smsMode {
        case .off:
            return nil
        case .group:
            guard let group = smsGroups.first(where: { $0.persistentModelID == smsGroup }) else { return nil }
            return .group(name: group.name, members: group.sortedMembers.map(\.recipient))
        case .individual:
            return smsContacts.first { $0.persistentModelID == smsContact }.map { .individual($0.recipient) }
        case .manual:
            return smsNumber.allSatisfy(\.isWhitespace) ? nil : .number(smsNumber)
        }
    }

    /// Where Send will send, in words.
    private var destination: String {
        var parts: [String] = []
        if viaInternet, let group = model.net.activeGroup {
            parts.append("over the internet to \(group.name)")
        }
        if viaMesh { parts.append("over mesh on channel \(model.meshChannel)") }
        switch smsTarget {
        case .group(let name, let members): parts.append("by SMS to \(name) (\(members.count))")
        case .individual(let recipient): parts.append("by SMS to \(recipient.name)")
        case .number(let number): parts.append("by SMS to \(number)")
        case nil: break
        }
        return parts.isEmpty
            ? "Nowhere to send yet. Join an internet group or choose a radio on the Settings tab, or choose who to text below."
            : "Sends \(parts.formatted(.list(type: .and)))."
    }

    /// The live position: line 1 in the chosen format, then MGRS and elevation.
    private var gpsRow: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                if let fix = location.fix {
                    Text(LocationFormat.format(latitude: fix.latitude, longitude: fix.longitude,
                                               as: model.defaults.gpsFormat))
                        .accessibilityIdentifier("gpsLine")
                    Group {
                        Text(LocationFormat.mgrs(latitude: fix.latitude, longitude: fix.longitude))
                            .accessibilityIdentifier("gpsMgrs")
                        if let altitude = fix.altitude {
                            Text(LocationFormat.elevation(meters: altitude))
                        }
                    }
                    .foregroundStyle(.secondary)
                } else if location.denied {
                    Text("GPS: location access is off. Allow it for CAG-EAM in iOS Settings.")
                } else {
                    Text("GPS: waiting for signal...")
                }
            }
            .font(.footnote)
            .textSelection(.enabled)
            Spacer(minLength: 0)
            if location.fix != nil {
                Button("Fill Location") {
                    typing = false
                    fillingLocation = true
                }
                .buttonStyle(.bordered)
            }
        }
    }

    private func toolButton(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).frame(maxWidth: .infinity)
        }
        .buttonStyle(.bordered)
    }

    private var sendButton: some View {
        Button {
            typing = false
            let sms = smsTarget
            Task { await model.sendForm(sms: sms) }
        } label: {
            Text("Send EAM").frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .disabled((!viaInternet && !viaMesh && smsTarget == nil) || model.busy)
        .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
    }

    private func commsRow(index: Int, entry: CommsEntry) -> some View {
        let count = model.form.commsMethods.count
        return HStack {
            Text(count > 1 ? "\(index + 1)° \(entry.label)" : entry.label)
            Spacer()
            if count > 1 {
                Button("Higher priority", systemImage: "arrow.up") {
                    model.form.commsMethods.swapAt(index, index - 1)
                }
                .disabled(index == 0)
                Button("Lower priority", systemImage: "arrow.down") {
                    model.form.commsMethods.swapAt(index, index + 1)
                }
                .disabled(index == count - 1)
            }
        }
        .labelStyle(.iconOnly)
        .buttonStyle(.borderless)
    }
}

/// A form row with a small caption above its field, so the label stays visible once text is entered.
private struct LabeledField<Content: View>: View {
    let label: String
    @ViewBuilder let content: Content

    init(_ label: String, @ViewBuilder content: () -> Content) {
        self.label = label
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            content
        }
    }
}

private struct AddCommsSheet: View {
    let onAdd: (CommsEntry) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var type = CommsType.frs
    @State private var detail = ""

    private var detailMissing: Bool {
        type.detailHint != nil && detail.allSatisfy(\.isWhitespace)
    }

    var body: some View {
        NavigationStack {
            Form {
                Picker("Method", selection: $type) {
                    ForEach(CommsType.allCases) { Text($0.label).tag($0) }
                }
                .onChange(of: type) { detail = "" }
                if let hint = type.detailHint {
                    TextField(hint, text: $detail)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                        .accessibilityIdentifier("commsDetail")
                }
            }
            .navigationTitle("Add Comms Method")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        onAdd(CommsEntry(type: type, detail: detail.trimmingCharacters(in: .whitespacesAndNewlines)))
                        dismiss()
                    }
                    .disabled(detailMissing)
                }
            }
        }
        .presentationDetents([.medium])
    }
}
