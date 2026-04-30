package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
    var commsMethod by remember(settings.defaultCommsMethod) { mutableStateOf(settings.defaultCommsMethod) }
    var theme by remember(settings.theme) { mutableStateOf(settings.theme) }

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
                options = listOf("Decimal Degrees", "Deg/Min/Sec"),
                selected = gpsFormat,
                onSelected = { gpsFormat = it }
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
                onClick = { viewModel.saveSettings(callsign, gpsFormat, commsMethod, theme) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Settings")
            }
        }
        item { Text(status) }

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
