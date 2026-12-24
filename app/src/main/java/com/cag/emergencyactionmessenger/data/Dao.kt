package com.cag.emergencyactionmessenger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM contacts ORDER BY displayName COLLATE NOCASE ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contact_groups ORDER BY name COLLATE NOCASE ASC")
    fun observeGroups(): Flow<List<ContactGroupEntity>>

    @Query("SELECT c.* FROM contacts c INNER JOIN group_memberships gm ON c.id = gm.contactId WHERE gm.groupId = :groupId ORDER BY c.displayName COLLATE NOCASE ASC")
    fun observeContactsForGroup(groupId: Long): Flow<List<ContactEntity>>

    @Query("SELECT c.* FROM contacts c INNER JOIN group_memberships gm ON c.id = gm.contactId WHERE gm.groupId = :groupId ORDER BY c.displayName COLLATE NOCASE ASC")
    suspend fun contactsForGroupOnce(groupId: Long): List<ContactEntity>

    @Query("SELECT * FROM contacts")
    suspend fun allContactsOnce(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: ContactEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContacts(contacts: List<ContactEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: ContactGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembership(membership: GroupMembershipEntity)

    @Query("DELETE FROM group_memberships WHERE groupId = :groupId AND contactId = :contactId")
    suspend fun removeMembership(groupId: Long, contactId: Long)

    @Query("DELETE FROM contact_groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: Long)

    @Query("DELETE FROM contacts WHERE id = :contactId")
    suspend fun deleteContact(contactId: Long)

    @Query("SELECT * FROM sent_messages ORDER BY timestampMillis DESC, eamNumber DESC")
    fun observeSentMessages(): Flow<List<SentMessageEntity>>

    @Query("SELECT * FROM received_messages ORDER BY timestampMillis DESC, COALESCE(eamNumber, 0) DESC")
    fun observeReceivedMessages(): Flow<List<ReceivedMessageEntity>>

    @Query("SELECT * FROM received_messages WHERE latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY timestampMillis DESC")
    fun observeReceivedWithLocation(): Flow<List<ReceivedMessageEntity>>

    @Insert
    suspend fun insertSentMessage(message: SentMessageEntity): Long

    @Insert
    suspend fun insertReceivedMessage(message: ReceivedMessageEntity): Long

    /** Senders stored with no name: the name shown is just the number. */
    @Query("SELECT DISTINCT senderNumber FROM received_messages WHERE senderName IS NULL OR senderName = senderNumber")
    suspend fun unnamedReceivedSenders(): List<String>

    @Query("UPDATE received_messages SET senderName = :name WHERE senderNumber = :number AND (senderName IS NULL OR senderName = senderNumber)")
    suspend fun nameReceivedSender(number: String, name: String)

    @Query("SELECT body FROM received_messages WHERE timestampMillis >= :sinceMillis")
    suspend fun receivedBodiesSince(sinceMillis: Long): List<String>

    @Query("DELETE FROM sent_messages")
    suspend fun clearSentMessages()

    @Query("DELETE FROM received_messages")
    suspend fun clearReceivedMessages()

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun settingsOnce(): AppSettingsEntity?

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    @Transaction
    suspend fun reserveNextEamNumber(): Long {
        val settings = settingsOnce() ?: AppSettingsEntity()
        upsertSettings(settings.copy(nextEamNumber = settings.nextEamNumber + 1))
        return settings.nextEamNumber
    }
}
