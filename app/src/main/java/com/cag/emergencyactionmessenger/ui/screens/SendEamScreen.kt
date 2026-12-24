package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.mesh.MeshtasticHelper
import com.cag.emergencyactionmessenger.model.SendTarget
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.ColorChoice
import com.cag.emergencyactionmessenger.ui.composables.SendTargetSelector
import com.cag.emergencyactionmessenger.ui.composables.copyToClipboard
import com.cag.emergencyactionmessenger.util.LocationHelper
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendEamScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val groups by viewModel.groups.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val sendTarget by viewModel.sendTarget.collectAsState()
    val status by viewModel.status.collectAsState()
    var showBubble by remember { mutableStateOf(false) }
    LaunchedEffect(status) {
        if (status.isNotBlank()) {
            showBubble = true
            delay(3000)
            showBubble = false
        }
    }
    val settings by viewModel.settings.collectAsState()
    val gpsLocation by viewModel.location.collectAsState()
    val ttsReady by viewModel.ttsReady.collectAsState()
    val showCompass by viewModel.showCompass.collectAsState()
    val bearing by viewModel.bearing.collectAsState()
    val errorMsg by viewModel.errorDialog.collectAsState()
    val sendChannel by viewModel.sendChannel.collectAsState()
    val meshState by viewModel.meshState.collectAsState()
    val meshRadioState by viewModel.meshRadioState.collectAsState()
    val netState by viewModel.netState.collectAsState()
    val sendViaNet by viewModel.sendViaNet.collectAsState()
    val netReady = sendViaNet && netState.activeGroup != null
    val context = LocalContext.current

    DisposableEffect(Unit) {
        viewModel.startLocationUpdates()
        viewModel.initTts()
        viewModel.initMesh()
        onDispose { viewModel.stopLocationUpdates() }
    }

    var prefilled by remember { mutableStateOf(false) }
    var callsign by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var people by remember { mutableStateOf("") }
    var defenseCapable by remember { mutableStateOf("") }
    var securityStatus by remember { mutableStateOf("Green") }
    var securityCapability by remember { mutableStateOf("Green") }
    var preparedness by remember { mutableStateOf("Green") }
    var medical by remember { mutableStateOf("Green") }
    var mobility by remember { mutableStateOf("Green") }
    var commsStatus by remember { mutableStateOf("Yellow") }
    var commsMethods by remember { mutableStateOf(listOf<CommsEntry>()) }
    var showAddComms by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var showFillLocation by remember { mutableStateOf(false) }

    LaunchedEffect(settings, prefilled) {
        if (!prefilled) {
            if (callsign.isEmpty() && settings.defaultCallsign.isNotEmpty()) callsign = settings.defaultCallsign
            if (commsMethods.isEmpty() && settings.defaultCommsMethod.isNotEmpty()) {
                commsMethods = listOf(CommsEntry(CommsType.OTHER, settings.defaultCommsMethod))
            }
            if (settings.defaultCallsign.isNotEmpty() || settings.defaultCommsMethod.isNotEmpty()) prefilled = true
        }
    }

    val body = buildEamBody(
        callsign, location, people, defenseCapable,
        securityStatus, securityCapability, preparedness, medical, mobility, commsStatus, commsMethods
    )

    if (showCompass) {
        CompassDialog(bearing = bearing, onClose = { viewModel.closeCompass() })
    }

    errorMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissError() },
            title = { Text("Cannot Send") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { viewModel.dismissError() }) { Text("OK") } }
        )
    }

    if (showFillLocation && gpsLocation != null) {
        val loc = gpsLocation!!
        FillLocationDialog(
            dd   = LocationHelper.formatLocation(loc, "Decimal Degrees"),
            dms  = LocationHelper.formatLocation(loc, "Deg/Min/Sec"),
            mgrs = LocationHelper.formatMGRS(loc.latitude, loc.longitude),
            onSelect = { location = it; showFillLocation = false },
            onDismiss = { showFillLocation = false }
        )
    }

    if (showAddComms) {
        AddCommsDialog(
            onAdd = { commsMethods = commsMethods + it },
            onDismiss = { showAddComms = false }
        )
    }

    editingIndex?.let { idx ->
        if (idx < commsMethods.size) {
            EditCommsDialog(
                entry = commsMethods[idx],
                index = idx,
                total = commsMethods.size,
                onMoveUp = {
                    commsMethods = commsMethods.toMutableList().also { it.add(idx - 1, it.removeAt(idx)) }
                    editingIndex = idx - 1
                },
                onMoveDown = {
                    commsMethods = commsMethods.toMutableList().also { it.add(idx + 1, it.removeAt(idx)) }
                    editingIndex = idx + 1
                },
                onRemove = {
                    commsMethods = commsMethods.toMutableList().also { it.removeAt(idx) }
                    editingIndex = null
                },
                onDismiss = { editingIndex = null }
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item { Text("EAM Builder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }

        // Live GPS row — shows formatted coords, MGRS, and elevation
        item {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (gpsLocation != null) {
                        val (line1, mgrs, elev) = LocationHelper.formatAll(gpsLocation!!, settings.defaultGpsFormat)
                        Text(line1, style = MaterialTheme.typography.bodySmall)
                        Text(mgrs, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (elev.isNotEmpty()) Text(elev, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("GPS: waiting for signal...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (gpsLocation != null) {
                    OutlinedButton(onClick = { showFillLocation = true }) { Text("Fill Location") }
                }
            }
        }

        // Meshtastic toggle
        item {
            val meshAvailable = meshState == MeshtasticHelper.MeshState.CONNECTED
            val useMesh = sendChannel == "Both"
            val meshStatusText = when (meshState) {
                MeshtasticHelper.MeshState.CONNECTED   -> "● Mesh: $meshRadioState"
                MeshtasticHelper.MeshState.BINDING     -> "⟳ Connecting..."
                MeshtasticHelper.MeshState.UNAVAILABLE -> "○ Not found — tap to retry"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("Send via Meshtastic", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        meshStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (meshState) {
                            MeshtasticHelper.MeshState.CONNECTED   -> MaterialTheme.colorScheme.primary
                            MeshtasticHelper.MeshState.BINDING     -> MaterialTheme.colorScheme.secondary
                            MeshtasticHelper.MeshState.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = if (meshState == MeshtasticHelper.MeshState.UNAVAILABLE)
                            Modifier.clickable { viewModel.retryMesh() } else Modifier
                    )
                }
                Switch(
                    checked = useMesh,
                    onCheckedChange = { viewModel.setSendChannel(if (it) "Both" else "SMS") },
                    enabled = meshAvailable || useMesh
                )
            }
        }

        // Internet channel toggle
        item {
            val netGroup = netState.activeGroup
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("Send via Internet", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (netGroup != null) "● Group: ${netGroup.name}"
                        else "○ Not joined — add an invite code in Settings",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (netGroup != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = netReady,
                    onCheckedChange = { viewModel.setSendViaNet(it) },
                    enabled = netGroup != null
                )
            }
        }

        // Top Send button
        item {
            Button(
                onClick = { viewModel.sendEam(body) },
                enabled = sendTarget !is SendTarget.None || netReady ||
                          (sendChannel == "Both" && meshState == MeshtasticHelper.MeshState.CONNECTED),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Send EAM") }
        }

        // Send target selector
        item {
            SendTargetSelector(
                groups = groups,
                contacts = contacts,
                target = sendTarget,
                onTargetChange = { viewModel.setSendTarget(it) },
                onPhoneContactPicked = { viewModel.usePickedContact(it) }
            )
        }

        item { OutlinedTextField(callsign, { callsign = it }, label = { Text("Callsign") }, modifier = Modifier.fillMaxWidth()) }

        item {
            OutlinedTextField(
                location, { location = it },
                label = { Text("Line 1: Location (GPS, address, or grid)") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    people, { people = it },
                    label = { Text("Line 2: Total") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    defenseCapable, { defenseCapable = it },
                    label = { Text("Defense capable") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item { ColorChoice("Line 3: Security Status", securityStatus) { securityStatus = it } }
        item { HorizontalDivider() }
        item { ColorChoice("Line 4: Security Capability", securityCapability) { securityCapability = it } }
        item { HorizontalDivider() }
        item { ColorChoice("Line 5: Preparedness Status", preparedness) { preparedness = it } }
        item { HorizontalDivider() }
        item { ColorChoice("Line 6: Medical Status", medical) { medical = it } }
        item { HorizontalDivider() }
        item { ColorChoice("Line 7: Mobility Status", mobility) { mobility = it } }
        item { HorizontalDivider() }
        item { ColorChoice("Line 8: Comms Status", commsStatus) { commsStatus = it } }

        // Line 9: priority chips
        item {
            Text(
                "Line 9: Comms Method",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                commsMethods.forEachIndexed { idx, entry ->
                    val priority = listOf("1°", "2°", "3°", "4°", "5°").getOrElse(idx) { "${idx + 1}°" }
                    InputChip(
                        selected = false,
                        onClick = { editingIndex = idx },
                        label = { Text("$priority ${entry.label}") }
                    )
                }
                AssistChip(onClick = { showAddComms = true }, label = { Text("+ Add") })
            }
        }

        // Live preview
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text("Live EAM Preview", modifier = Modifier.padding(start = 12.dp, top = 12.dp), fontWeight = FontWeight.Bold)
                Text(body, modifier = Modifier.padding(12.dp), fontFamily = FontFamily.Monospace)
            }
        }

        item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }

        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.sendEam(body) },
                    enabled = sendTarget !is SendTarget.None || netReady ||
                              (sendChannel == "Both" && meshState == MeshtasticHelper.MeshState.CONNECTED),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Send EAM") }

                AnimatedVisibility(
                    visible = showBubble,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.inverseSurface
                        ),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Text(
                            status,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { copyToClipboard(context, "CAG-EAM", body) },
                    modifier = Modifier.weight(1f)
                ) { Text("Copy EAM") }
                OutlinedButton(
                    onClick = {
                        val d = viewModel.getDefaults()
                        if (d.callsign.isNotBlank()) callsign = d.callsign
                        if (d.location.isNotBlank()) location = d.location
                        if (d.commsMethod.isNotBlank())
                            commsMethods = listOf(CommsEntry(CommsType.OTHER, d.commsMethod))
                        viewModel.status.value = "Defaults applied."
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Use Defaults") }
                OutlinedButton(
                    onClick = {
                        callsign = settings.defaultCallsign
                        location = ""; people = ""; defenseCapable = ""
                        commsMethods = emptyList()
                        securityStatus = "Green"; securityCapability = "Green"
                        preparedness = "Green"; medical = "Green"
                        mobility = "Green"; commsStatus = "Yellow"
                        prefilled = false
                        viewModel.status.value = "EAM form cleared."
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Clear Form") }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                ToolButton(label = "Speak", onClick = { viewModel.speakEam(body) }, enabled = ttsReady)
                ToolButton(label = "Compass", onClick = { viewModel.openCompass() })
                ToolButton(label = "Map", onClick = { viewModel.openMap() })
            }
        }

    }
}

@Composable
private fun RowScope.ToolButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCommsDialog(onAdd: (CommsEntry) -> Unit, onDismiss: () -> Unit) {
    var selectedType by remember { mutableStateOf(CommsType.FRS) }
    var detail by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Comms Method") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Method") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        CommsType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.label) },
                                onClick = { selectedType = type; detail = ""; expanded = false }
                            )
                        }
                    }
                }
                if (selectedType.hasDetail) {
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        label = { Text(selectedType.detailHint) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(CommsEntry(selectedType, detail.trim())); onDismiss() },
                enabled = !selectedType.hasDetail || detail.isNotBlank()
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FillLocationDialog(
    dd: String, dms: String, mgrs: String,
    onSelect: (String) -> Unit, onDismiss: () -> Unit
) {
    var picked by remember { mutableStateOf(dd) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fill Line 1 As") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Decimal Degrees" to dd,
                    "Deg/Min/Sec"     to dms,
                    "MGRS"            to mgrs
                ).forEach { (label, value) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { picked = value }
                    ) {
                        RadioButton(
                            selected = picked == value,
                            onClick = { picked = value }
                        )
                        Column {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                            Text(value, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSelect(picked) }) { Text("Fill") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditCommsDialog(
    entry: CommsEntry,
    index: Int,
    total: Int,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Priority ${index + 1} of $total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier.weight(1f)
                    ) { Text("↑ Higher") }
                    OutlinedButton(
                        onClick = onMoveDown,
                        enabled = index < total - 1,
                        modifier = Modifier.weight(1f)
                    ) { Text("↓ Lower") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = {
            TextButton(
                onClick = onRemove,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text("Remove") }
        }
    )
}

enum class CommsType(val label: String, val hasDetail: Boolean, val detailHint: String = "") {
    FRS("FRS", true, "Channel (1–22)"),
    GMRS("GMRS", true, "Channel (1–30)"),
    MURS("MURS", true, "Channel (1–5)"),
    HAM_SIMPLEX("Ham Simplex", true, "Frequency, e.g. 146.520"),
    HAM_REPEATER("Ham Repeater", true, "Freq + PL tone, e.g. 147.120 PL 123.0"),
    HF_VOICE("HF Voice", true, "Frequency, e.g. 14.250"),
    HF_DIGITAL("HF Digital", true, "Freq + mode, e.g. 14.080 JS8Call"),
    PHONE("Phone/SMS", true, "Phone number"),
    SIGNAL("Signal", false),
    TELEGRAM("Telegram", false),
    WINLINK("Winlink", false),
    INREACH("inReach", false),
    OTHER("Other", true, "Describe method"),
}

data class CommsEntry(val type: CommsType, val detail: String = "") {
    val label: String get() = if (detail.isBlank()) type.label else "${type.label} $detail"
}

fun buildEamBody(
    callsign: String,
    location: String,
    people: String,
    defenseCapable: String,
    securityStatus: String,
    securityCapability: String,
    preparedness: String,
    medical: String,
    mobility: String,
    commsStatus: String,
    commsMethods: List<CommsEntry>
): String {
    val commsLine = when {
        commsMethods.isEmpty() -> ""
        commsMethods.size == 1 -> commsMethods[0].label
        else -> commsMethods.mapIndexed { i, e -> "${i + 1}° ${e.label}" }.joinToString(" | ")
    }
    return """
CAG-EAM
Callsign: $callsign
1. Location: $location
2. Group #: $people / $defenseCapable defense capable
3. Security Status: $securityStatus
4. Security Capability: $securityCapability
5. Preparedness Status: $preparedness
6. Medical Status: $medical
7. Mobility Status: $mobility
8. Comms Status: $commsStatus
9. Comms Method: $commsLine
""".trimIndent()
}
