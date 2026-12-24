package com.cag.emergencyactionmessenger.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cag.emergencyactionmessenger.sms.CaptureLog
import com.cag.emergencyactionmessenger.sms.EamNotificationListener
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cag.emergencyactionmessenger.BuildConfig
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.InviteQrDialog
import com.cag.emergencyactionmessenger.ui.composables.SegmentedChoice
import com.cag.emergencyactionmessenger.ui.composables.scanInviteQr
import com.cag.emergencyactionmessenger.util.CrashLogger
import java.io.File

@Composable
fun SettingsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val status by viewModel.status.collectAsState()

    var callsign by remember(settings.defaultCallsign) { mutableStateOf(settings.defaultCallsign) }
    var gpsFormat by remember(settings.defaultGpsFormat) { mutableStateOf(settings.defaultGpsFormat) }
    var defaultLocation by remember(settings.defaultLocation) { mutableStateOf(settings.defaultLocation) }
    var commsMethod by remember(settings.defaultCommsMethod) { mutableStateOf(settings.defaultCommsMethod) }
    var theme by remember(settings.theme) { mutableStateOf(settings.theme) }
    var meshChannel by remember(settings.meshtasticChannelIndex) { mutableStateOf(settings.meshtasticChannelIndex.toString()) }
    var showClearDialog by remember { mutableStateOf(false) }

    val netState by viewModel.netState.collectAsState()
    val netBusy by viewModel.netBusy.collectAsState()
    var inviteCode by remember { mutableStateOf("") }
    var netName by remember { mutableStateOf("") }
    var leaveGroupId by remember { mutableStateOf<Long?>(null) }
    val inviteQr by viewModel.inviteQr.collectAsState()

    inviteQr?.let { (groupName, code) ->
        InviteQrDialog(groupName = groupName, inviteCode = code, onDismiss = { viewModel.dismissInviteQr() })
    }

    leaveGroupId?.let { groupId ->
        val groupName = netState.groups.firstOrNull { it.id == groupId }?.name ?: "this group"
        AlertDialog(
            onDismissRequest = { leaveGroupId = null },
            title = { Text("Leave Internet Group") },
            text = { Text("Leave \"$groupName\"? You will stop receiving its EAMs and need an invite code to rejoin.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.leaveNetGroup(groupId); leaveGroupId = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Leave") }
            },
            dismissButton = { TextButton(onClick = { leaveGroupId = null }) { Text("Cancel") } }
        )
    }

    // Notification access is granted outside the app, so re-check whenever the screen resumes.
    var rcsCaptureOn by remember { mutableStateOf(EamNotificationListener.isEnabled(context)) }
    var captureLog by remember { mutableStateOf(CaptureLog.read(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                rcsCaptureOn = EamNotificationListener.isEnabled(context)
                captureLog = CaptureLog.read(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var crashLogs by remember { mutableStateOf<List<File>>(emptyList()) }
    var showClearLogsDialog by remember { mutableStateOf(false) }
    var refreshLogs by remember { mutableStateOf(0) }
    crashLogs = remember(refreshLogs) { CrashLogger.getLogs(context) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear All EAMs") },
            text = { Text("This will permanently delete all sent and received EAMs and reset the message counter to #1. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearAllEams(); showClearDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            title = { Text("Clear Crash Logs") },
            text = { Text("Delete all ${crashLogs.size} crash log(s)?") },
            confirmButton = {
                Button(
                    onClick = {
                        CrashLogger.clearLogs(context)
                        refreshLogs++
                        showClearLogsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            Text("Defaults pre-fill the Send EAM form each session.", style = MaterialTheme.typography.bodySmall)
        }

        item { HorizontalDivider() }

        item {
            OutlinedTextField(
                value = callsign,
                onValueChange = { callsign = it },
                label = { Text("Default Callsign") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            SegmentedChoice(
                label = "GPS Format (Line 1)",
                options = listOf("Decimal Degrees", "Deg/Min/Sec", "MGRS"),
                selected = gpsFormat,
                onSelected = { gpsFormat = it }
            )
        }
        item {
            OutlinedTextField(
                value = defaultLocation,
                onValueChange = { defaultLocation = it },
                label = { Text("Default Location (Line 1)") },
                placeholder = { Text("coords, MGRS, or address") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = commsMethod,
                onValueChange = { commsMethod = it },
                label = { Text("Default Comms Method (Line 9)") },
                placeholder = { Text("e.g. SMS, FRS ch 3, 146.520 MHz") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = meshChannel,
                onValueChange = { v -> if (v.length <= 1 && (v.isEmpty() || v.toIntOrNull() in 0..7)) meshChannel = v },
                label = { Text("Meshtastic Channel Index (0–7)") },
                placeholder = { Text("0 = primary / LongFast") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        item { HorizontalDivider() }

        item {
            SegmentedChoice(
                label = "Theme",
                options = listOf("Light", "Dark", "System"),
                selected = theme,
                onSelected = { theme = it }
            )
        }

        item { HorizontalDivider() }

        item {
            Button(
                onClick = { viewModel.saveSettings(callsign, gpsFormat, commsMethod, theme, meshChannel.toIntOrNull() ?: 0, defaultLocation) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Settings")
            }
        }
        item { Text(status) }

        item { HorizontalDivider() }

        // --- Internet channel ---
        item {
            Text("Internet Channel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Text(
                if (netState.registered)
                    "Joined as \"${netState.deviceName}\". EAMs sent to a group arrive as notifications on every member's phone."
                else
                    "Join a group with an invite code to send and receive EAMs over cell data or Wi-Fi.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        netState.groups.forEach { group ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = netState.activeGroup?.id == group.id,
                        onClick = { viewModel.setActiveNetGroup(group.id) }
                    )
                    Text(group.name, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.showInviteQr(group) }, enabled = !netBusy) { Text("Invite QR") }
                    TextButton(onClick = { leaveGroupId = group.id }, enabled = !netBusy) { Text("Leave") }
                }
            }
        }
        if (netState.groups.size > 1) {
            item {
                Text("The selected group is the one \"Send via Internet\" sends to.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!netState.registered) {
            item {
                OutlinedTextField(
                    value = netName,
                    onValueChange = { netName = it },
                    label = { Text("Your name in the group") },
                    placeholder = { Text(callsign.ifBlank { "callsign or name" }) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it.uppercase() },
                    label = { Text("Invite code") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = {
                    scanInviteQr(
                        context,
                        onCode = { inviteCode = it; viewModel.status.value = "Invite scanned. Tap Join Group." },
                        onError = { viewModel.status.value = it }
                    )
                }) { Text("Scan QR") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        viewModel.joinNetGroup(inviteCode, netName.ifBlank { callsign })
                        inviteCode = ""
                    },
                    enabled = inviteCode.isNotBlank() && !netBusy,
                    modifier = Modifier.weight(1f)
                ) { Text(if (netBusy) "Working..." else "Join Group") }
                if (netState.registered) {
                    OutlinedButton(onClick = { viewModel.syncNet() }, modifier = Modifier.weight(1f)) {
                        Text("Check for EAMs")
                    }
                }
            }
        }

        item { HorizontalDivider() }

        // --- RCS / MMS capture ---
        item {
            Text("RCS & MMS Capture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Text(
                if (rcsCaptureOn)
                    "On. EAMs that arrive as RCS chats (such as texts from an iPhone) or MMS are saved from your messaging app's notifications."
                else
                    "Off. EAMs sent as RCS chats (such as texts from an iPhone) or MMS are not saved. Turn on notification access for CAG-EAM to capture them.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { openNotificationAccess(context) }, modifier = Modifier.weight(1f)) {
                    Text(if (rcsCaptureOn) "Notification Access" else "Turn On")
                }
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }, modifier = Modifier.weight(1f)) { Text("App Info") }
            }
        }
        if (!rcsCaptureOn) {
            item {
                Text(
                    "If Android says the setting is restricted, open App Info, tap ⋮ (top right), choose \"Allow restricted settings\", then tap Turn On again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Capture log", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { captureLog = CaptureLog.read(context) }) { Text("Refresh") }
                TextButton(onClick = { CaptureLog.clear(context); captureLog = emptyList() }) { Text("Clear") }
            }
        }
        item {
            Text(
                if (captureLog.isEmpty()) "Nothing yet. Once capture is on, \"Capture connected\" appears here, then a line for each EAM it sees."
                else captureLog.joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item { HorizontalDivider() }

        item {
            OutlinedButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Clear All EAMs & Reset Counter")
            }
        }

        item { HorizontalDivider() }

        item {
            Text("Crash Logs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (crashLogs.isEmpty()) {
            item {
                Text("No crash logs.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            crashLogs.forEach { file ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            file.name,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TextButton(onClick = {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    },
                                    "Share crash log"
                                )
                            )
                        }) { Text("Share") }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { showClearLogsDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Clear Crash Logs (${crashLogs.size})")
                }
            }
        }

        item {
            Text(
                "CAG-EAM v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp)
            )
        }
    }
}

/** Opens Android's notification access screen, straight at CAG-EAM where the OS allows it. */
private fun openNotificationAccess(context: Context) {
    val component = EamNotificationListener.componentName(context).flattenToString()
    val direct = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
    else null
    val opened = direct?.let { runCatching { context.startActivity(it) }.isSuccess } ?: false
    if (!opened) context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}