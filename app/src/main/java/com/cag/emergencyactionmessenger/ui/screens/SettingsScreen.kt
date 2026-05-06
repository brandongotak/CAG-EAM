package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.BuildConfig
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.SegmentedChoice

@Composable
fun SettingsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val settings by viewModel.settings.collectAsState()
    val status by viewModel.status.collectAsState()

    var callsign by remember(settings.defaultCallsign) { mutableStateOf(settings.defaultCallsign) }
    var gpsFormat by remember(settings.defaultGpsFormat) { mutableStateOf(settings.defaultGpsFormat) }
    var defaultLocation by remember(settings.defaultLocation) { mutableStateOf(settings.defaultLocation) }
    var commsMethod by remember(settings.defaultCommsMethod) { mutableStateOf(settings.defaultCommsMethod) }
    var theme by remember(settings.theme) { mutableStateOf(settings.theme) }
    var meshChannel by remember(settings.meshtasticChannelIndex) { mutableStateOf(settings.meshtasticChannelIndex.toString()) }
    var showClearDialog by remember { mutableStateOf(false) }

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
