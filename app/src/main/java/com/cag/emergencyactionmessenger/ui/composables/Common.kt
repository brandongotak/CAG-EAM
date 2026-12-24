package com.cag.emergencyactionmessenger.ui.composables

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.cag.emergencyactionmessenger.util.ContactImporter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.data.ContactEntity
import com.cag.emergencyactionmessenger.data.ContactGroupEntity
import com.cag.emergencyactionmessenger.model.SendTarget

private val StatusRed    = Color(0xFFD32F2F)
private val StatusYellow = Color(0xFFF9A825)
private val StatusGreen  = Color(0xFF388E3C)

private fun statusColor(option: String) = when (option) {
    "Red"    -> StatusRed
    "Yellow" -> StatusYellow
    else     -> StatusGreen
}

@Composable
fun ColorChoice(label: String, selected: String, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Red", "Yellow", "Green").forEach { option ->
                val color = statusColor(option)
                val isSelected = selected == option
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelected(option) },
                    label = { Text(option, color = if (isSelected) Color.White else color) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = color,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
fun SegmentedChoice(label: String, options: List<String>, selected: String, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = selected == option,
                    onClick = { onSelected(option) },
                    label = { Text(option) }
                )
            }
        }
    }
}

@Composable
fun MessageCard(title: String, body: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun DeadEndButton(label: String, message: String, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { onMessage(message) }, modifier = modifier) {
        Text(label)
    }
}

/** GroupSelector is defined here so both GroupsScreen and SendTargetSelector can use it. */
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
                DropdownMenuItem(
                    text = { Text(group.name) },
                    onClick = { onSelect(group); expanded = false }
                )
            }
        }
    }
}

@Composable
fun SendTargetSelector(
    groups: List<ContactGroupEntity>,
    contacts: List<ContactEntity>,
    target: SendTarget,
    onTargetChange: (SendTarget) -> Unit,
    onPhoneContactPicked: (ContactEntity) -> Unit = { onTargetChange(SendTarget.Individual(it)) }
) {
    val context = LocalContext.current
    val phonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        val picked = ContactImporter.readPickedPhone(context, uri)
        if (picked != null) onPhoneContactPicked(picked)
        else Toast.makeText(context, "That contact has no phone number.", Toast.LENGTH_SHORT).show()
    }
    var mode by remember {
        mutableStateOf(
            when (target) {
                is SendTarget.Individual -> "Individual"
                is SendTarget.ManualNumber -> "Manual"
                else -> "Group"
            }
        )
    }
    var manualNumber by remember {
        mutableStateOf((target as? SendTarget.ManualNumber)?.phoneNumber ?: "")
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SegmentedChoice("Send To", listOf("Group", "Individual", "Manual"), mode) { newMode ->
            mode = newMode
            onTargetChange(SendTarget.None)
        }

        when (mode) {
            "Group" -> {
                val selectedId = (target as? SendTarget.Group)?.group?.id
                GroupSelector(groups, selectedId) { group ->
                    onTargetChange(if (group != null) SendTarget.Group(group) else SendTarget.None)
                }
            }
            "Individual" -> {
                var expanded by remember { mutableStateOf(false) }
                val selectedContact = (target as? SendTarget.Individual)?.contact
                Column {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedContact?.let { "${it.displayName} — ${it.phoneNumber}" } ?: "Select Contact")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Pick from phone contacts…", fontWeight = FontWeight.Bold) },
                            onClick = {
                                expanded = false
                                runCatching {
                                    phonePicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                                }.onFailure {
                                    Toast.makeText(context, "No contacts app found.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        contacts.forEach { contact ->
                            DropdownMenuItem(
                                text = { Text("${contact.displayName} — ${contact.phoneNumber}") },
                                onClick = { onTargetChange(SendTarget.Individual(contact)); expanded = false }
                            )
                        }
                    }
                }
            }
            "Manual" -> {
                OutlinedTextField(
                    value = manualNumber,
                    onValueChange = { manualNumber = it; onTargetChange(SendTarget.ManualNumber(it)) },
                    label = { Text("Phone number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
