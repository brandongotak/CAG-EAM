package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.ui.AppViewModel
import com.cag.emergencyactionmessenger.ui.composables.GroupSelector

@Composable
fun GroupsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val groups by viewModel.groups.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val selectedGroupId by viewModel.selectedGroupId.collectAsState()
    val groupContacts by viewModel.selectedGroupContacts.collectAsState()
    var groupName by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteName by remember { mutableStateOf("") }

    // Confirm-delete dialog
    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete Contact") },
            text = { Text("Remove \"$pendingDeleteName\" from all groups and contacts?") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteContact(id); pendingDeleteId = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item { Text("Groups & Contacts", fontWeight = FontWeight.Bold) }

        // New group
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    groupName, { groupName = it },
                    label = { Text("New group") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { viewModel.addGroup(groupName); groupName = "" }) { Text("Add") }
            }
        }

        item { GroupSelector(groups, selectedGroupId, viewModel::selectGroup) }

        // Add contact manually
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(contactName, { contactName = it }, label = { Text("Name") }, modifier = Modifier.weight(1f))
                OutlinedTextField(contactNumber, { contactNumber = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
                Button(onClick = {
                    viewModel.addManualContact(contactName, contactNumber)
                    contactName = ""; contactNumber = ""
                }) { Text("Add") }
            }
        }

        item {
            OutlinedButton(onClick = { viewModel.importPhoneContacts() }, modifier = Modifier.fillMaxWidth()) {
                Text("Import Phone Contacts")
            }
        }

        item { HorizontalDivider() }
        item { Text("Selected Group Members (${groupContacts.size})", fontWeight = FontWeight.Bold) }

        if (groupContacts.isEmpty()) {
            item { Text("No members yet — select a group and tap + on a contact below.") }
        }
        items(groupContacts) { contact ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${contact.displayName} — ${contact.phoneNumber}", modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { viewModel.removeSelectedContact(contact.id) },
                    enabled = selectedGroupId != null
                ) { Text("−") }
            }
        }

        item { HorizontalDivider() }
        item { Text("All Contacts (${contacts.size}) — tap + to add to selected group", fontWeight = FontWeight.Bold) }

        if (contacts.isEmpty()) {
            item { Text("No contacts yet. Add one above or import from your phone.") }
        }
        items(contacts) { contact ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${contact.displayName}\n${contact.phoneNumber}", modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { viewModel.addSelectedContact(contact.id) },
                    enabled = selectedGroupId != null
                ) { Text("+") }
                OutlinedButton(
                    onClick = {
                        pendingDeleteId = contact.id
                        pendingDeleteName = contact.displayName
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("✕") }
            }
        }
    }
}
