import SwiftUI

/// Stage 1 send screen: the EAM as editable text. The 9-line form replaces it in stage 2.
struct SendView: View {
    @Environment(AppModel.self) private var model
    @State private var text = EamText.blankTemplate
    @FocusState private var editing: Bool

    var body: some View {
        NavigationStack {
            Group {
                if let group = model.net.activeGroup {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Sending to \(group.name)")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                        TextEditor(text: $text)
                            .font(.system(.body, design: .monospaced))
                            .autocorrectionDisabled()
                            .textInputAutocapitalization(.never)
                            .focused($editing)
                            .padding(6)
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(.quaternary))
                            .accessibilityIdentifier("eamText")
                        HStack {
                            Button("Reset") { text = EamText.blankTemplate }
                                .buttonStyle(.bordered)
                            Spacer()
                            Button("Send EAM") {
                                editing = false
                                Task {
                                    if await model.sendEam(text) {
                                        text = EamText.blankTemplate
                                    }
                                }
                            }
                            .buttonStyle(.borderedProminent)
                            .disabled(model.busy)
                        }
                        StatusLine()
                    }
                    .padding()
                } else {
                    ContentUnavailableView(
                        "Not joined to a group",
                        systemImage: "network.slash",
                        description: Text("Join a group with an invite code on the Internet tab to send EAMs.")
                    )
                }
            }
            .navigationTitle("Send EAM")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") { editing = false }
                }
            }
        }
    }
}
