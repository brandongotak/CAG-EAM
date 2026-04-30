package com.cag.emergencyactionmessenger.data

import android.telephony.SmsManager
import android.telephony.TelephonyManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

class Repository(private val dao: AppDao) {
    val contacts: Flow<List<ContactEntity>> = dao.observeContacts()
    val groups: Flow<List<ContactGroupEntity>> = dao.observeGroups()
    val sentMessages: Flow<List<SentMessageEntity>> = dao.observeSentMessages()
    val receivedMessages: Flow<List<ReceivedMessageEntity>> = dao.observeReceivedMessages()

    fun contactsForGroup(groupId: Long): Flow<List<ContactEntity>> = dao.observeContactsForGroup(groupId)
    suspend fun addManualContact(name: String, number: String) = dao.upsertContact(ContactEntity(displayName = name.trim(), phoneNumber = number.trim()))
    suspend fun importPhoneContacts(contacts: List<ContactEntity>) = dao.upsertContacts(contacts)
    suspend fun addGroup(name: String) = dao.upsertGroup(ContactGroupEntity(name = name.trim()))
    suspend fun addToGroup(groupId: Long, contactId: Long) = dao.addMembership(GroupMembershipEntity(groupId, contactId))
    suspend fun removeFromGroup(groupId: Long, contactId: Long) = dao.removeMembership(groupId, contactId)
    suspend fun deleteGroup(groupId: Long) = dao.deleteGroup(groupId)
    suspend fun deleteContact(contactId: Long) = dao.deleteContact(contactId)

    suspend fun sendEamToGroup(groupId: Long, bodyWithoutNumber: String, smsManager: SmsManager): SendSummary {
        val recipients = dao.contactsForGroupOnce(groupId)
        if (recipients.isEmpty()) return SendSummary(0, 0, "Selected group is empty.")
        val eamNumber = dao.reserveNextEamNumber()
        val body = bodyWithoutNumber.replaceFirst("CAG-EAM", "CAG-EAM #$eamNumber")
        var ok = 0
        var fail = 0
        recipients.forEachIndexed { index, contact ->
            val result = runCatching {
                val parts = smsManager.divideMessage(body)
                smsManager.sendMultipartTextMessage(contact.phoneNumber, null, parts, null, null)
            }
            if (result.isSuccess) ok++ else fail++
            dao.insertSentMessage(
                SentMessageEntity(
                    eamNumber = eamNumber,
                    groupId = groupId,
                    recipientName = contact.displayName,
                    recipientNumber = contact.phoneNumber,
                    body = body,
                    status = if (result.isSuccess) "QUEUED" else "FAILED",
                    error = result.exceptionOrNull()?.message
                )
            )
            if (index < recipients.lastIndex) delay(750)
        }
        return SendSummary(ok, fail, "EAM #$eamNumber queued: $ok successful, $fail failed.")
    }

    suspend fun recordIncomingIfEam(sender: String, body: String) {
        if (!body.trimStart().startsWith("CAG-EAM", ignoreCase = true)) return
        val known = dao.allContactsOnce().firstOrNull { normalize(it.phoneNumber) == normalize(sender) }
        if (known == null) return
        val number = Regex("CAG-EAM\\s*#(\\d+)", RegexOption.IGNORE_CASE).find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
        dao.insertReceivedMessage(ReceivedMessageEntity(eamNumber = number, senderNumber = sender, senderName = known.displayName, body = body))
    }

    private fun normalize(value: String): String = value.filter { it.isDigit() }.takeLast(10)
}

data class SendSummary(val success: Int, val failed: Int, val message: String)
