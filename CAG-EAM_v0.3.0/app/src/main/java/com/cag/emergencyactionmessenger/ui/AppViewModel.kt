package com.cag.emergencyactionmessenger.ui

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.telephony.TelephonyManager
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.AppSettingsEntity
import com.cag.emergencyactionmessenger.data.ContactEntity
import com.cag.emergencyactionmessenger.data.ContactGroupEntity
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.model.SendTarget
import com.cag.emergencyactionmessenger.util.ContactImporter
import com.cag.emergencyactionmessenger.util.LocationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = Repository(AppDatabase.get(application).dao())

    // --- Core data ---
    val groups = repository.groups.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val contacts = repository.contacts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sent = repository.sentMessages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val received = repository.receivedMessages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val receivedWithLocation = repository.observeReceivedWithLocation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Settings ---
    val settings: StateFlow<AppSettingsEntity> = repository.observeSettings()
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsEntity())

    fun saveSettings(callsign: String, gpsFormat: String, commsMethod: String, theme: String) {
        viewModelScope.launch {
            repository.saveSettings(
                settings.value.copy(
                    defaultCallsign = callsign,
                    defaultGpsFormat = gpsFormat,
                    defaultCommsMethod = commsMethod,
                    theme = theme
                )
            )
        }
    }

    // --- Group management (used by GroupsScreen contact management UI) ---
    val selectedGroupId = MutableStateFlow<Long?>(null)
    val selectedGroupContacts: StateFlow<List<ContactEntity>> = selectedGroupId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.contactsForGroup(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectGroup(group: ContactGroupEntity?) { selectedGroupId.value = group?.id }
    fun addGroup(name: String) = viewModelScope.launch { if (name.isNotBlank()) repository.addGroup(name) }
    fun addManualContact(name: String, number: String) = viewModelScope.launch {
        if (name.isNotBlank() && number.isNotBlank()) repository.addManualContact(name, number)
    }
    fun importPhoneContacts() = viewModelScope.launch {
        val fromPhone = ContactImporter.readPhoneContacts(getApplication())
        val added = repository.importPhoneContacts(fromPhone)
        status.value = if (added > 0) "Added $added new contacts." else "No new contacts — all already imported."
    }
    fun addSelectedContact(contactId: Long) = viewModelScope.launch {
        selectedGroupId.value?.let { repository.addToGroup(it, contactId) }
    }
    fun removeSelectedContact(contactId: Long) = viewModelScope.launch {
        selectedGroupId.value?.let { repository.removeFromGroup(it, contactId) }
    }
    fun deleteGroup(id: Long) = viewModelScope.launch { repository.deleteGroup(id) }
    fun deleteContact(id: Long) = viewModelScope.launch { repository.deleteContact(id) }

    // --- Send target ---
    val sendTarget = MutableStateFlow<SendTarget>(SendTarget.None)
    fun setSendTarget(target: SendTarget) { sendTarget.value = target }

    // --- Status bar ---
    val status = MutableStateFlow("Ready")

    // --- Error dialog ---
    val errorDialog = MutableStateFlow<String?>(null)
    fun dismissError() { errorDialog.value = null }

    // --- Send EAM ---
    fun sendEam(body: String) = viewModelScope.launch {
        val app = getApplication<Application>()

        // Pre-check: SIM availability
        val telephony = app.getSystemService(TelephonyManager::class.java)
        if (telephony == null || telephony.simState != TelephonyManager.SIM_STATE_READY) {
            errorDialog.value = "No SIM card detected. A SIM card is required to send SMS messages."
            return@launch
        }

        val smsManager = app.getSystemService(SmsManager::class.java)
        if (smsManager == null) {
            errorDialog.value = "SMS service is unavailable on this device."
            return@launch
        }

        status.value = "Sending EAM..."
        val summary = when (val t = sendTarget.value) {
            is SendTarget.Group -> repository.sendEamToGroup(t.group.id, body, smsManager)
            is SendTarget.Individual -> repository.sendEamToIndividual(t.contact, body, smsManager)
            is SendTarget.ManualNumber -> {
                if (t.phoneNumber.isBlank()) { status.value = "Enter a phone number first."; return@launch }
                repository.sendEamToManualNumber(t.phoneNumber, body, smsManager)
            }
            SendTarget.None -> { status.value = "Select a send target before sending."; return@launch }
        }
        status.value = summary.message
    }

    // --- Clear all EAMs ---
    fun clearAllEams() = viewModelScope.launch {
        repository.clearAllEams()
        status.value = "All EAMs cleared and counter reset."
    }

    // --- Paste-in EAM ---
    fun pasteInEam(text: String) = viewModelScope.launch {
        val saved = repository.pasteInEam(text)
        status.value = if (saved) "Pasted EAM saved to Received." else "Text must start with CAG-EAM to save."
    }

    // --- GPS / Location ---
    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()
    private var locationJob: Job? = null

    fun startLocationUpdates() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            LocationHelper.locationFlow(getApplication())
                .catch { /* location permission denied or GPS off */ }
                .collect { _location.value = it }
        }
    }

    fun stopLocationUpdates() {
        locationJob?.cancel()
        locationJob = null
    }

    // --- Text-to-Speech ---
    private var tts: TextToSpeech? = null
    val ttsReady = MutableStateFlow(false)

    fun initTts() {
        if (tts != null) return
        tts = TextToSpeech(getApplication()) { result ->
            ttsReady.value = (result == TextToSpeech.SUCCESS)
            if (result == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }
    }

    fun speakEam(text: String) {
        if (!ttsReady.value) { status.value = "TTS not ready yet."; return }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "eam_utterance")
        status.value = "Speaking EAM..."
    }

    fun stopSpeaking() { tts?.stop() }

    // --- Compass ---
    private val _bearing = MutableStateFlow<Float?>(null)
    val bearing: StateFlow<Float?> = _bearing.asStateFlow()
    private val _showCompass = MutableStateFlow(false)
    val showCompass: StateFlow<Boolean> = _showCompass.asStateFlow()

    private var sensorMgr: SensorManager? = null
    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
            val rotMatrix = FloatArray(9)
            SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
            val orientation = FloatArray(3)
            SensorManager.getOrientation(rotMatrix, orientation)
            val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
            _bearing.value = if (deg < 0) deg + 360f else deg
        }
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
    }

    fun openCompass() {
        val app = getApplication<Application>()
        sensorMgr = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotVector = sensorMgr!!.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotVector != null) {
            sensorMgr!!.registerListener(sensorListener, rotVector, SensorManager.SENSOR_DELAY_UI)
            _showCompass.value = true
        } else {
            status.value = "Compass sensor not available on this device."
            sensorMgr = null
        }
    }

    fun closeCompass() {
        _showCompass.value = false
        sensorMgr?.unregisterListener(sensorListener)
        sensorMgr = null
        _bearing.value = null
    }

    // --- Map ---
    val showMap = MutableStateFlow(false)
    fun openMap() { showMap.value = true }
    fun closeMap() { showMap.value = false }

    override fun onCleared() {
        super.onCleared()
        tts?.shutdown()
        locationJob?.cancel()
        sensorMgr?.unregisterListener(sensorListener)
    }
}
