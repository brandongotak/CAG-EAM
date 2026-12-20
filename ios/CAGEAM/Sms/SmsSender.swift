import MessageUI
import UIKit

enum SmsOutcome: Equatable, Sendable {
    /// The user tapped Send. iOS does not report whether it was delivered.
    case sent
    case cancelled
    case failed
}

/// Puts a text message in front of the user to send. A protocol so tests can stand in for it.
@MainActor
protocol SmsSender: AnyObject {
    /// False where there is no Messages app to send with, such as the simulator.
    var canSend: Bool { get }
    /// Shows one message addressed to `numbers` and waits for the user to send or cancel it.
    func send(body: String, to numbers: [String]) async -> SmsOutcome
}

/// The system compose sheet. iOS does not let an app send a text by itself: the sheet
/// opens filled in, and the user taps Send.
@MainActor
final class SmsComposer: NSObject, SmsSender {
    private var finish: ((SmsOutcome) -> Void)?

    var canSend: Bool { MFMessageComposeViewController.canSendText() }

    func send(body: String, to numbers: [String]) async -> SmsOutcome {
        guard canSend, finish == nil, let presenter = UIApplication.shared.topViewController else { return .failed }
        let sheet = MFMessageComposeViewController()
        sheet.recipients = numbers
        sheet.body = body
        sheet.messageComposeDelegate = self
        return await withCheckedContinuation { continuation in
            finish = { continuation.resume(returning: $0) }
            presenter.present(sheet, animated: true)
        }
    }

}

extension SmsComposer: @preconcurrency MFMessageComposeViewControllerDelegate {
    func messageComposeViewController(_ controller: MFMessageComposeViewController,
                                      didFinishWith result: MessageComposeResult) {
        let outcome: SmsOutcome = switch result {
        case .sent: .sent
        case .cancelled: .cancelled
        default: .failed
        }
        // Report only once the sheet is gone, so the next one can open.
        controller.dismiss(animated: true) {
            let finish = self.finish
            self.finish = nil
            finish?(outcome)
        }
    }
}
