package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.cag.emergencyactionmessenger.ui.composables.copyToClipboard

@Composable
fun SendEamScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val groups by viewModel.groups.collectAsState()
    val selectedGroupId by viewModel.selectedGroupId.collectAsState()
    val groupContacts by viewModel.selectedGroupContacts.collectAsState()
    val status by viewModel.status.collectAsState()
    val context = LocalContext.current

    var callsign by remember { mutableStateOf("") }
    var locationMode by remember { mutableStateOf("Manual/Grid/Address") }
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

    val body = buildEamBody(
        callsign = callsign,
        location = location,
        people = people,
        defenseCapable = defenseCapable,
        securityStatus = securityStatus,
        securityCapability = securityCapability,
        preparedness = preparedness,
        medical = medical,
        mobility = mobility,
        commsStatus = commsStatus,
        commsMethod = commsMethod
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item { Text("EAM Builder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item { GroupSelector(groups, selectedGroupId, viewModel::selectGroup) }
        item { Text("Recipients in selected group: ${groupContacts.size}") }

        item { OutlinedTextField(callsign, { callsign = it }, label = { Text("Callsign") }, modifier = Modifier.fillMaxWidth()) }
        item { SegmentedChoice("Location Source", listOf("GPS", "Manual/Grid/Address"), locationMode) { locationMode = it } }
        item { OutlinedTextField(location, { location = it }, label = { Text(if (locationMode == "GPS") "GPS coordinates" else "Manual grid/address location") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(people, { people = it }, label = { Text("Line 2: Total people") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(defenseCapable, { defenseCapable = it }, label = { Text("Line 2: Defense capable") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()) }
        item { ColorChoice("Line 3: Security Status", securityStatus) { securityStatus = it } }
        item { ColorChoice("Line 4: Security Capability", securityCapability) { securityCapability = it } }
        item { ColorChoice("Line 5: Preparedness Status", preparedness) { preparedness = it } }
        item { ColorChoice("Line 6: Medical Status", medical) { medical = it } }
        item { ColorChoice("Line 7: Mobility Status", mobility) { mobility = it } }
        item { ColorChoice("Line 8: Comms Status", commsStatus) { commsStatus = it } }
        item { OutlinedTextField(commsMethod, { commsMethod = it }, label = { Text("Line 9: Comms Method") }, modifier = Modifier.fillMaxWidth()) }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text("Live EAM Preview", modifier = Modifier.padding(start = 12.dp, top = 12.dp), fontWeight = FontWeight.Bold)
                Text(body, modifier = Modifier.padding(12.dp), fontFamily = FontFamily.Monospace)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.sendEam(body) },
                    enabled = selectedGroupId != null,
                    modifier = Modifier.weight(1f)
                ) { Text("Send EAM") }
                OutlinedButton(onClick = { copyToClipboard(context, "CAG-EAM", body) }, modifier = Modifier.weight(1f)) { Text("Copy") }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = {
                    callsign = ""; location = ""; people = ""; defenseCapable = ""; commsMethod = ""
                    securityStatus = "Green"; securityCapability = "Green"; preparedness = "Green"; medical = "Green"; mobility = "Green"; commsStatus = "Yellow"
                    viewModel.status.value = "EAM form cleared."
                }, modifier = Modifier.weight(1f)) { Text("Clear") }
                DeadEndButton("Speak", "Speak EAM button scaffold only.", { viewModel.status.value = it }, modifier = Modifier.weight(1f))
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DeadEndButton("Compass", "Compass button scaffold only.", { viewModel.status.value = it }, modifier = Modifier.weight(1f))
                DeadEndButton("Map", "Map button scaffold only.", { viewModel.status.value = it }, modifier = Modifier.weight(1f))
            }
        }

        item { Text(status) }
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
