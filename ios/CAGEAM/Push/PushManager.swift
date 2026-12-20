import FirebaseCore
import FirebaseMessaging
import UIKit
import UserNotifications

/// Everything that touches Firebase and the notification system. The server pushes through
/// Firebase Cloud Messaging, so the token it needs is the FCM registration token, not the
/// raw token Apple issues.
///
/// What a push does on iOS: the server sends a visible alert, which iOS shows by itself.
/// The app's code runs only if the app is on screen when it arrives, or when the alert is
/// tapped. In both cases the EAM is fetched by a sync; if the server cannot be reached,
/// the copy carried in the push is stored instead. An EAM that arrives while the app is
/// closed and is never tapped reaches the inbox at the next launch.
@MainActor
final class PushManager: NSObject {
    static let shared = PushManager()

    weak var model: AppModel?
    private var started = false

    /// Push needs the Firebase configuration file, which is not kept in the repository.
    /// It is also left off while unit tests run, and when a debug run asks for that.
    private var isAvailable: Bool {
        let environment = ProcessInfo.processInfo.environment
        if environment["XCTestConfigurationFilePath"] != nil { return false }
        #if DEBUG
        if environment["CAGEAM_DISABLE_PUSH"] != nil { return false }
        #endif
        return Bundle.main.url(forResource: "GoogleService-Info", withExtension: "plist") != nil
    }

    /// Called once, as the app finishes launching.
    func start() {
        guard isAvailable, !started else { return }
        started = true
        FirebaseApp.configure()
        Messaging.messaging().delegate = self
        UNUserNotificationCenter.current().delegate = self
        // Firebase 12.18 deprecated registration tokens in favour of installation IDs, so
        // this line and the delegate method below draw deprecation warnings. They are kept
        // on purpose: the server sends to registration tokens, as the Android app registers
        // them. Moving to installation IDs means changing the server and Android together.
        model?.net.pushTokenProvider = {
            try? await Messaging.messaging().token()
        }
        // Registering with Apple needs no permission, and makes the FCM token available
        // by the time a group is joined. Permission only governs showing alerts.
        UIApplication.shared.registerForRemoteNotifications()
        Task { await refreshPermission() }
    }

    /// Asks to show notifications if the user has not been asked before.
    func askPermission() async {
        guard started else { return }
        let center = UNUserNotificationCenter.current()
        if await center.notificationSettings().authorizationStatus == .notDetermined {
            _ = try? await center.requestAuthorization(options: [.alert, .sound, .badge])
        }
        await refreshPermission()
    }

    /// Re-reads the permission, which the user can change in iOS Settings at any time.
    func refreshPermission() async {
        guard started else {
            model?.notifications = .unavailable
            return
        }
        switch await UNUserNotificationCenter.current().notificationSettings().authorizationStatus {
        case .notDetermined: model?.notifications = .notAsked
        case .denied: model?.notifications = .denied
        default: model?.notifications = .allowed
        }
    }

    /// Apple issued or renewed its device token; Firebase needs it to produce its own.
    func didRegister(apnsToken: Data) {
        guard started else { return }
        Messaging.messaging().apnsToken = apnsToken
        Task { try? await model?.net.updatePushToken() }
    }

    /// The string values of a push payload. The server puts the EAM data at the top level.
    nonisolated static func data(from userInfo: [AnyHashable: Any]) -> [String: String] {
        var data: [String: String] = [:]
        for (key, value) in userInfo {
            if let key = key as? String, let value = value as? String {
                data[key] = value
            }
        }
        return data
    }
}

extension PushManager: MessagingDelegate {
    /// Firebase issued a new registration token.
    nonisolated func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        guard let fcmToken else { return }
        Task { @MainActor in
            try? await self.model?.net.updatePushToken(fcmToken)
        }
    }
}

extension PushManager: UNUserNotificationCenterDelegate {
    /// A push arrived while the app is on screen: fetch the EAM and still show the alert.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        let data = Self.data(from: notification.request.content.userInfo)
        Task { @MainActor in
            await self.model?.handlePush(data)
        }
        completionHandler([.banner, .list, .sound])
    }

    /// The user tapped a notification: show the inbox and fetch the EAM.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let data = Self.data(from: response.notification.request.content.userInfo)
        Task { @MainActor in
            self.model?.selectedTab = .inbox
            await self.model?.handlePush(data)
        }
        completionHandler()
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        PushManager.shared.start()
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        PushManager.shared.didRegister(apnsToken: deviceToken)
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {
        // Expected where Apple's push service is unreachable. The app still works by syncing.
    }
}
