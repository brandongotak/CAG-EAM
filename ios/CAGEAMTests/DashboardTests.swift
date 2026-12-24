import Foundation
import Testing
@testable import CAGEAM

/// The scoring must match Android's `computeDashboard`.
struct DashboardTests {
    private func row(_ callsign: String?, number: Int64?, at seconds: Double, sender: String = "net:1",
                     name: String? = nil, _ statuses: String?...) -> Dashboard.Row {
        let s = statuses + Array(repeating: nil, count: 6 - statuses.count)
        return Dashboard.Row(
            callsign: callsign, senderName: name, senderNumber: sender, eamNumber: number,
            timestamp: Date(timeIntervalSince1970: seconds),
            securityStatus: s[0], securityCapability: s[1], preparedness: s[2],
            medicalStatus: s[3], mobilityStatus: s[4], commsStatus: s[5]
        )
    }

    @Test func emptyWhenNothingHasAStatus() {
        #expect(Dashboard.compute([]).isEmpty)
        #expect(Dashboard.compute([row("A", number: 1, at: 10)]) == DashboardState())
    }

    @Test func scoresAndLabels() {
        let state = Dashboard.compute([
            row("A", number: 1, at: 30, "Green+", "Green", "Yellow", "Red", "Green", nil),
            row("B", number: 1, at: 20, "Green", "Green", "Yellow", "Red", "Yellow", nil),
            row("C", number: 1, at: 10, "Red", "Green", "Yellow", "Red", "Red", nil),
        ])
        #expect(state.totalEams == 3)
        #expect(state.lastUpdate == Date(timeIntervalSince1970: 30))
        #expect(state.categories.map(\.label) == [
            "Security Status", "Security Capability", "Preparedness",
            "Medical Status", "Mobility Status", "Comms Status",
        ])
        // (100 + 75 + 0) / 3 = 58.33: shown as 58, not rounded.
        #expect(state.categories.map(\.wholePercentage) == [58, 75, 50, 0, 41, 0])
        #expect(state.categories.map(\.aggregateLabel) == ["YELLOW", "GREEN", "YELLOW", "RED", "ORANGE", "RED"])
        let security = state.categories[0]
        let counts: [Int] = [security.redCount, security.yellowCount, security.greenCount, security.greenPlusCount]
        #expect(counts == [1, 0, 1, 1])
        #expect(security.contributors.map(\.callsign) == ["A", "B", "C"])
        // Nobody reported comms status.
        #expect(state.categories[5].contributors.isEmpty)
    }

    @Test func labelThresholds() {
        #expect(Dashboard.scoreLabel(85) == "GREEN+")
        #expect(Dashboard.scoreLabel(84.9) == "GREEN")
        #expect(Dashboard.scoreLabel(70) == "GREEN")
        #expect(Dashboard.scoreLabel(69.9) == "YELLOW")
        #expect(Dashboard.scoreLabel(50) == "YELLOW")
        #expect(Dashboard.scoreLabel(49.9) == "ORANGE")
        #expect(Dashboard.scoreLabel(25) == "ORANGE")
        #expect(Dashboard.scoreLabel(24.9) == "RED")
    }

    @Test func countsOnlyTheLatestEamPerCallsign() {
        let state = Dashboard.compute([
            // Newest by time, but a lower number: the highest number wins.
            row("A", number: 2, at: 50, "Red"),
            row("A", number: 3, at: 40, "Green"),
            // Same number: the newer one wins.
            row("B", number: 5, at: 30, "Yellow"),
            row("B", number: 5, at: 20, "Red"),
            // A numbered EAM beats an unnumbered one, however new.
            row("C", number: nil, at: 60, "Red"),
            row("C", number: 1, at: 10, "Green+"),
        ])
        #expect(state.totalEams == 3)
        #expect(state.categories[0].contributors.map(\.statusValue) == ["Green", "Yellow", "Green+"])
        #expect(state.categories[0].contributors.map(\.eamNumber) == [3, 5, 1] as [Int64?])
        #expect(state.lastUpdate == Date(timeIntervalSince1970: 40))
    }

    @Test func groupsBySenderWhenThereIsNoCallsign() {
        let state = Dashboard.compute([
            row(nil, number: 2, at: 20, sender: "net:7", name: "Pixel", "Green"),
            row(" ", number: 1, at: 10, sender: "net:7", name: "Pixel", "Red"),
            row(nil, number: 1, at: 5, sender: "net:8", "Yellow"),
        ])
        #expect(state.totalEams == 2)
        #expect(state.categories[0].contributors.map(\.callsign) == ["Pixel", "net:8"])
        #expect(state.categories[0].contributors.map(\.statusValue) == ["Green", "Yellow"])
    }

    @Test func readsReceivedMessages() throws {
        let body = "CAG-EAM #4\nCallsign: ALPHA\n3. Security Status: Green\n8. Comms Status: Yellow"
        let message = ReceivedMessage(senderNumber: "net:1", senderName: "Pixel", body: body,
                                      timestamp: Date(timeIntervalSince1970: 1), parsed: try #require(EamParser.parse(body)),
                                      channel: .internet)
        let state = Dashboard.compute([message.dashboardRow])
        #expect(state.totalEams == 1)
        #expect(state.categories[0].contributors == [
            EamContributor(callsign: "ALPHA", eamNumber: 4, timestamp: Date(timeIntervalSince1970: 1), statusValue: "Green"),
        ])
        #expect(state.categories[5].aggregateLabel == "YELLOW")
    }
}
