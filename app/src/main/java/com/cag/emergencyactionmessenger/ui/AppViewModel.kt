package com.cag.emergencyactionmessenger.ui

import android.app.Application
import android.content.Context
import android.os.Build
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
import com.cag.emergencyactionmessenger.data.CategorySummary
import com.cag.emergencyactionmessenger.data.ContactEntity
import com.cag.emergencyactionmessenger.data.ContactGroupEntity
import com.cag.emergencyactionmessenger.data.DashboardState
import com.cag.emergencyactionmessenger.data.EamContributor
import com.cag.emergencyactionmessenger.data.ReceivedMessageEntity
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.mesh.EamCompactCodec
import com.cag.emergencyactionmessenger.mesh.MeshtasticHelper
import com.cag.emergencyactionmessenger.model.SendTarget
import com.cag.emergencyactionmessenger.net.NetChannel
import com.cag.emergencyactionmessenger.util.ContactImporter
import com.cag.emergencyactionmessenger.util.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

    // --- Dashboard ---
    val dashboardState: StateFlow<DashboardState> = repository.receivedMessages
        .map { computeDashboard(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardState())

    private fun computeDashboard(messages: List<ReceivedMessageEntity>): DashboardState {
        val withStatus = messages.filter {
            it.securityStatus != null || it.securityCapability != null ||
            it.preparedness != null || it.medicalStatus != null ||
            it.mobilityStatus != null || it.commsStatus != null
        }
        if (withStatus.isEmpty()) return DashboardState()

        // Latest EAM per callsign (fall back to senderNumber for grouping key)
        val byCallsign = withStatus.groupBy { it.callsign?.takeIf(String::isNotBlank) ?: it.senderNumber }
        val latest = byCallsign.values.map { group ->
            group.sortedWith(compareByDescending<ReceivedMessageEntity> { it.eamNumber }
                .thenByDescending { it.timestampMillis }).first()
        }

        val categories = listOf(
            categoryFor("Security Status",    latest) { it.securityStatus },
            categoryFor("Security Capability",latest) { it.securityCapability },
            categoryFor("Preparedness",       latest) { it.preparedness },
            categoryFor("Medical Status",     latest) { it.medicalStatus },
            categoryFor("Mobility Status",    latest) { it.mobilityStatus },
            categoryFor("Comms Status",       latest) { it.commsStatus }
        )
        return DashboardState(
            categories = categories,
            totalEams = latest.size,
            lastUpdateMillis = latest.maxOfOrNull { it.timestampMillis }
        )
    }

    private fun categoryFor(
        label: String,
        rows: List<ReceivedMessageEntity>,
        extract: (ReceivedMessageEntity) -> String?
    ): CategorySummary {
        val contributors = rows.mapNotNull { row ->
            val v = extract(row) ?: return@mapNotNull null
            EamContributor(
                callsign = row.callsign?.takeIf(String::isNotBlank) ?: row.senderName ?: row.senderNumber,
                eamNumber = row.eamNumber,
                timestampMillis = row.timestampMillis,
                statusValue = v
            )
        }
        val avg = if (contributors.isEmpty()) 0f
                  else contributors.map { statusScore(it.statusValue) }.average().toFloat()
        return CategorySummary(
            label = label, percentage = avg,
            aggregateLabel = scoreLabel(avg),
            redCount      = contributors.count { it.statusValue == "Red" },
            yellowCount   = contributors.count { it.statusValue == "Yellow" },
            greenCount    = contributors.count { it.statusValue == "Green" },
            greenPlusCount= contributors.count { it.statusValue == "Green+" },
            contributors  = contributors
        )
    }

    private fun statusScore(v: String) = when (v) {
        "Green+" -> 100f; "Green" -> 75f; "Yellow" -> 50f; else -> 0f
    }

    private fun scoreLabel(pct: Float) = when {
        pct >= 85f -> "GREEN+"; pct >= 70f -> "GREEN"
        pct >= 50f -> "YELLOW"; pct >= 25f -> "ORANGE"
        else       -> "RED"
    }

    // --- Settings ---
    val settings: StateFlow<AppSettingsEntity> = repository.observeSettings()
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsEntity())

    fun saveSettings(
        callsign: String, gpsFormat: String, commsMethod: String,
        theme: String, meshChannel: Int, defaultLocation: String = ""
    ) {
        viewModelScope.launch {
            repository.saveSettings(
                settings.value.copy(
                    defaultCallsign = callsign,
                    defaultGpsFormat = gpsFormat,
                    defaultCommsMethod = commsMethod,
                    theme = theme,
                    meshtasticChannelIndex = meshChannel,
                    defaultLocation = defaultLocation
                )
            )
        }
    }

    data class Defaults(val callsign: String, val location: String, val commsMethod: String)
    fun getDefaults(): Defaults = settings.value.let {
        Defaults(it.defaultCallsign, it.defaultLocation, it.defaultCommsMethod)
    }

    // --- Group management ---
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
        nameReceivedSenders()
        status.value = if (added > 0) "Added $added new contacts." else "No new contacts — all already imported."
    }
    /** A contact picked from the phone on the Send screen: keep it in the app and send to it. */
    fun usePickedContact(contact: ContactEntity) = viewModelScope.launch {
        val saved = repository.savePickedContact(contact)
        setSendTarget(SendTarget.Individual(saved))
        nameReceivedSenders()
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

    // --- Send channel: "SMS" | "Mesh" | "Both" ---
    val sendChannel = MutableStateFlow("SMS")
    fun setSendChannel(channel: String) { sendChannel.value = channel }

    // --- Mesh connection ---
    val meshState: StateFlow<MeshtasticHelper.MeshState> = MeshtasticHelper.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MeshtasticHelper.MeshState.UNAVAILABLE)
    val meshRadioState: StateFlow<String> = MeshtasticHelper.radioState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "UNKNOWN")
    val meshConnected get() = meshState.value == MeshtasticHelper.MeshState.CONNECTED

    private var meshInitDone = false
    fun initMesh() {
        if (meshInitDone) return
        meshInitDone = true
        try { MeshtasticHelper.bind(getApplication()) } catch (_: Exception) {}
    }

    fun retryMesh() {
        try { MeshtasticHelper.rebind(getApplication()) } catch (_: Exception) {}
    }

    // --- Internet channel (CAG-EAM server) ---
    val netState: StateFlow<NetChannel.State> = NetChannel.state
    val sendViaNet = MutableStateFlow(false)
    fun setSendViaNet(enabled: Boolean) { sendViaNet.value = enabled }
    val netBusy = MutableStateFlow(false)

    init {
        NetChannel.load(application)
        // Catch up on anything missed while the app was closed, and repair a stale push token.
        viewModelScope.launch {
            runCatching { NetChannel.updatePushToken(getApplication()) }
            runCatching { NetChannel.sync(getApplication()) }
        }
        nameReceivedSenders()
    }

    /** Shows contact names on received EAMs that were saved with only a number. */
    private fun nameReceivedSenders() = viewModelScope.launch(Dispatchers.IO) {
        runCatching { repository.nameUnnamedSenders { ContactImporter.lookupName(getApplication(), it) } }
    }

    fun joinNetGroup(inviteCode: String, name: String) = viewModelScope.launch {
        if (inviteCode.isBlank()) { status.value = "Enter an invite code."; return@launch }
        val displayName = name.trim().ifBlank { settings.value.defaultCallsign.trim() }
        if (displayName.isBlank() && !netState.value.registered) {
            status.value = "Enter a name or set a default callsign first."; return@launch
        }
        netBusy.value = true
        status.value = "Joining internet group..."
        status.value = try {
            "Joined internet group \"${NetChannel.join(getApplication(), inviteCode.trim(), displayName)}\"."
        } catch (e: NetChannel.ApiException) {
            if (e.code == 403) "Invite code not recognised." else "Join failed: ${e.message}"
        } catch (e: Exception) {
            "Join failed: no connection to the server."
        }
        netBusy.value = false
    }

    fun leaveNetGroup(groupId: Long) = viewModelScope.launch {
        netBusy.value = true
        status.value = try {
            NetChannel.leave(getApplication(), groupId)
            "Left internet group."
        } catch (e: Exception) {
            "Could not leave group: ${e.message ?: "no connection"}"
        }
        netBusy.value = false
    }

    /** Group name + invite code currently shown as a QR code, or null when the dialog is closed. */
    val inviteQr = MutableStateFlow<Pair<String, String>?>(null)
    fun dismissInviteQr() { inviteQr.value = null }

    fun showInviteQr(group: NetChannel.NetGroup) = viewModelScope.launch {
        netBusy.value = true
        try {
            inviteQr.value = group.name to NetChannel.inviteCode(getApplication(), group.id)
        } catch (e: Exception) {
            status.value = "Could not load the invite: ${(e as? NetChannel.ApiException)?.message ?: "no connection to the server"}"
        }
        netBusy.value = false
    }

    fun setActiveNetGroup(groupId: Long) = NetChannel.setActiveGroup(getApplication(), groupId)

    fun syncNet() = viewModelScope.launch {
        status.value = try {
            val n = NetChannel.sync(getApplication()).size
            if (n > 0) "Received $n new EAM(s) from the server." else "Internet inbox is up to date."
        } catch (e: Exception) {
            "Sync failed: ${e.message ?: "no connection"}"
        }
    }

    // --- Status bar ---
    val status = MutableStateFlow("Ready")

    // --- Error dialog ---
    val errorDialog = MutableStateFlow<String?>(null)
    fun dismissError() { errorDialog.value = null }

    // --- Send EAM ---
    fun sendEam(body: String) = viewModelScope.launch {
        val app = getApplication<Application>()
        val ch = sendChannel.value
        val channelIndex = settings.value.meshtasticChannelIndex

        val hasTarget = sendTarget.value != SendTarget.None
        val usingMesh = ch == "Both" && meshConnected
        val netGroup = if (sendViaNet.value) netState.value.activeGroup else null

        // Need at least one channel ready to send
        if (!hasTarget && !usingMesh && netGroup == null) {
            status.value = if (ch == "Both") "Meshtastic not connected and no SMS target selected."
                           else "Select a send target before sending."
            return@launch
        }
        val results = mutableListOf<String>()

        // Reserve one EAM number for this send and reuse it across SMS + Mesh so a single
        // dual-channel send doesn't burn two numbers (was #1 SMS / #2 Mesh per click).
        val eamNumber = repository.reserveEamNumber()
        val numberedBody = body.replaceFirst("CAG-EAM", "CAG-EAM #$eamNumber")

        // SMS path — only runs when a target is selected
        if ((ch == "SMS" || ch == "Both") && hasTarget) {
            val telephony = app.getSystemService(TelephonyManager::class.java)
            if (telephony == null || telephony.simState != TelephonyManager.SIM_STATE_READY) {
                if (ch == "SMS" && netGroup == null) {
                    errorDialog.value = "No SIM card detected. A SIM card is required to send SMS messages."
                    return@launch
                }
                // SIM missing, but mesh and/or internet will still send below
                results += "SMS skipped: no SIM card."
            } else {
                @Suppress("DEPRECATION")
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    app.getSystemService(SmsManager::class.java)
                else
                    SmsManager.getDefault()
                if (smsManager != null) {
                    status.value = "Sending via SMS..."
                    val summary = when (val t = sendTarget.value) {
                        is SendTarget.Group -> repository.sendEamToGroup(t.group.id, eamNumber, numberedBody, smsManager)
                        is SendTarget.Individual -> repository.sendEamToIndividual(t.contact, eamNumber, numberedBody, smsManager)
                        is SendTarget.ManualNumber -> {
                            if (t.phoneNumber.isBlank()) { status.value = "Enter a phone number first."; return@launch }
                            repository.sendEamToManualNumber(t.phoneNumber, eamNumber, numberedBody, smsManager)
                        }
                        SendTarget.None -> return@launch
                    }
                    status.value = summary.message
                    results += summary.message
                }
            }
        }

        // Mesh path — broadcasts to the channel; no specific recipient needed
        if (usingMesh) {
            status.value = "Sending via Mesh..."
            val sent = MeshtasticHelper.send(EamCompactCodec.encode(numberedBody), channelIndex)
            repository.logMeshBroadcast(eamNumber, numberedBody, channelIndex, sent)
            status.value = when {
                !sent -> "Mesh send failed: ${MeshtasticHelper.lastError ?: "unknown error"}"
                MeshtasticHelper.lastError != null -> "EAM sent via Mesh (${MeshtasticHelper.lastError})"
                else -> "EAM sent via Mesh."
            }
            results += status.value
        }

        // Internet path — posts to the joined server group; the server pushes it to members
        if (netGroup != null) {
            status.value = "Sending via Internet..."
            val message = try {
                val r = NetChannel.send(app, netGroup.id, numberedBody, eamNumber)
                repository.logNetSend(eamNumber, numberedBody, netGroup.name, sent = true)
                "Internet: sent to ${r.recipients} member(s) of ${netGroup.name}" +
                    if (r.pushFailed > 0) " (${r.pushFailed} not notified)." else "."
            } catch (e: Exception) {
                val reason = (e as? NetChannel.ApiException)?.message ?: "no connection to the server"
                repository.logNetSend(eamNumber, numberedBody, netGroup.name, sent = false, error = reason)
                "Internet send failed: $reason"
            }
            results += message
        }

        // Show every channel's outcome, not just the last one to finish.
        if (results.size > 1) status.value = results.joinToString("\n")
        else if (results.size == 1) status.value = results[0]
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
        if (meshInitDone) try { MeshtasticHelper.unbind(getApplication()) } catch (_: Exception) {}
    }
}
