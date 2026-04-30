package com.cag.emergencyactionmessenger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.cag.emergencyactionmessenger.data.ContactGroupEntity
import com.cag.emergencyactionmessenger.ui.AppViewModel

@Composable
fun GroupsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val groups by viewModel.groups.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val selectedGroupId by viewModel.selectedGroupId.collectAsState()
    val groupContacts by viewModel.selectedGroupContacts.collectAsState()
    var groupName by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Groups & Contacts", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(groupName, { groupName = it }, label = { Text("New group") }, modifier = Modifier.weight(1f))
            Button(onClick = { viewModel.addGroup(groupName); groupName = "" }) { Text("Add") }
        }
        GroupSelector(groups, selectedGroupId, viewModel::selectGroup)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(contactName, { contactName = it }, label = { Text("Name") }, modifier = Modifier.weight(1f))
            OutlinedTextField(contactNumber, { contactNumber = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
            Button(onClick = { viewModel.addManualContact(contactName, contactNumber); contactName = ""; contactNumber = "" }) { Text("Add") }
        }
        OutlinedButton(onClick = { viewModel.importPhoneContacts() }) { Text("Import Phone Contacts") }
        Text("Selected Group Members", fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.height(140.dp)) {
            items(groupContacts) { Text("${it.displayName} — ${it.phoneNumber}", modifier = Modifier.padding(4.dp)) }
        }
        Text("All Contacts: tap + to add to selected group", fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f)) {
            items(contacts) { contact ->
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${contact.displayName}\n${contact.phoneNumber}", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { viewModel.addSelectedContact(contact.id) }, enabled = selectedGroupId != null) { Text("+") }
                }
            }
        }
    }
}

@Composable
fun GroupSelector(groups: List<ContactGroupEntity>, selectedId: Long?, onSelect: (ContactGroupEntity?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(groups.firstOrNull { it.id == selectedId }?.name ?: "Select Group")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("None") }, onClick = { onSelect(null); expanded = false })
            groups.forEach { group ->
                DropdownMenuItem(text = { Text(group.name) }, onClick = { onSelect(group); expanded = false })
            }
        }
    }
}
