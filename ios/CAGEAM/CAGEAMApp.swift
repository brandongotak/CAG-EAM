import SwiftData
import SwiftUI

@main
struct CAGEAMApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    private let container: ModelContainer
    @State private var model: AppModel
    @State private var location = LocationProvider()
    @State private var speaker = Speaker()

    init() {
        let container: ModelContainer
        do {
            container = try ModelContainer(for: ReceivedMessage.self, SentMessage.self, Contact.self, ContactGroup.self)
        } catch {
            fatalError("Could not open the message database: \(error)")
        }
        self.container = container
        let store = SwiftDataMessageStore(context: container.mainContext)
        store.parseStoredMessagesMissingFields()
        let net = NetChannel(
            api: APIClient(baseURL: AppConfig.serverURL),
            tokens: KeychainTokenStore(),
            defaults: .standard,
            store: store
        )
        let model = AppModel(net: net, defaults: .standard, store: store)
        model.smsSender = SmsComposer()
        _model = State(initialValue: model)
        // Handed over here so it is ready before the app finishes launching.
        PushManager.shared.model = model
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .environment(location)
                .environment(speaker)
        }
        .modelContainer(container)
    }
}
