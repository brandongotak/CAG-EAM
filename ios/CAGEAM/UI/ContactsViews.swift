import ContactsUI
import SwiftData
import SwiftUI

/// The people and groups an EAM can be texted to. Follows the Android app's Groups screen.
struct ContactsView: View {
    @Environment(AppModel.self) private var model
    @Environment(\.modelContext) private var context
    @Query(sort: [SortDescriptor(\ContactGroup.name, comparator: .localizedStandard)])
    private var groups: [ContactGroup]
    @Query(sort: [SortDescriptor(\Contact.displayName, comparator: .localizedStandard)])
    private var contacts: [Contact]
    @State private var groupName = ""
    @State private var contactName = ""
    @State private var contactNumber = ""
    @State private var picker = ContactPicker()
    @FocusState private var typing: Bool

    private func isBlank(_ text: String) -> Bool { text.allSatisfy(\.isWhitespace) }

    var body: some View {
        List {
            Section {
                ForEach(groups) { group in
                    NavigationLink {
                        GroupMembersView(group: group)
                    } label: {
                        LabeledContent(group.name, value: "\(group.members.count)")
                    }
                }
                .onDelete { offsets in
                    for index in offsets { context.delete(groups[index]) }
                    try? context.save()
                }
                HStack {
                    TextField("New group", text: $groupName)
                        .focused($typing)
                        .accessibilityIdentifier("newGroup")
                    Button("Add") {
                        context.insert(ContactGroup(name: groupName.trimmingCharacters(in: .whitespacesAndNewlines)))
                        try? context.save()
                        groupName = ""
                    }
                    .disabled(isBlank(groupName))
                    .accessibilityIdentifier("addGroup")
                }
            } header: {
                Text("Groups")
            } footer: {
                Text("Open a group to choose its members. Swipe a group to delete it; its contacts stay.")
            }

            Section {
                HStack {
                    TextField("Name", text: $contactName)
                        .focused($typing)
                        .accessibilityIdentifier("contactName")
                    Divider()
                    TextField("Phone", text: $contactNumber)
                        .keyboardType(.phonePad)
                        .focused($typing)
                        .accessibilityIdentifier("contactNumber")
                    Button("Add") {
                        context.insert(Contact(
                            displayName: contactName.trimmingCharacters(in: .whitespacesAndNewlines),
                            phoneNumber: contactNumber.trimmingCharacters(in: .whitespacesAndNewlines)
                        ))
                        try? context.save()
                        contactName = ""
                        contactNumber = ""
                    }
                    .disabled(isBlank(contactName) || isBlank(contactNumber))
                    .accessibilityIdentifier("addContact")
                }
                Button("Import Phone Contacts", systemImage: "person.crop.circle.badge.plus") {
                    typing = false
                    Task { await importContacts() }
                }
                ForEach(contacts) { contact in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(contact.displayName)
                        Text(contact.phoneNumber).font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .onDelete { offsets in
                    for index in offsets { context.delete(contacts[index]) }
                    try? context.save()
                }
            } header: {
                Text("All Contacts (\(contacts.count))")
            } footer: {
                Text(contacts.isEmpty
                     ? "No contacts yet. Add one above or import from your phone."
                     : "Swipe a contact to remove it from the list and from every group.")
            }
        }
        .buttonStyle(.borderless)
        .autocorrectionDisabled()
        .scrollDismissesKeyboard(.interactively)
        .statusBar()
        .navigationTitle("Groups & Contacts")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Done") { typing = false }
            }
        }
    }

    private func importContacts() async {
        guard let picked = await picker.pick() else { return }
        let new = ContactBook.newEntries(from: picked, existingNumbers: contacts.map(\.phoneNumber))
        for entry in new {
            context.insert(Contact(displayName: entry.name, phoneNumber: entry.number, source: "phone"))
        }
        try? context.save()
        model.report(new.isEmpty ? "No new contacts — all already imported." : "Added \(new.count) new contacts.")
    }
}

/// Every contact, ticked if it belongs to the group. Tapping one adds or removes it.
private struct GroupMembersView: View {
    @Bindable var group: ContactGroup
    @Environment(\.modelContext) private var context
    @Query(sort: [SortDescriptor(\Contact.displayName, comparator: .localizedStandard)])
    private var contacts: [Contact]

