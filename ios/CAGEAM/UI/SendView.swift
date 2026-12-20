import SwiftUI
import UIKit

/// The 9-line EAM builder. Follows the Android app's Send EAM screen.
struct SendView: View {
    @Environment(AppModel.self) private var model
    @Environment(LocationProvider.self) private var location
    @Environment(Speaker.self) private var speaker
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
                    Text(model.net.activeGroup.map { "Sends over the internet to \($0.name)." }
                         ?? "Not joined to a group. Add an invite code on the Settings tab.")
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
            Task { await model.sendForm() }
        } label: {
            Text("Send EAM").frame(maxWidth: .infinity)
        }
        .buttonStyle(.borderedProminent)
        .disabled(model.net.activeGroup == nil || model.busy)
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
