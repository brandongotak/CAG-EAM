import SwiftData
import SwiftUI

extension Color {
    /// The Android dashboard's colour for an aggregate label.
    static func eamAggregate(_ label: String) -> Color {
        switch label {
        case "GREEN+": .eamStatus("Green+")
        case "GREEN": .eamStatus("Green")
        case "YELLOW": .eamStatus("Yellow")
        case "ORANGE": Color(red: 0xE6 / 255, green: 0x51 / 255, blue: 0x00 / 255)
        default: .eamStatus("Red")
        }
    }
}

/// An aggregate label as a filled badge, so it never relies on colour alone.
private struct AggregateBadge: View {
    let label: String

    var body: some View {
        Text(label)
            .font(.caption.weight(.bold))
            .padding(.horizontal, 10)
            .padding(.vertical, 3)
            .foregroundStyle(label == "YELLOW" ? .black : .white)
            .background(Color.eamAggregate(label), in: Capsule())
    }
}

/// Team status: each status line averaged over every sender's latest EAM.
/// Follows the Android app's Dashboard screen.
struct DashboardView: View {
    @Query(sort: [
        SortDescriptor(\ReceivedMessage.timestamp, order: .reverse),
        SortDescriptor(\ReceivedMessage.eamNumber, order: .reverse),
    ]) private var messages: [ReceivedMessage]
    @State private var detail: CategorySummary?
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        let state = Dashboard.compute(messages.map(\.dashboardRow))
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .firstTextBaseline) {
                        Text("Team Status").font(.title3.weight(.semibold))
                        Spacer()
                        VStack(alignment: .trailing, spacing: 2) {
                            Text("\(state.totalEams) EAM\(state.totalEams == 1 ? "" : "s")")
                                .font(.subheadline.weight(.medium))
                                .accessibilityIdentifier("dashboardCount")
                            if let updated = state.lastUpdate {
                                Text("Updated \(time(updated))")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }

                    if state.isEmpty {
                        ContentUnavailableView(
                            "No received EAMs counted yet.",
                            systemImage: "gauge.with.dots.needle.0percent",
                            description: Text("Each sender's latest EAM is counted here once it arrives.")
                        )
                        .padding(.top, 32)
                    } else {
                        // Two gauges across on a phone, three where there is room (iPad).
                        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: sizeClass == .regular ? 3 : 2), spacing: 8) {
                            ForEach(state.categories) { category in
                                Button {
                                    detail = category
                                } label: {
                                    GaugeCard(summary: category)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
            }
            .background(Color(.systemGroupedBackground))
            .statusBar()
            .navigationTitle("EAM Dashboard")
            .navigationBarTitleDisplayMode(.inline)
            .sheet(item: $detail) { CategoryDetailSheet(category: $0) }
        }
    }

    private func time(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "HH:mm"
        return formatter.string(from: date)
    }
}

private struct GaugeCard: View {
    let summary: CategorySummary

    var body: some View {
        VStack(spacing: 6) {
            ZStack {
                Circle().stroke(Color(.systemGray5), lineWidth: 12)
                Circle()
                    .trim(from: 0, to: min(max(summary.percentage / 100, 0), 1))
                    .stroke(Color.eamAggregate(summary.aggregateLabel),
                            style: StrokeStyle(lineWidth: 12, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Text("\(summary.wholePercentage)%")
                    .font(.title2.weight(.bold))
                    .monospacedDigit()
            }
            .padding(6)
            .frame(maxWidth: 120)
            .aspectRatio(1, contentMode: .fit)

            Text(summary.label)
                .font(.subheadline)
                .multilineTextAlignment(.center)
            AggregateBadge(label: summary.aggregateLabel)
            Text(counts.isEmpty ? " " : counts)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .padding(.horizontal, 8)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12))
        .contentShape(RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(summary.label): \(summary.wholePercentage)%, \(summary.aggregateLabel)")
        .accessibilityHint("Shows who reported each status")
        .accessibilityAddTraits(.isButton)
    }

    /// For example `1R 2Y 3G 1G+`.
    private var counts: String {
        [
            (summary.redCount, "R"), (summary.yellowCount, "Y"),
            (summary.greenCount, "G"), (summary.greenPlusCount, "G+"),
        ]
        .filter { $0.0 > 0 }
        .map { "\($0.0)\($0.1)" }
        .joined(separator: " ")
    }
}

/// Who reported what for one status line, best status first.
private struct CategoryDetailSheet: View {
    let category: CategorySummary
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack {
                        Text("\(category.wholePercentage)%").font(.title2.weight(.bold)).monospacedDigit()
                        AggregateBadge(label: category.aggregateLabel)
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("\(category.wholePercentage)% — \(category.aggregateLabel)")
                    .accessibilityIdentifier("categoryScore")
                }
                if category.contributors.isEmpty {
                    Text("No contributors.").foregroundStyle(.secondary)
                }
                ForEach(["Green+", "Green", "Yellow", "Red"], id: \.self) { status in
                    let entries = category.contributors.filter { $0.statusValue == status }
                    if !entries.isEmpty {
                        Section {
                            ForEach(Array(entries.enumerated()), id: \.offset) { _, contributor in
                                HStack(alignment: .firstTextBaseline) {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(contributor.callsign).font(.body.weight(.semibold))
                                        if let number = contributor.eamNumber {
                                            Text("EAM #\(number)").font(.caption).foregroundStyle(.secondary)
                                        }
                                    }
                                    Spacer()
                                    Text(date(contributor.timestamp)).font(.caption).foregroundStyle(.secondary)
                                }
                            }
                        } header: {
                            StatusBadge(value: status)
                        }
                    }
                }
            }
            .navigationTitle(category.label)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }

    private func date(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "MM/dd HH:mm"
        return formatter.string(from: date)
    }
}
