import SwiftData
import SwiftUI

@main
struct CAGEAMApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    private let container: ModelContainer
    @State private var model: AppModel
    @State private var location = LocationProvider()
    @State private var speaker = Speaker()
    @State private var radio: MeshRadio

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
        store.fillInMissingChannels()
        let net = NetChannel(
            api: APIClient(baseURL: AppConfig.serverURL),
            tokens: KeychainTokenStore(),
            defaults: .standard,
            store: store
        )
        let model = AppModel(net: net, defaults: .standard, store: store)
        model.smsSender = SmsComposer()
        let radio = MeshRadio()
        model.mesh = radio
        radio.onText = { [weak model] incoming in
            guard let model, let body = model.handleMeshText(incoming) else { return }
            let number = EamText.eamNumber(in: body).map { "EAM #\($0)" } ?? "EAM"
            MeshAlerts.post(title: "CAG-EAM", body: "\(number) received over mesh from \(incoming.senderName ?? incoming.senderId)")
        }
        _radio = State(initialValue: radio)
        // Unit tests host the app; they must not reach for Bluetooth.
        if ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] == nil { radio.start() }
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
                .environment(radio)
        }
        .modelContainer(container)
    }
}
