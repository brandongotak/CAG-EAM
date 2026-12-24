package com.cag.emergencyactionmessenger.data

import android.telephony.SmsManager
import com.cag.emergencyactionmessenger.mesh.EamCompactCodec
import com.cag.emergencyactionmessenger.mesh.MeshtasticHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Repository(private val dao: AppDao) {
    val contacts: Flow<List<ContactEntity>> = dao.observeContacts()
    val groups: Flow<List<ContactGroupEntity>> = dao.observeGroups()
    val sentMessages: Flow<List<SentMessageEntity>> = dao.observeSentMessages()
    val receivedMessages: Flow<List<ReceivedMessageEntity>> = dao.observeReceivedMessages()

    fun contactsForGroup(groupId: Long): Flow<List<ContactEntity>> = dao.observeContactsForGroup(groupId)
    fun observeSettings(): Flow<AppSettingsEntity?> = dao.observeSettings()
    fun observeReceivedWithLocation(): Flow<List<ReceivedMessageEntity>> = dao.observeReceivedWithLocation()

    suspend fun addManualContact(name: String, number: String) =
        dao.upsertContact(ContactEntity(displayName = name.trim(), phoneNumber = number.trim()))

    suspend fun importPhoneContacts(contacts: List<ContactEntity>): Int {
        val existing = dao.allContactsOnce().map { normalize(it.phoneNumber) }.toSet()
        val newOnly = contacts.filter { normalize(it.phoneNumber) !in existing }
        if (newOnly.isNotEmpty()) dao.upsertContacts(newOnly)
        return newOnly.size
    }
    /** Saves a contact picked from the phone, or returns the existing one with that number. */
    suspend fun savePickedContact(contact: ContactEntity): ContactEntity {
        val digits = normalize(contact.phoneNumber)
        dao.allContactsOnce().firstOrNull { digits.isNotEmpty() && normalize(it.phoneNumber) == digits }
            ?.let { return it }
        return contact.copy(id = dao.upsertContact(contact))
    }
    suspend fun addGroup(name: String) = dao.upsertGroup(ContactGroupEntity(name = name.trim()))
    suspend fun addToGroup(groupId: Long, contactId: Long) = dao.addMembership(GroupMembershipEntity(groupId, contactId))
    suspend fun removeFromGroup(groupId: Long, contactId: Long) = dao.removeMembership(groupId, contactId)
    suspend fun deleteGroup(groupId: Long) = dao.deleteGroup(groupId)
    suspend fun deleteContact(contactId: Long) = dao.deleteContact(contactId)

    suspend fun saveSettings(settings: AppSettingsEntity) = dao.upsertSettings(settings)

    suspend fun clearAllEams() {
        dao.clearSentMessages()
        dao.clearReceivedMessages()
        dao.upsertSettings((dao.settingsOnce() ?: AppSettingsEntity()).copy(nextEamNumber = 1))
    }

    suspend fun reserveEamNumber(): Long = dao.reserveNextEamNumber()

    suspend fun sendEamToGroup(groupId: Long, eamNumber: Long, body: String, smsManager: SmsManager): SendSummary {
        val recipients = dao.contactsForGroupOnce(groupId)
        if (recipients.isEmpty()) return SendSummary(0, 0, "Selected group is empty.")
        var ok = 0; var fail = 0
        recipients.forEachIndexed { index, contact ->
            val result = runCatching {
                val parts = smsManager.divideMessage(body)
                smsManager.sendMultipartTextMessage(contact.phoneNumber, null, parts, null, null)
            }
            if (result.isSuccess) ok++ else fail++
            dao.insertSentMessage(
                SentMessageEntity(
                    eamNumber = eamNumber, groupId = groupId,
                    recipientName = contact.displayName, recipientNumber = contact.phoneNumber,
                    body = body, status = if (result.isSuccess) "SENT" else "FAILED",
                    error = result.exceptionOrNull()?.message
                )
            )
            if (index < recipients.lastIndex) delay(750)
        }
        return SendSummary(ok, fail, "EAM #$eamNumber sent: $ok succeeded, $fail failed.")
    }

    suspend fun sendEamToIndividual(contact: ContactEntity, eamNumber: Long, body: String, smsManager: SmsManager): SendSummary {
        val result = runCatching {
            val parts = smsManager.divideMessage(body)
            smsManager.sendMultipartTextMessage(contact.phoneNumber, null, parts, null, null)
        }
        dao.insertSentMessage(
            SentMessageEntity(
                eamNumber = eamNumber, groupId = null,
                recipientName = contact.displayName, recipientNumber = contact.phoneNumber,
                body = body, status = if (result.isSuccess) "SENT" else "FAILED",
                error = result.exceptionOrNull()?.message
            )
        )
        return SendSummary(
            if (result.isSuccess) 1 else 0, if (result.isSuccess) 0 else 1,
            "EAM #$eamNumber to ${contact.displayName}: ${if (result.isSuccess) "sent." else "FAILED."}"
        )
    }

    suspend fun sendEamToManualNumber(number: String, eamNumber: Long, body: String, smsManager: SmsManager): SendSummary {
        val result = runCatching {
            val parts = smsManager.divideMessage(body)
            smsManager.sendMultipartTextMessage(number, null, parts, null, null)
        }
        dao.insertSentMessage(
            SentMessageEntity(
                eamNumber = eamNumber, groupId = null,
                recipientName = number, recipientNumber = number,
                body = body, status = if (result.isSuccess) "SENT" else "FAILED",
                error = result.exceptionOrNull()?.message
            )
        )
        return SendSummary(
            if (result.isSuccess) 1 else 0, if (result.isSuccess) 0 else 1,
            "EAM #$eamNumber to $number: ${if (result.isSuccess) "sent." else "FAILED."}"
        )
    }

    // --- Mesh broadcast (no specific recipient) ---

    suspend fun logMeshBroadcast(eamNumber: Long, body: String, channelIndex: Int, sent: Boolean) {
        dao.insertSentMessage(SentMessageEntity(
            eamNumber = eamNumber, groupId = null,
            recipientName = "Mesh ch$channelIndex broadcast",
            recipientNumber = "^all",
            body = body, sendChannel = "Mesh",
            status = if (sent) "SENT" else "FAILED"
        ))
    }

    // --- Internet channel (CAG-EAM server) ---

    suspend fun logNetSend(eamNumber: Long, body: String, groupName: String, sent: Boolean, error: String? = null) {
        dao.insertSentMessage(SentMessageEntity(
            eamNumber = eamNumber, groupId = null,
            recipientName = "Internet: $groupName",
            recipientNumber = "net",
            body = body, sendChannel = "Net",
            status = if (sent) "SENT" else "FAILED",
            error = error
        ))
    }

    /** Stores an EAM received from the server. Returns false if the body is not an EAM. */
    suspend fun recordIncomingNet(senderId: Long, senderName: String, body: String, timestampMillis: Long): Boolean {
        if (!body.trimStart().startsWith("CAG-EAM", ignoreCase = true)) return false
        val number = Regex("CAG-EAM\\s*#(\\d+)", RegexOption.IGNORE_CASE)
            .find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val (lat, lon) = parseLatLon(body)
        val fields = parseEamFields(body)
        dao.insertReceivedMessage(
            ReceivedMessageEntity(
                eamNumber = number, senderNumber = "net:$senderId",
                senderName = senderName,
                body = body, timestampMillis = timestampMillis,
                latitude = lat, longitude = lon,
                callsign = fields.callsign,
                securityStatus = fields.securityStatus,
                securityCapability = fields.securityCapability,
                preparedness = fields.preparedness,
                medicalStatus = fields.medicalStatus,
                mobilityStatus = fields.mobilityStatus,
                commsStatus = fields.commsStatus,
                receiveChannel = ReceiveChannel.INTERNET
            )
        )
        return true
    }

    // --- Mesh send variants (targeted — kept for potential future use) ---

    suspend fun sendEamToGroupViaMesh(groupId: Long, eamNumber: Long, body: String, channelIndex: Int): SendSummary {
        val recipients = dao.contactsForGroupOnce(groupId)
        if (recipients.isEmpty()) return SendSummary(0, 0, "Selected group is empty.")
        val ok = if (MeshtasticHelper.send(EamCompactCodec.encode(body), channelIndex)) recipients.size else 0
        val fail = recipients.size - ok
        // Log one entry per recipient so Sent log mirrors the SMS experience
        recipients.forEach { contact ->
            dao.insertSentMessage(SentMessageEntity(
                eamNumber = eamNumber, groupId = groupId,
                recipientName = contact.displayName, recipientNumber = contact.phoneNumber,
                body = body, sendChannel = "Mesh",
                status = if (ok > 0) "SENT" else "FAILED"
            ))
        }
        return SendSummary(ok, fail, "EAM #$eamNumber sent via Mesh: ${if (ok > 0) "delivered to radio." else "FAILED — no mesh connection."}")
    }

    suspend fun sendEamToIndividualViaMesh(contact: ContactEntity, eamNumber: Long, body: String, channelIndex: Int): SendSummary {
        val sent = MeshtasticHelper.send(EamCompactCodec.encode(body), channelIndex)
        dao.insertSentMessage(SentMessageEntity(
            eamNumber = eamNumber, groupId = null,
            recipientName = contact.displayName, recipientNumber = contact.phoneNumber,
            body = body, sendChannel = "Mesh",
            status = if (sent) "SENT" else "FAILED"
        ))
        return SendSummary(
            if (sent) 1 else 0, if (sent) 0 else 1,
            "EAM #$eamNumber to ${contact.displayName} via Mesh: ${if (sent) "delivered to radio." else "FAILED."}"
        )
    }

    suspend fun sendEamToManualViaMesh(address: String, eamNumber: Long, body: String, channelIndex: Int): SendSummary {
        val sent = MeshtasticHelper.send(EamCompactCodec.encode(body), channelIndex)
        dao.insertSentMessage(SentMessageEntity(
            eamNumber = eamNumber, groupId = null,
            recipientName = address, recipientNumber = address,
            body = body, sendChannel = "Mesh",
            status = if (sent) "SENT" else "FAILED"
        ))
        return SendSummary(
            if (sent) 1 else 0, if (sent) 0 else 1,
            "EAM #$eamNumber via Mesh: ${if (sent) "delivered to radio." else "FAILED."}"
        )
    }

    suspend fun pasteInEam(body: String): Boolean {
        if (!body.trimStart().startsWith("CAG-EAM", ignoreCase = true)) return false
        val number = Regex("CAG-EAM\\s*#(\\d+)", RegexOption.IGNORE_CASE)
            .find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val (lat, lon) = parseLatLon(body)
        val fields = parseEamFields(body)
        dao.insertReceivedMessage(
            ReceivedMessageEntity(
                eamNumber = number,
                senderNumber = "MANUAL_PASTE",
                senderName = "Pasted",
                body = body.trim(),
                latitude = lat,
                longitude = lon,
                callsign = fields.callsign,
                securityStatus = fields.securityStatus,
                securityCapability = fields.securityCapability,
                preparedness = fields.preparedness,
                medicalStatus = fields.medicalStatus,
                mobilityStatus = fields.mobilityStatus,
                commsStatus = fields.commsStatus,
                receiveChannel = ReceiveChannel.PASTED
            )
        )
        return true
    }

    /**
     * Stores an EAM that arrived as a text message, by SMS or read from a messaging app's
     * notification (RCS/MMS). Both paths can see the same message, so a body already received
     * within [dedupWindowMillis] is skipped. Returns true if a new EAM was stored.
     */
    suspend fun recordIncomingIfEam(
        sender: String,
        body: String,
        senderName: String? = null,
        dedupWindowMillis: Long = SMS_DEDUP_WINDOW_MS,
        channel: String = ReceiveChannel.SMS
    ): Boolean = incomingLock.withLock {
        if (!body.trimStart().startsWith("CAG-EAM", ignoreCase = true)) return false
        val key = dedupKey(body)
        val since = System.currentTimeMillis() - dedupWindowMillis
        if (dao.receivedBodiesSince(since).any { dedupKey(it) == key }) return false
        val contacts = dao.allContactsOnce()
        val senderDigits = normalize(sender)
        val known = contacts.firstOrNull { senderDigits.isNotEmpty() && normalize(it.phoneNumber) == senderDigits }
            ?: senderName?.let { name -> contacts.firstOrNull { it.displayName.equals(name.trim(), ignoreCase = true) } }
        storeIncomingText(sender, body, known?.displayName ?: senderName ?: sender, channel)
        return true
    }

    /**
     * Gives a name to received EAMs that show only the sender's number, using the app's
     * contacts first and then [lookup] (the phone's contacts). Returns how many senders got one.
     */
    suspend fun nameUnnamedSenders(lookup: (String) -> String?): Int {
        val contacts = dao.allContactsOnce()
        var named = 0
        for (number in dao.unnamedReceivedSenders()) {
            val digits = normalize(number)
            val name = contacts.firstOrNull { digits.isNotEmpty() && normalize(it.phoneNumber) == digits }?.displayName
                ?: lookup(number) ?: continue
            dao.nameReceivedSender(number, name)
            named++
        }
        return named
    }

    private suspend fun storeIncomingText(sender: String, body: String, displayName: String, channel: String) {
        val number = Regex("CAG-EAM\\s*#(\\d+)", RegexOption.IGNORE_CASE)
            .find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val (lat, lon) = parseLatLon(body)
        val fields = parseEamFields(body)
        dao.insertReceivedMessage(
            ReceivedMessageEntity(
                eamNumber = number, senderNumber = sender,
                senderName = displayName,
                body = body, latitude = lat, longitude = lon,
                callsign = fields.callsign,
                securityStatus = fields.securityStatus,
                securityCapability = fields.securityCapability,
                preparedness = fields.preparedness,
                medicalStatus = fields.medicalStatus,
                mobilityStatus = fields.mobilityStatus,
                commsStatus = fields.commsStatus,
                receiveChannel = channel
            )
        )
    }

    private data class EamFields(
        val callsign: String?,
        val securityStatus: String?,
        val securityCapability: String?,
        val preparedness: String?,
        val medicalStatus: String?,
        val mobilityStatus: String?,
        val commsStatus: String?
    )

    private fun parseEamFields(body: String): EamFields {
        fun field(pattern: String): String? {
            val raw = Regex(pattern, RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.getOrNull(1)?.trim() ?: return null
            return when (raw.lowercase()) {
                "red" -> "Red"; "yellow" -> "Yellow"
                "green" -> "Green"; "green+" -> "Green+"
                else -> null
            }
        }
        return EamFields(
            callsign = Regex("""(?i)Callsign:[ \t]*(.+)""").find(body)?.groupValues?.getOrNull(1)?.trim(),
            securityStatus    = field("""3\.\s*Security Status:[ \t]*(.+)"""),
            securityCapability = field("""4\.\s*Security Capability:[ \t]*(.+)"""),
            preparedness      = field("""5\.\s*Preparedness Status:[ \t]*(.+)"""),
            medicalStatus     = field("""6\.\s*Medical Status:[ \t]*(.+)"""),
            mobilityStatus    = field("""7\.\s*Mobility Status:[ \t]*(.+)"""),
            commsStatus       = field("""8\.\s*Comms Status:[ \t]*(.+)""")
        )
    }

    /** Extracts decimal lat/lon from "1. Location: 38.897, -77.036" lines. Returns null pair if not found. */
    private fun parseLatLon(body: String): Pair<Double?, Double?> {
        val match = Regex(
            """1\.\s*Location:\s*([-+]?\d{1,3}\.\d+)\s*,\s*([-+]?\d{1,3}\.\d+)"""
        ).find(body) ?: return Pair(null, null)
        val lat = match.groupValues[1].toDoubleOrNull() ?: return Pair(null, null)
        val lon = match.groupValues[2].toDoubleOrNull() ?: return Pair(null, null)
        return if (lat in -90.0..90.0 && lon in -180.0..180.0) Pair(lat, lon) else Pair(null, null)
    }

    private fun normalize(value: String): String = value.filter { it.isDigit() }.takeLast(10)

    /** Whitespace-insensitive form of a body, so SMS and notification copies compare equal. */
    private fun dedupKey(body: String): String = body.replace(Regex("\\s+"), " ").trim().lowercase()

    companion object {
        /** SMS and notification copies of one message arrive within seconds of each other. */
        const val SMS_DEDUP_WINDOW_MS = 10 * 60 * 1000L
        /** Messaging apps repost unread messages in later notifications, so look back further. */
        const val NOTIFICATION_DEDUP_WINDOW_MS = 24 * 60 * 60 * 1000L

        /** Serializes incoming text EAMs across receiver instances so duplicates are caught. */
        private val incomingLock = Mutex()
    }
}

data class SendSummary(val success: Int, val failed: Int, val message: String)
