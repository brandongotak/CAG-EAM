import AVFoundation
import CoreImage
import CoreImage.CIFilterBuiltins
import SwiftUI
import VisionKit

enum QRCode {
    /// A QR code for the text, one pixel per module, with medium error correction as on Android.
    static func image(for text: String) -> CIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        return filter.outputImage
    }

    /// The same code scaled up without smoothing, so the edges stay sharp.
    static func uiImage(for text: String, scale: CGFloat = 12) -> UIImage? {
        guard let image = image(for: text)?.transformed(by: CGAffineTransform(scaleX: scale, y: scale)),
              let rendered = CIContext().createCGImage(image, from: image.extent) else { return nil }
        return UIImage(cgImage: rendered)
    }
}

/// Shows a group's invite as a QR code another phone can scan from its Settings.
struct InviteQrSheet: View {
    let invite: AppModel.Invite
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                if let image = QRCode.uiImage(for: InviteQr.text(for: invite.code)) {
                    // Always black on white, with a margin, so it scans in dark mode too.
                    Image(uiImage: image)
                        .interpolation(.none)
                        .resizable()
                        .scaledToFit()
                        .padding(16)
                        .background(Color.white, in: RoundedRectangle(cornerRadius: 12))
                        .accessibilityLabel("Invite QR code for \(invite.groupName)")
                        .accessibilityIdentifier("inviteQrImage")
                }
                Text(invite.code)
                    .font(.system(.title2, design: .monospaced).weight(.bold))
                    .textSelection(.enabled)
                    .accessibilityIdentifier("inviteQrCode")
                Text("Scan from Settings → Scan Invite QR, or type the code. Anyone with this code can join the group.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                Spacer(minLength: 0)
            }
            .padding()
            .navigationTitle("Invite to \(invite.groupName)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

enum InviteScanner {
    /// Why scanning cannot start, or nil if it can. Asks for camera access the first time.
    @MainActor
    static func problem() async -> String? {
        guard DataScannerViewController.isSupported else {
            return "QR scanner is not available on this device."
        }
        guard await AVCaptureDevice.requestAccess(for: .video) else {
            return "Camera access was denied. Type the invite code instead."
        }
        guard DataScannerViewController.isAvailable else {
            return "QR scan failed. Type the invite code instead."
        }
        return nil
    }
}

/// The camera, looking for a QR code. Calls `onResult` once: with the code's text, or
/// with nil if the user cancels.
struct InviteScannerSheet: View {
    let onResult: (String?) -> Void

    var body: some View {
        NavigationStack {
            ScannerView(onText: { onResult($0) })
                .ignoresSafeArea(edges: .bottom)
                .navigationTitle("Scan Invite QR")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { onResult(nil) }
                    }
                }
        }
    }
}

private struct ScannerView: UIViewControllerRepresentable {
    let onText: (String) -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(onText: onText)
    }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.qr])],
            qualityLevel: .balanced,
            recognizesMultipleItems: false,
            isHighlightingEnabled: true
        )
        scanner.delegate = context.coordinator
        try? scanner.startScanning()
        return scanner
    }

    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {}

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.stopScanning()
    }

    @MainActor
    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        private let onText: (String) -> Void
        private var reported = false

        init(onText: @escaping (String) -> Void) {
            self.onText = onText
        }

        func dataScanner(_ dataScanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            guard !reported else { return }
            for case let .barcode(barcode) in addedItems {
                if let text = barcode.payloadStringValue {
                    reported = true
                    dataScanner.stopScanning()
                    onText(text)
                    return
                }
            }
        }
    }
}
