package com.cag.emergencyactionmessenger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val phoneNumber: String,
    val source: String = "manual"
)

@Entity(tableName = "contact_groups")
data class ContactGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(
    tableName = "group_memberships",
    primaryKeys = ["groupId", "contactId"],
    foreignKeys = [
        ForeignKey(entity = ContactGroupEntity::class, parentColumns = ["id"], childColumns = ["groupId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ContactEntity::class, parentColumns = ["id"], childColumns = ["contactId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("groupId"), Index("contactId")]
)
data class GroupMembershipEntity(
    val groupId: Long,
    val contactId: Long
)

@Entity(tableName = "sent_messages")
data class SentMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eamNumber: Long,
    val groupId: Long?,
    val recipientName: String,
    val recipientNumber: String,
    val body: String,
    val status: String,
    val sendChannel: String = "SMS",
    val timestampMillis: Long = System.currentTimeMillis(),
    val error: String? = null
)

@Entity(tableName = "received_messages")
data class ReceivedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eamNumber: Long?,
    val senderNumber: String,
    val senderName: String?,
    val body: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    // Parsed EAM structured fields (null = not parsed / old record)
    val callsign: String? = null,
    val securityStatus: String? = null,
    val securityCapability: String? = null,
    val preparedness: String? = null,
    val medicalStatus: String? = null,
    val mobilityStatus: String? = null,
    val commsStatus: String? = null,
    /** How the EAM arrived: one of the [ReceiveChannel] values. */
    val receiveChannel: String = ReceiveChannel.SMS
)

/** Values for [ReceivedMessageEntity.receiveChannel]. */
object ReceiveChannel {
    const val SMS = "SMS"
    /** Read from a messaging app's notification: RCS chat or MMS. */
    const val RCS = "RCS"
    const val MESH = "Mesh"
    const val INTERNET = "Internet"
    const val PASTED = "Pasted"

    /** The label shown in the Inbox. */
    fun label(channel: String): String = when (channel) {
        SMS -> "Text (SMS)"
        RCS -> "Text (RCS/MMS)"
        MESH -> "Mesh"
        INTERNET -> "Internet"
        PASTED -> "Pasted"
        else -> channel
    }
}

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val nextEamNumber: Long = 1,
    val defaultCallsign: String = "",
    val defaultGpsFormat: String = "Decimal Degrees",
    val defaultCommsMethod: String = "",
    val theme: String = "System",
    val meshtasticChannelIndex: Int = 0,
    val defaultLocation: String = ""
)
