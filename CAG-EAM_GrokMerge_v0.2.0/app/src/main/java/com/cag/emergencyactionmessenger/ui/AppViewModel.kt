package com.cag.emergencyactionmessenger.ui

import android.app.Application
import android.telephony.SmsManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.ContactEntity
import com.cag.emergencyactionmessenger.data.ContactGroupEntity
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.util.ContactImporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = Repository(AppDatabase.get(application).dao())

    val groups = repository.groups.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val contacts = repository.contacts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sent = repository.sentMessages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val received = repository.receivedMessages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedGroupId = MutableStateFlow<Long?>(null)
    val selectedGroupContacts: StateFlow<List<ContactEntity>> = selectedGroupId.flatMapLatest { id ->
        if (id == null) kotlinx.coroutines.flow.flowOf(emptyList()) else repository.contactsForGroup(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val status = MutableStateFlow("Ready")

    fun selectGroup(group: ContactGroupEntity?) { selectedGroupId.value = group?.id }
    fun addGroup(name: String) = viewModelScope.launch { if (name.isNotBlank()) repository.addGroup(name) }
    fun addManualContact(name: String, number: String) = viewModelScope.launch { if (name.isNotBlank() && number.isNotBlank()) repository.addManualContact(name, number) }
    fun importPhoneContacts() = viewModelScope.launch {
        val imported = ContactImporter.readPhoneContacts(getApplication())
        repository.importPhoneContacts(imported)
        status.value = "Imported ${imported.size} phone contacts."
    }
    fun addSelectedContact(contactId: Long) = viewModelScope.launch { selectedGroupId.value?.let { repository.addToGroup(it, contactId) } }
    fun deleteGroup(id: Long) = viewModelScope.launch { repository.deleteGroup(id) }
    fun deleteContact(id: Long) = viewModelScope.launch { repository.deleteContact(id) }

    fun sendEam(body: String) = viewModelScope.launch {
        val groupId = selectedGroupId.value
        if (groupId == null) {
            status.value = "Select a group before sending."
            return@launch
        }
        status.value = "Sending EAM..."
        val smsManager = getApplication<Application>().getSystemService(SmsManager::class.java)
        val summary = repository.sendEamToGroup(groupId, body, smsManager)
        status.value = summary.message
    }
}
