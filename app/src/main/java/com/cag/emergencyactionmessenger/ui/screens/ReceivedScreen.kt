package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.data.ReceiveChannel
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.MessageCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReceivedScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val messages by viewModel.received.collectAsState()
    val status by viewModel.status.collectAsState()
    val fmt = remember { SimpleDateFormat("MM/dd/yy HH:mm", Locale.US) }
    var pasteExpanded by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item { Text("Received EAMs", fontWeight = FontWeight.Bold) }

        // Paste-in section
        item {
            OutlinedButton(
                onClick = { pasteExpanded = !pasteExpanded; if (!pasteExpanded) pasteText = "" },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (pasteExpanded) "Cancel" else "Paste-In EAM (Manual)")
            }
        }
        if (pasteExpanded) {
            item {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("Paste EAM text here") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 12
                )
            }
            item {
                Button(
                    onClick = {
                        viewModel.pasteInEam(pasteText)
                        pasteText = ""
                        pasteExpanded = false
                    },
                    enabled = pasteText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Pasted EAM")
                }
            }
            item { Text(status) }
        }

        // Message list
        if (messages.isEmpty()) {
            item { Text("No received EAMs yet. Texts starting with CAG-EAM are captured automatically: SMS always, RCS and MMS once RCS & MMS Capture is on in Settings.") }
        }
        items(messages) { msg ->
            MessageCard(
                title = "${msg.senderName ?: msg.senderNumber} — EAM #${msg.eamNumber ?: "?"}",
                subtitle = "via ${ReceiveChannel.label(msg.receiveChannel)} · ${fmt.format(Date(msg.timestampMillis))}",
                body = msg.body
            )
        }
    }
}
