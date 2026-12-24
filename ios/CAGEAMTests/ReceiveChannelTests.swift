import Foundation
import SwiftData
import Testing
@testable import CAGEAM

/// How a received EAM arrived, and keeping a contact picked on the Send screen.
@MainActor
struct ReceiveChannelTests {
    private func makeContainer() throws -> ModelContainer {
        try ModelContainer(
            for: ReceivedMessage.self, SentMessage.self, Contact.self, ContactGroup.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
    }

    @Test func valuesAndLabelsAreAndroids() {
        let pairs = ReceiveChannel.allCases.map { "\($0.rawValue)=\($0.label)" }
        let android = ["Internet=Internet", "Mesh=Mesh", "SMS=Text (SMS)", "RCS=Text (RCS/MMS)", "Pasted=Pasted"]
        #expect(pairs == android)
    }

    @Test func eachWayInIsRecorded() throws {
        let container = try makeContainer()
        let store = SwiftDataMessageStore(context: container.mainContext)
        #expect(store.recordIncomingNet(senderId: 7, senderName: "Pixel", body: "CAG-EAM #1", timestampMillis: 1000))
        #expect(store.recordIncomingMesh(senderId: "!a1b2c3d4", senderName: "Base", body: "CAG-EAM #2"))
        #expect(store.pasteInEam("CAG-EAM #3"))
        let stored = try container.mainContext.fetch(FetchDescriptor<ReceivedMessage>(sortBy: [SortDescriptor(\.eamNumber)]))
        #expect(stored.map(\.receiveChannel) == ["Internet", "Mesh", "Pasted"])
    }

    @Test func olderEamsAreFilledInFromTheSender() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let senders = ["net:12", "MANUAL_PASTE", "!a1b2c3d4", "mesh", "+15550100101"]
        let parsed = try #require(EamParser.parse("CAG-EAM #1"))
        for (index, sender) in senders.enumerated() {
            let message = ReceivedMessage(senderNumber: sender, senderName: nil, body: "CAG-EAM #1",
                                          timestamp: Date(timeIntervalSince1970: Double(index)), parsed: parsed, channel: .sms)
            message.receiveChannel = ""   // as left by the version before
            context.insert(message)
        }
        // One already recorded must be left alone, whatever its sender looks like.
        context.insert(ReceivedMessage(senderNumber: "+15550100102", senderName: nil, body: "CAG-EAM #1",
                                       timestamp: Date(timeIntervalSince1970: 99), parsed: parsed, channel: .rcs))
        try context.save()
        SwiftDataMessageStore(context: context).fillInMissingChannels()
        let stored = try context.fetch(FetchDescriptor<ReceivedMessage>(sortBy: [SortDescriptor(\.timestamp)]))
        #expect(stored.map(\.receiveChannel) == ["Internet", "Pasted", "Mesh", "Mesh", "SMS", "RCS"])
    }

    @Test func pickedContactIsKeptOnce() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let ann = ContactBook.savePicked(.init(name: " Ann ", number: " (555) 010-0101 "), in: context)
        #expect([ann.displayName, ann.phoneNumber, ann.source] == ["Ann", "(555) 010-0101", "phone"])
        // The same number again, written differently: the contact already there is used.
        let again = ContactBook.savePicked(.init(name: "Ann Other", number: "+1 555-010-0101"), in: context)
        #expect(again.persistentModelID == ann.persistentModelID)
        // No name: the number stands in for it.
        let unnamed = ContactBook.savePicked(.init(name: "", number: "555-010-0102"), in: context)
        #expect(unnamed.displayName == "555-010-0102")
        #expect(try context.fetchCount(FetchDescriptor<Contact>()) == 2)
    }
}
