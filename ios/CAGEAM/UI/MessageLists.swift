import SwiftData
import SwiftUI

struct InboxView: View {
    @Environment(AppModel.self) private var model
    @Query(sort: \ReceivedMessage.timestamp, order: .reverse) private var messages: [ReceivedMessage]

    var body: some View {
        NavigationStack {
            List {
                ForEach(messages) { message in
                    MessageRow(
                        title: message.eamNumber.map { "EAM #\($0)" } ?? "EAM",
                        subtitle: "From \(message.senderName ?? message.senderNumber)",
                        timestamp: message.timestamp,
                        text: message.body
                    )
                }
            }
            .overlay {
                if messages.isEmpty {
                    ContentUnavailableView(
                        "No EAMs received",
                        systemImage: "tray",
                        description: Text("Pull down to check the server.")
                    )
                }
            }
            .refreshable { await model.syncNow() }
            .safeAreaInset(edge: .bottom) {
                StatusLine().padding(.horizontal).padding(.vertical, 6).background(.bar)
            }
            .navigationTitle("Inbox")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

struct SentView: View {
    @Query(sort: \SentMessage.timestamp, order: .reverse) private var messages: [SentMessage]

    var body: some View {
        NavigationStack {
            List {
                ForEach(messages) { message in
                    MessageRow(
                        title: "EAM #\(message.eamNumber)",
                        subtitle: "\(message.recipientName) · "
                            + (message.status == "SENT" ? "Sent" : "Failed")
                            + (message.errorText.map { ": \($0)" } ?? ""),
                        timestamp: message.timestamp,
                        text: message.body,
                        failed: message.status != "SENT"
                    )
                }
            }
            .overlay {
                if messages.isEmpty {
                    ContentUnavailableView("No EAMs sent", systemImage: "tray")
                }
            }
            .navigationTitle("Sent")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

private struct MessageRow: View {
    let title: String
    let subtitle: String
    let timestamp: Date
    let text: String
    var failed = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .firstTextBaseline) {
                Text(title).font(.headline)
                Spacer()
                Text(timestamp, format: .dateTime.month().day().hour().minute())
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Text(subtitle)
                .font(.subheadline)
                .foregroundStyle(failed ? AnyShapeStyle(.red) : AnyShapeStyle(.secondary))
            Text(text)
                .font(.system(.footnote, design: .monospaced))
                .textSelection(.enabled)
        }
        .padding(.vertical, 4)
    }
}
