package com.cag.emergencyactionmessenger.ui.composables

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.net.NetChannel
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

private fun qrBitmap(text: String): Bitmap {
    // One pixel per module; the Image scales it up without smoothing so edges stay sharp.
    val matrix = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2)
    )
    val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    for (x in 0 until matrix.width) for (y in 0 until matrix.height) {
        bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
    }
    return bitmap
}

/** Shows a group's invite as a QR code another member can scan from Settings. */
@Composable
fun InviteQrDialog(groupName: String, inviteCode: String, onDismiss: () -> Unit) {
    val image = remember(inviteCode) { qrBitmap(NetChannel.inviteQrText(inviteCode)).asImageBitmap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invite to $groupName") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Always black on white so it scans in dark theme too.
                Image(
                    bitmap = image,
                    contentDescription = "Invite QR code for $groupName",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(androidx.compose.ui.graphics.Color.White)
                )
                Text(
                    inviteCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Scan from Settings → Internet Channel → Scan QR, or type the code. " +
                        "Anyone with this code can join the group.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

/**
 * Opens Google's QR scanner. [onCode] gets the invite code from a valid invite QR;
 * [onError] gets a message for anything else. Cancelling does nothing.
 */
fun scanInviteQr(context: Context, onCode: (String) -> Unit, onError: (String) -> Unit) {
    val scanner = try {
        GmsBarcodeScanning.getClient(
            context,
            GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    } catch (e: Exception) {
        onError("QR scanner is not available on this device.")
        return
    }
    scanner.startScan()
        .addOnSuccessListener { barcode ->
            val code = barcode.rawValue?.let(NetChannel::parseInviteQr)
            if (code != null) onCode(code) else onError("That QR code is not a CAG-EAM invite.")
        }
        .addOnFailureListener { e ->
            val code = (e as? MlKitException)?.errorCode
            android.util.Log.w("InviteQr", "scan failed: code=$code ${e.message}")
            when (code) {
                // Closing the scanner with its X button.
                MlKitException.CODE_SCANNER_CANCELLED -> onError("No QR code scanned.")
                // Backing out with the system Back key arrives as a generic INTERNAL error
                // (seen on a Galaxy XCover Pro 2), so it cannot be told apart from a real failure.
                MlKitException.INTERNAL -> onError("No QR code scanned.")
                MlKitException.CODE_SCANNER_CAMERA_PERMISSION_NOT_GRANTED ->
                    onError("Camera access was denied. Type the invite code instead.")
                MlKitException.CODE_SCANNER_UNAVAILABLE -> {
                    // Play services is still downloading the scanner; ask for it and let the user retry.
                    runCatching { ModuleInstall.getClient(context).deferredInstall(scanner) }
                    onError("QR scanner is not ready yet. Try again in a moment, or type the code.")
                }
                MlKitException.CODE_SCANNER_GOOGLE_PLAY_SERVICES_VERSION_TOO_OLD ->
                    onError("Update Google Play services to scan QR codes, or type the code.")
                else -> onError("QR scan failed. Type the invite code instead.")
            }
        }
}
