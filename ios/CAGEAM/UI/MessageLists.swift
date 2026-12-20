import SwiftData
import SwiftUI
import UIKit

/// Date and 24-hour time, as the Android lists show them: `12/20/26 14:31`.
func listDate(_ date: Date) -> String {
    let formatter = DateFormatter()
    formatter.locale = Locale(identifier: "en_US_POSIX")
    formatter.dateFormat = "MM/dd/yy HH:mm"
    return formatter.string(from: date)
}

struct InboxView: View {
    @Environment(AppModel.self) private var model
    // Newest first; EAMs that arrived together are ordered by number, as on Android.
    @Query(sort: [
        SortDescriptor(\ReceivedMessage.timestamp, order: .reverse),
        SortDescriptor(\ReceivedMessage.eamNumber, order: .reverse),
    ]) private var messages: [ReceivedMessage]
    @State private var pasting = false

    var body: some View {
        NavigationStack {
            List(messages) { message in
                NavigationLink {
                    ReceivedDetailView(message: message)
                } label: {
                    ReceivedRow(message: message)
                }
            }
            .overlay {
                if messages.isEmpty {
                    ContentUnavailableView(
                        "No received EAMs yet",
                        systemImage: "tray",
                        description: Text("EAMs from your internet group appear here. Pull down to check the server. An EAM that came as a text message can be added with Paste-In.")
                    )
                }
            }
            .refreshable { await model.syncNow() }
            .statusBar()
            .navigationTitle("Received EAMs")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button("Paste-In", systemImage: "doc.on.clipboard") { pasting = true }
                }
            }
            .sheet(isPresented: $pasting) { PasteInSheet() }
        }
    }
}

extension ReceivedMessage {
    /// Who it is from: the callsign in the EAM if it has one, otherwise the sender's name.
    var displaySender: String {
        if let callsign, !callsign.allSatisfy(\.isWhitespace) { return callsign }
        return senderName ?? senderNumber
    }

    var numberText: String {
        "EAM #\(eamNumber.map(String.init) ?? "?")"
    }
}

/// Adds an EAM that arrived outside the app, such as by text message. iOS does not let
/// an app read incoming texts, so the user copies the message and pastes it here.
private struct PasteInSheet: View {
    @Environment(AppModel.self) private var model
    @Environment(\.dismiss) private var dismiss
    @State private var text = ""
    @State private var rejected = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextEditor(text: $text)
                        .font(.system(.footnote, design: .monospaced))
                        .frame(minHeight: 200)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                        .accessibilityIdentifier("pasteText")
                        .onChange(of: text) { rejected = false }
                    PasteButton(payloadType: String.self) { strings in
                        text = strings.first ?? ""
                        rejected = false
                    }
                } header: {
                    Text("Paste EAM text here")
                } footer: {
                    Text(rejected
                         ? "Text must start with CAG-EAM to save."
                         : "Copy the whole message in Messages, then paste it here. It must start with CAG-EAM.")
                        .foregroundStyle(rejected ? AnyShapeStyle(.red) : AnyShapeStyle(.secondary))
                }
            }
            .navigationTitle("Paste-In EAM")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        if model.pasteInEam(text) { dismiss() } else { rejected = true }
                    }
                    .disabled(text.allSatisfy(\.isWhitespace))
                }
            }
        }
    }
}

private struct ReceivedRow: View {
    let message: ReceivedMessage

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .firstTextBaseline) {
                Text("\(message.displaySender) — \(message.numberText)")
                    .font(.headline)
                Spacer()
                Text(listDate(message.timestamp))
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            if let name = message.senderName, name != message.displaySender {
                Text("Sent by \(name)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            StatusStrip(statuses: message.statuses)
        }
        .padding(.vertical, 4)
    }
}

/// One received EAM: the parsed fields, then the text exactly as it arrived.
private struct ReceivedDetailView: View {
    let message: ReceivedMessage

    var body: some View {
        List {
            Section {
                LabeledContent("Callsign", value: message.callsign.flatMap { $0.isEmpty ? nil : $0 } ?? "—")
                LabeledContent("Sent by", value: message.senderName ?? message.senderNumber)
                LabeledContent("Received", value: listDate(message.timestamp))
                if let latitude = message.latitude, let longitude = message.longitude {
                    LabeledContent("Coordinates", value: "\(latitude), \(longitude)")
                }
            }
            Section("Status") {
                ForEach(message.statuses, id: \.line) { status in
                    LabeledContent("\(status.line). \(status.name)") {
                        StatusBadge(value: status.value)
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("\(status.name): \(status.value ?? "not given")")
                }
            }
            Section("Message") {
                Text(message.body)
                    .font(.system(.footnote, design: .monospaced))
                    .textSelection(.enabled)
                Button("Copy EAM") { UIPasteboard.general.string = message.body }
            }
        }
        .navigationTitle(message.numberText)
        .navigationBarTitleDisplayMode(.inline)
    }
}

struct SentView: View {
    @Query(sort: [
        SortDescriptor(\SentMessage.timestamp, order: .reverse),
        SortDescriptor(\SentMessage.eamNumber, order: .reverse),
    ]) private var messages: [SentMessage]

    var body: some View {
        NavigationStack {
            List(messages) { message in
                VStack(alignment: .leading, spacing: 6) {
                    HStack(alignment: .firstTextBaseline) {
                        Text("EAM #\(message.eamNumber) to \(message.recipientName)")
                            .font(.headline)
                        Spacer()
                        Text(listDate(message.timestamp))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    let failed = message.status != "SENT"
                    Label(failed ? "Failed" + (message.errorText.map { ": \($0)" } ?? "") : "Sent",
                          systemImage: failed ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                        .font(.subheadline)
                        .foregroundStyle(failed ? .red : .green)
                    Text(message.body)
                        .font(.system(.footnote, design: .monospaced))
                        .textSelection(.enabled)
                }
                .padding(.vertical, 4)
            }
            .overlay {
                if messages.isEmpty {
                    ContentUnavailableView("No sent EAMs yet", systemImage: "tray")
                }
            }
            .navigationTitle("Sent EAMs")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}
