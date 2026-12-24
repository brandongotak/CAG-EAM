import Foundation
import SwiftData

/// Someone an EAM can be texted to. Mirrors `contacts` in the Android app.
@Model
final class Contact {
    var displayName: String
    var phoneNumber: String
    /// `manual` or `phone`.
    var source: String
    var groups: [ContactGroup] = []

    init(displayName: String, phoneNumber: String, source: String = "manual") {
        self.displayName = displayName
        self.phoneNumber = phoneNumber
        self.source = source
    }
}

/// A named list of contacts to text together. Mirrors `contact_groups` and
/// `group_memberships` in the Android app. Not an internet group.
@Model
final class ContactGroup {
    var name: String
    @Relationship(inverse: \Contact.groups) var members: [Contact] = []

    init(name: String) {
        self.name = name
    }

    /// Members in the order Android lists them: by name, ignoring case.
    var sortedMembers: [Contact] {
        members.sorted { $0.displayName.caseInsensitiveCompare($1.displayName) == .orderedAscending }
    }
}

/// One person an SMS goes to.
struct SmsRecipient: Equatable, Sendable {
    var name: String
    var number: String
}

extension Contact {
    var recipient: SmsRecipient { SmsRecipient(name: displayName, number: phoneNumber) }
}

/// Rules for the contact list. Follows Android's `Repository` and `ContactImporter`.
enum ContactBook {
    struct Entry: Equatable, Sendable {
        var name: String
        var number: String
    }

    /// The last ten digits of a number, so `+1 (555) 010-0100` and `555-010-0100` match.
    static func normalize(_ number: String) -> String {
        String(number.filter { $0.isASCII && $0.isNumber }.suffix(10))
    }

    /// The picked entries worth adding: named, numbered, not repeated, and not a number
    /// that is already in the list.
    static func newEntries(from picked: [Entry], existingNumbers: [String]) -> [Entry] {
        let existing = Set(existingNumbers.map(normalize))
        var seen = Set<String>()
        var result: [Entry] = []
        for entry in picked {
            let name = entry.name.trimmingCharacters(in: .whitespacesAndNewlines)
            let number = entry.number.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !name.isEmpty, !number.isEmpty else { continue }
            let key = name.lowercased() + "|" + number.filter { $0.isASCII && $0.isNumber }
            guard seen.insert(key).inserted, !existing.contains(normalize(number)) else { continue }
            result.append(Entry(name: name, number: number))
        }
        return result
    }

    /// Keeps a person picked on the Send screen, or returns the contact that already has
    /// that number. Follows Android's `savePickedContact`.
    @MainActor
    static func savePicked(_ entry: Entry, in context: ModelContext) -> Contact {
        let number = entry.number.trimmingCharacters(in: .whitespacesAndNewlines)
        let name = entry.name.trimmingCharacters(in: .whitespacesAndNewlines)
        let digits = normalize(number)
        let contacts = (try? context.fetch(FetchDescriptor<Contact>())) ?? []
        if !digits.isEmpty, let known = contacts.first(where: { normalize($0.phoneNumber) == digits }) {
            return known
        }
        let contact = Contact(displayName: name.isEmpty ? number : name, phoneNumber: number, source: "phone")
        context.insert(contact)
        // Saved at once: a contact's identifier changes on its first save, and the Send
        // screen remembers the recipient by identifier.
        try? context.save()
        return contact
    }
}
