import SwiftData
import SwiftUI

@main
struct CAGEAMApp: App {
    private let container: ModelContainer
    @State private var model: AppModel

    init() {
        let container: ModelContainer
        do {
            container = try ModelContainer(for: ReceivedMessage.self, SentMessage.self)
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
        _model = State(initialValue: AppModel(net: net, defaults: .standard, store: store))
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
        }
        .modelContainer(container)
    }
}
