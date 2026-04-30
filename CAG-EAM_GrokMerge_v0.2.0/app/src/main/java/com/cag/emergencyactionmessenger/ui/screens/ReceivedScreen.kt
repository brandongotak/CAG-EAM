package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.MessageCard

@Composable
fun ReceivedScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val messages by viewModel.received.collectAsState()
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item { Text("Received EAMs", fontWeight = FontWeight.Bold) }
        if (messages.isEmpty()) {
            item { Text("No received EAMs yet. Only SMS messages starting with CAG-EAM are captured.") }
        }
        items(messages) { msg ->
            MessageCard("${msg.senderName ?: msg.senderNumber} — EAM #${msg.eamNumber ?: "?"}", msg.body)
        }
    }
}
