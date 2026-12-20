import SwiftUI

extension Color {
    /// The Android app's status colours.
    static func eamStatus(_ value: String?) -> Color {
        switch value {
        case "Red": Color(red: 0xD3 / 255, green: 0x2F / 255, blue: 0x2F / 255)
        case "Yellow": Color(red: 0xF9 / 255, green: 0xA8 / 255, blue: 0x25 / 255)
        case "Green": Color(red: 0x38 / 255, green: 0x8E / 255, blue: 0x3C / 255)
        case "Green+": Color(red: 0x1B / 255, green: 0x5E / 255, blue: 0x20 / 255)
        default: Color(.systemGray3)
        }
    }

    /// Text colour that stays readable on a filled status colour.
    static func onEamStatus(_ value: String?) -> Color {
        value == "Yellow" || value == nil ? .black : .white
    }
}

/// Red / Yellow / Green choice for one status line of the form.
struct StatusPicker: View {
    let title: String
    @Binding var selection: String

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.subheadline.weight(.semibold))
            HStack(spacing: 8) {
                ForEach(EamForm.statusChoices, id: \.self) { option in
                    let selected = selection == option
                    Button {
                        selection = option
                    } label: {
                        Text(option)
                            .font(.subheadline.weight(.medium))
                            .frame(maxWidth: .infinity, minHeight: 36)
                            .foregroundStyle(selected ? Color.onEamStatus(option) : .primary)
                            .background(
                                selected ? Color.eamStatus(option) : Color.eamStatus(option).opacity(0.15),
                                in: RoundedRectangle(cornerRadius: 8)
                            )
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.eamStatus(option), lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("\(title): \(option)")
                    .accessibilityAddTraits(selected ? .isSelected : [])
                }
            }
        }
        .padding(.vertical, 2)
    }
}

/// A status value as a filled label. A missing value is shown as a dash, never as a colour alone.
struct StatusBadge: View {
    let value: String?

    var body: some View {
        Text(value ?? "—")
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .foregroundStyle(Color.onEamStatus(value))
            .background(Color.eamStatus(value), in: Capsule())
    }
}

/// The six statuses of an EAM at a glance: a short label over a colour block with its initial.
struct StatusStrip: View {
    let statuses: [(line: Int, name: String, short: String, value: String?)]

    var body: some View {
        HStack(spacing: 4) {
            ForEach(statuses, id: \.line) { status in
                VStack(spacing: 2) {
                    Text(status.short)
                        .font(.system(size: 9, weight: .medium))
                        .foregroundStyle(.secondary)
                    Text(initial(status.value))
                        .font(.caption2.weight(.bold))
                        .frame(maxWidth: .infinity, minHeight: 20)
                        .foregroundStyle(Color.onEamStatus(status.value))
                        .background(Color.eamStatus(status.value), in: RoundedRectangle(cornerRadius: 4))
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("\(status.name): \(status.value ?? "not given")")
            }
        }
    }

    private func initial(_ value: String?) -> String {
        switch value {
        case "Red": "R"
        case "Yellow": "Y"
        case "Green": "G"
        case "Green+": "G+"
        default: "—"
        }
    }
}