    var body: some View {
        List {
            Section {
                ForEach(contacts) { contact in
                    let member = group.members.contains { $0.persistentModelID == contact.persistentModelID }
                    Button {
                        if member {
                            group.members.removeAll { $0.persistentModelID == contact.persistentModelID }
                        } else {
                            group.members.append(contact)
                        }
                        try? context.save()
                    } label: {
                        HStack {
                            Image(systemName: member ? "checkmark.circle.fill" : "circle")
                            VStack(alignment: .leading, spacing: 2) {
                                Text(contact.displayName).foregroundStyle(.primary)
                                Text(contact.phoneNumber).font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                    }
                    .accessibilityLabel("\(contact.displayName), \(member ? "in group" : "not in group")")
                }
            } header: {
                Text("Members (\(group.members.count))")
            } footer: {
                Text(contacts.isEmpty
                     ? "No contacts yet. Add one on the previous screen."
                     : "Tap a contact to add it to the group or take it out.")
            }
        }
        .navigationTitle(group.name)
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// The system contact picker. The user chooses which contacts to hand over, so the app
/// never asks for access to the whole address book.
@MainActor
final class ContactPicker: NSObject {
    private var finish: (([ContactBook.Entry]?) -> Void)?

    /// One entry per phone number of each chosen contact, or nil if the user cancelled.
    func pick() async -> [ContactBook.Entry]? {
        guard finish == nil, let presenter = UIApplication.shared.topViewController else { return nil }
        let picker = CNContactPickerViewController()
        picker.delegate = self
        picker.predicateForEnablingContact = NSPredicate(format: "phoneNumbers.@count > 0")
        picker.displayedPropertyKeys = [CNContactPhoneNumbersKey]
        return await withCheckedContinuation { continuation in
            finish = { continuation.resume(returning: $0) }
            presenter.present(picker, animated: true)
        }
    }

    private func done(_ entries: [ContactBook.Entry]?) {
        let finish = self.finish
        self.finish = nil
        finish?(entries)
    }
}

extension ContactPicker: @preconcurrency CNContactPickerDelegate {
    func contactPicker(_ picker: CNContactPickerViewController, didSelect contacts: [CNContact]) {
        done(contacts.flatMap { contact in
            contact.phoneNumbers.map { ContactBook.Entry(name: contact.listName, number: $0.value.stringValue) }
        })
    }

    func contactPickerDidCancel(_ picker: CNContactPickerViewController) {
        done(nil)
    }
}

private extension CNContact {
    /// The person's name, or the company's if there is none.
    var listName: String {
        let full = CNContactFormatter.string(from: self, style: .fullName) ?? ""
        return full.isEmpty ? organizationName : full
    }
}

/// The system contact picker for one phone number. Someone with several numbers opens to
/// their card so the user can choose which. Separate from `ContactPicker` because the
/// picker offers multiple selection whenever its delegate can accept it.
@MainActor
final class PhoneNumberPicker: NSObject {
    private var finish: ((ContactBook.Entry?) -> Void)?

    /// The chosen person and number, or nil if the user cancelled.
    func pick() async -> ContactBook.Entry? {
        guard finish == nil, let presenter = UIApplication.shared.topViewController else { return nil }
        let picker = CNContactPickerViewController()
        picker.delegate = self
        picker.displayedPropertyKeys = [CNContactPhoneNumbersKey]
        picker.predicateForEnablingContact = NSPredicate(format: "phoneNumbers.@count > 0")
        picker.predicateForSelectionOfContact = NSPredicate(format: "phoneNumbers.@count == 1")
        picker.predicateForSelectionOfProperty = NSPredicate(format: "key == %@", CNContactPhoneNumbersKey)
        return await withCheckedContinuation { continuation in
            finish = { continuation.resume(returning: $0) }
            presenter.present(picker, animated: true)
        }
    }

    private func done(_ entry: ContactBook.Entry?) {
        let finish = self.finish
        self.finish = nil
        finish?(entry)
    }
}

extension PhoneNumberPicker: @preconcurrency CNContactPickerDelegate {
    func contactPicker(_ picker: CNContactPickerViewController, didSelect contact: CNContact) {
        done(contact.phoneNumbers.first.map { .init(name: contact.listName, number: $0.value.stringValue) })
    }

    func contactPicker(_ picker: CNContactPickerViewController, didSelect contactProperty: CNContactProperty) {
        done((contactProperty.value as? CNPhoneNumber).map {
            .init(name: contactProperty.contact.listName, number: $0.stringValue)
        })
    }

    func contactPickerDidCancel(_ picker: CNContactPickerViewController) {
        done(nil)
    }
}

extension UIApplication {
    /// The view controller on top of the active window, for presenting system sheets.
    var topViewController: UIViewController? {
        let scene = connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
        var top = scene?.keyWindow?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}
