package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.ColorChoice
import com.cag.emergencyactionmessenger.ui.composables.DeadEndButton
import com.cag.emergencyactionmessenger.ui.composables.SegmentedChoice
import com.cag.emergencyactionmessenger.ui.composables.SendTargetSelector
import com.cag.emergencyactionmessenger.ui.composables.copyToClipboard
import com.cag.emergencyactionmessenger.model.SendTarget
import com.cag.emergencyactionmessenger.util.LocationHelper

@Composable
fun SendEamScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val groups by viewModel.groups.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val sendTarget by viewModel.sendTarget.collectAsState()
    val status by viewModel.status.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val gpsLocation by viewModel.location.collectAsState()
    val ttsReady by viewModel.ttsReady.collectAsState()
    val showCompass by viewModel.showCompass.collectAsState()
    val bearing by viewModel.bearing.collectAsState()
    val context = LocalContext.current

    // Start GPS and TTS when screen is visible
    DisposableEffect(Unit) {
        viewModel.startLocationUpdates()
        viewModel.initTts()
        onDispose { viewModel.stopLocationUpdates() }
    }

    // Pre-fill form from settings once after DB loads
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
    var commsMethod by remember { mutableStateOf("") }

    LaunchedEffect(settings, prefilled) {
        if (!prefilled) {
            if (callsign.isEmpty() && settings.defaultCallsign.isNotEmpty()) callsign = settings.defaultCallsign
            if (commsMethod.isEmpty() && settings.defaultCommsMethod.isNotEmpty()) commsMethod = settings.defaultCommsMethod
            if (settings.defaultCallsign.isNotEmpty() || settings.defaultCommsMethod.isNotEmpty()) prefilled = true
        }
    }

    val body = buildEamBody(callsign, location, people, defenseCapable,
        securityStatus, securityCapability, preparedness, medical, mobility, commsStatus, commsMethod)

    if (showCompass) {
        CompassDialog(bearing = bearing, onClose = { viewModel.closeCompass() })
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item { Text("EAM Builder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }

        // Live GPS row
        item {
            val gpsText = gpsLocation?.let {
                "GPS: ${LocationHelper.formatLocation(it, settings.defaultGpsFormat)}"
            } ?: "GPS: waiting for signal..."
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(gpsText, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                if (gpsLocation != null) {
                    OutlinedButton(onClick = {
                        location = LocationHelper.formatLocation(gpsLocation!!, settings.defaultGpsFormat)
                    }) { Text("Use GPS") }
                }
            }
        }

        // Send target selector
        item {
            SendTargetSelector(
                groups = groups,
                contacts = contacts,
                target = sendTarget,
                onTargetChange = { viewModel.setSendTarget(it) }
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

        item {
            OutlinedTextField(commsMethod, { commsMethod = it },
                label = { Text("Line 9: Comms Method") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Live preview
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text("Live EAM Preview", modifier = Modifier.padding(start = 12.dp, top = 12.dp), fontWeight = FontWeight.Bold)
                Text(body, modifier = Modifier.padding(12.dp), fontFamily = FontFamily.Monospace)
            }
        }

        // --- Primary action ---
        item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }

        item {
            Button(
                onClick = { viewModel.sendEam(body) },
                enabled = sendTarget !is SendTarget.None,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Send EAM") }
        }

        // --- Secondary actions ---
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { copyToClipboard(context, "CAG-EAM", body) },
                    modifier = Modifier.weight(1f)
                ) { Text("Copy EAM") }
                OutlinedButton(
                    onClick = {
                        callsign = settings.defaultCallsign
                        location = ""; people = ""; defenseCapable = ""
                        commsMethod = settings.defaultCommsMethod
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

        // --- Tools ---
        item {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { viewModel.speakEam(body) },
                    enabled = ttsReady,
                    modifier = Modifier.weight(1f)
                ) { Text("Speak") }
                OutlinedButton(
                    onClick = { viewModel.openCompass() },
                    modifier = Modifier.weight(1f)
                ) { Text("Compass") }
                OutlinedButton(
                    onClick = { viewModel.openMap() },
                    modifier = Modifier.weight(1f)
                ) { Text("Map") }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(status, style = MaterialTheme.typography.bodySmall)
        }
    }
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
    commsMethod: String
): String = """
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
9. Comms Method: $commsMethod
""".trimIndent()
