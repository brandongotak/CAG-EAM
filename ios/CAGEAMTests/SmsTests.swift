import Foundation
import SwiftData
import Testing
@testable import CAGEAM

/// SMS sending through the Messages sheet, contacts, and paste-in.
@MainActor
@Suite(.serialized)
struct SmsTests {
    private let body = "CAG-EAM\nCallsign: ALPHA 1\n3. Security Status: Green"
    private let ann = SmsRecipient(name: "Ann", number: "555-0101")
    private let bob = SmsRecipient(name: "Bob", number: "555-0102")
    private let cy = SmsRecipient(name: "Cy", number: "555-0103")

    private func make(joined: Bool = false) async throws -> (model: AppModel, store: FakeStore, sms: FakeSmsSender) {
        let store = FakeStore()
        let defaults = emptyDefaults()
        let api = StubServer.start { call in
            switch call.line {
            case "POST /register":
                .init(status: 201, json: #"{"deviceId":1,"token":"t","group":{"groupId":3,"name":"Net Group"}}"#)
            case "POST /groups/3/messages":
                .init(status: 201, json: #"{"id":9,"recipients":4,"pushFailed":0}"#)
            default: .init()
            }
        }
        let net = NetChannel(api: api, tokens: InMemoryTokenStore(), defaults: defaults, store: store)
        let model = AppModel(net: net, defaults: defaults, store: store)
        let sms = FakeSmsSender()
        model.smsSender = sms
        if joined { _ = try await net.join(inviteCode: "CODE12", name: "ME") }
        return (model, store, sms)
    }

    @Test func sendsToOnePersonWithTheNumberedText() async throws {
        let (model, store, sms) = try await make()
        #expect(await model.sendEam(body, sms: .individual(ann)))
        #expect(sms.messages.count == 1)
        #expect(sms.messages[0].numbers == ["555-0101"])
        #expect(sms.messages[0].body == "CAG-EAM #1\nCallsign: ALPHA 1\n3. Security Status: Green")
        #expect(store.smsSent == [.init(eamNumber: 1, body: sms.messages[0].body, recipient: ann, sent: true, error: nil)])
        #expect(model.status == "EAM #1 to Ann: sent.")
    }

    @Test func aTypedNumberIsTrimmedAndRequired() async throws {
        let (model, store, sms) = try await make()
        #expect(await model.sendEam(body, sms: .number("  ")) == false)
        #expect(model.status == "Enter a phone number first.")
        #expect(await model.sendEam(body, sms: .number(" 555-0199 ")))
        #expect(sms.messages.map(\.numbers) == [["555-0199"]])
        #expect(store.smsSent.map(\.recipient) == [SmsRecipient(name: "555-0199", number: "555-0199")])
        #expect(model.status == "EAM #1 to 555-0199: sent.", "the rejected attempt must not use up a number")
    }

    @Test func aGroupGetsOneSheetEachByDefault() async throws {
        let (model, store, sms) = try await make()
        sms.outcomes = [.sent, .failed, .sent]
        #expect(await model.sendEam(body, sms: .group(name: "Team", members: [ann, bob, cy])))
        #expect(sms.messages.map(\.numbers) == [["555-0101"], ["555-0102"], ["555-0103"]])
        #expect(store.smsSent.map(\.sent) == [true, false, true])
        #expect(store.smsSent.map(\.eamNumber) == [1, 1, 1])
        #expect(model.status == "EAM #1 sent: 2 succeeded, 1 failed.")
    }

    @Test func cancellingOneSheetStopsTheRest() async throws {
        let (model, store, sms) = try await make()
        sms.outcomes = [.sent, .cancelled]
        #expect(await model.sendEam(body, sms: .group(name: "Team", members: [ann, bob, cy])))
        #expect(sms.messages.count == 2, "Cy's sheet must not open")
        #expect(store.smsSent.map(\.sent) == [true, false, false])
        #expect(store.smsSent.map(\.error) == [nil, "Cancelled", "Cancelled"])
        #expect(model.status == "EAM #1 sent: 1 succeeded, 0 failed, 2 cancelled.")
    }

    @Test func aGroupCanGoAsOneGroupMessage() async throws {
        let (model, store, sms) = try await make()
        model.smsOneGroupMessage = true
        #expect(await model.sendEam(body, sms: .group(name: "Team", members: [ann, bob])))
        #expect(sms.messages.map(\.numbers) == [["555-0101", "555-0102"]])
        #expect(store.smsSent.map(\.recipient) == [ann, bob])
        #expect(model.status == "EAM #1 sent: 2 succeeded, 0 failed.")
    }

    @Test func anEmptyGroupOrNoTargetSendsNothing() async throws {
        let (model, store, sms) = try await make()
        #expect(await model.sendEam(body, sms: .group(name: "Team", members: [])) == false)
        #expect(model.status == "Selected group is empty.")
        #expect(await model.sendEam(body) == false)
        #expect(model.status == "Join an internet group or choose who to text before sending.")
        #expect(sms.messages.isEmpty && store.smsSent.isEmpty)
    }

    @Test func aCancelledSingleTextIsLoggedAsNotSent() async throws {
        let (model, store, sms) = try await make()
        sms.outcomes = [.cancelled]
        #expect(await model.sendEam(body, sms: .individual(ann)) == false)
        #expect(store.smsSent.map(\.error) == ["Cancelled"])
        #expect(model.status == "EAM #1 to Ann: cancelled.")
    }

    @Test func internetAndSmsShareOneNumberAndBothReport() async throws {
        let (model, store, sms) = try await make(joined: true)
        #expect(await model.sendEam(body, sms: .individual(ann)))
        #expect(store.sent.map(\.eamNumber) == [1])
        #expect(store.smsSent.map(\.eamNumber) == [1])
        #expect(sms.messages[0].body == store.sent[0].body)
        #expect(model.status == "Internet: sent to 4 member(s) of Net Group.\nEAM #1 to Ann: sent.")
    }

    @Test func internetCanBeTurnedOff() async throws {
        let (model, store, _) = try await make(joined: true)
        model.sendViaInternet = false
        #expect(await model.sendEam(body) == false)
        #expect(model.status == "Select a send target before sending.")
        #expect(await model.sendEam(body, sms: .individual(ann)))
        #expect(store.sent.isEmpty)
        #expect(model.status == "EAM #1 to Ann: sent.")
    }

    @Test func aPhoneThatCannotTextSkipsSmsButStillUsesTheInternet() async throws {
        let (model, store, sms) = try await make(joined: true)
        sms.canSend = false
        #expect(await model.sendEam(body, sms: .individual(ann)))
        #expect(sms.messages.isEmpty && store.smsSent.isEmpty)
        #expect(model.status == "SMS skipped: this device cannot send text messages.\nInternet: sent to 4 member(s) of Net Group.")

        model.sendViaInternet = false
        #expect(await model.sendEam(body, sms: .individual(ann)) == false)
        #expect(model.status == "This device cannot send text messages.")
    }

    // MARK: - Paste-in

    @Test func pasteInReportsTheOutcome() async throws {
        let (model, store, _) = try await make()
        #expect(model.pasteInEam("hello") == false)
        #expect(model.status == "Text must start with CAG-EAM to save.")
        #expect(model.pasteInEam("  cag-eam #4\nCallsign: X"))
        #expect(model.status == "Pasted EAM saved to Received.")
        #expect(store.pasted == ["  cag-eam #4\nCallsign: X"])
    }

    @Test func pastedEamsAreStoredParsedAndTrimmed() throws {
        let container = try ModelContainer(
            for: ReceivedMessage.self, SentMessage.self, Contact.self, ContactGroup.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        let store = SwiftDataMessageStore(context: container.mainContext)
        #expect(store.pasteInEam("not an EAM") == false)
        #expect(store.pasteInEam("\n CAG-EAM #12\nCallsign: BRAVO 2\n1. Location: 38.8977, -77.0365\n6. Medical Status: red\n\n"))
        let stored = try container.mainContext.fetch(FetchDescriptor<ReceivedMessage>())
        #expect(stored.count == 1)
        let message = try #require(stored.first)
        #expect(message.senderNumber == "MANUAL_PASTE")
        #expect(message.senderName == "Pasted")
        #expect(message.body == "CAG-EAM #12\nCallsign: BRAVO 2\n1. Location: 38.8977, -77.0365\n6. Medical Status: red")
        #expect(message.eamNumber == 12)
        #expect(message.callsign == "BRAVO 2")
        #expect(message.medicalStatus == "Red")
        #expect(message.latitude == 38.8977)

        store.logSmsSend(eamNumber: 3, body: "CAG-EAM #3", recipient: SmsRecipient(name: "Ann", number: "555-0101"),
                         sent: false, error: "Cancelled")
        let sent = try #require(try container.mainContext.fetch(FetchDescriptor<SentMessage>()).first)
        #expect([sent.recipientName, sent.recipientNumber, sent.status, sent.sendChannel] == ["Ann", "555-0101", "FAILED", "SMS"])
        #expect(sent.errorText == "Cancelled")
    }

    // MARK: - Contacts

    @Test func numbersMatchOnTheirLastTenDigits() {
        #expect(ContactBook.normalize("+1 (555) 010-0100") == "5550100100")
        #expect(ContactBook.normalize("555.010.0100") == "5550100100")
        #expect(ContactBook.normalize("911") == "911")
    }

    @Test func importSkipsBlanksRepeatsAndKnownNumbers() {
        let picked: [ContactBook.Entry] = [
            .init(name: " Ann ", number: " (555) 010-0101 "),
            .init(name: "ann", number: "555-010-0101"),       // same person, same number
            .init(name: "Bob", number: "+1 555 010 0102"),    // already in the list
            .init(name: "", number: "555-010-0103"),
            .init(name: "Dee", number: " "),
            .init(name: "Ann", number: "555-010-0199"),       // same person, second number
        ]
        #expect(ContactBook.newEntries(from: picked, existingNumbers: ["5550100102"]) == [
            .init(name: "Ann", number: "(555) 010-0101"),
            .init(name: "Ann", number: "555-010-0199"),
        ])
    }

    @Test func groupsHoldContactsAndForgetDeletedOnes() throws {
        let container = try ModelContainer(
            for: ReceivedMessage.self, SentMessage.self, Contact.self, ContactGroup.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
        let context = container.mainContext
        let zed = Contact(displayName: "zed", phoneNumber: "1")
        let amy = Contact(displayName: "Amy", phoneNumber: "2")
        let team = ContactGroup(name: "Team")
        context.insert(zed); context.insert(amy); context.insert(team)
        team.members = [zed, amy]
        try context.save()
        #expect(team.sortedMembers.map(\.displayName) == ["Amy", "zed"])
        #expect(amy.groups.map(\.name) == ["Team"])

        context.delete(zed)
        try context.save()
        #expect(team.members.map(\.displayName) == ["Amy"])
        context.delete(team)
        try context.save()
        #expect(try context.fetch(FetchDescriptor<Contact>()).map(\.displayName) == ["Amy"])
    }
}
