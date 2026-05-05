package com.cag.emergencyactionmessenger.data;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000T\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\t\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0011\bg\u0018\u00002\u00020\u0001J\u0016\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u0005H\u00a7@\u00a2\u0006\u0002\u0010\u0006J\u0014\u0010\u0007\u001a\b\u0012\u0004\u0012\u00020\t0\bH\u00a7@\u00a2\u0006\u0002\u0010\nJ\u000e\u0010\u000b\u001a\u00020\u0003H\u00a7@\u00a2\u0006\u0002\u0010\nJ\u000e\u0010\f\u001a\u00020\u0003H\u00a7@\u00a2\u0006\u0002\u0010\nJ\u001c\u0010\r\u001a\b\u0012\u0004\u0012\u00020\t0\b2\u0006\u0010\u000e\u001a\u00020\u000fH\u00a7@\u00a2\u0006\u0002\u0010\u0010J\u0016\u0010\u0011\u001a\u00020\u00032\u0006\u0010\u0012\u001a\u00020\u000fH\u00a7@\u00a2\u0006\u0002\u0010\u0010J\u0016\u0010\u0013\u001a\u00020\u00032\u0006\u0010\u000e\u001a\u00020\u000fH\u00a7@\u00a2\u0006\u0002\u0010\u0010J\u0016\u0010\u0014\u001a\u00020\u000f2\u0006\u0010\u0015\u001a\u00020\u0016H\u00a7@\u00a2\u0006\u0002\u0010\u0017J\u0016\u0010\u0018\u001a\u00020\u000f2\u0006\u0010\u0015\u001a\u00020\u0019H\u00a7@\u00a2\u0006\u0002\u0010\u001aJ\u0014\u0010\u001b\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\t0\b0\u001cH\'J\u001c\u0010\u001d\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\t0\b0\u001c2\u0006\u0010\u000e\u001a\u00020\u000fH\'J\u0014\u0010\u001e\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u001f0\b0\u001cH\'J\u0014\u0010 \u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00160\b0\u001cH\'J\u0014\u0010!\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00160\b0\u001cH\'J\u0014\u0010\"\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00190\b0\u001cH\'J\u0010\u0010#\u001a\n\u0012\u0006\u0012\u0004\u0018\u00010$0\u001cH\'J\u001e\u0010%\u001a\u00020\u00032\u0006\u0010\u000e\u001a\u00020\u000f2\u0006\u0010\u0012\u001a\u00020\u000fH\u00a7@\u00a2\u0006\u0002\u0010&J\u000e\u0010\'\u001a\u00020\u000fH\u0097@\u00a2\u0006\u0002\u0010\nJ\u0010\u0010(\u001a\u0004\u0018\u00010$H\u00a7@\u00a2\u0006\u0002\u0010\nJ\u0016\u0010)\u001a\u00020\u000f2\u0006\u0010*\u001a\u00020\tH\u00a7@\u00a2\u0006\u0002\u0010+J\u001c\u0010,\u001a\u00020\u00032\f\u0010-\u001a\b\u0012\u0004\u0012\u00020\t0\bH\u00a7@\u00a2\u0006\u0002\u0010.J\u0016\u0010/\u001a\u00020\u000f2\u0006\u00100\u001a\u00020\u001fH\u00a7@\u00a2\u0006\u0002\u00101J\u0016\u00102\u001a\u00020\u00032\u0006\u00103\u001a\u00020$H\u00a7@\u00a2\u0006\u0002\u00104\u00a8\u00065"}, d2 = {"Lcom/cag/emergencyactionmessenger/data/AppDao;", "", "addMembership", "", "membership", "Lcom/cag/emergencyactionmessenger/data/GroupMembershipEntity;", "(Lcom/cag/emergencyactionmessenger/data/GroupMembershipEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "allContactsOnce", "", "Lcom/cag/emergencyactionmessenger/data/ContactEntity;", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "clearReceivedMessages", "clearSentMessages", "contactsForGroupOnce", "groupId", "", "(JLkotlin/coroutines/Continuation;)Ljava/lang/Object;", "deleteContact", "contactId", "deleteGroup", "insertReceivedMessage", "message", "Lcom/cag/emergencyactionmessenger/data/ReceivedMessageEntity;", "(Lcom/cag/emergencyactionmessenger/data/ReceivedMessageEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "insertSentMessage", "Lcom/cag/emergencyactionmessenger/data/SentMessageEntity;", "(Lcom/cag/emergencyactionmessenger/data/SentMessageEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "observeContacts", "Lkotlinx/coroutines/flow/Flow;", "observeContactsForGroup", "observeGroups", "Lcom/cag/emergencyactionmessenger/data/ContactGroupEntity;", "observeReceivedMessages", "observeReceivedWithLocation", "observeSentMessages", "observeSettings", "Lcom/cag/emergencyactionmessenger/data/AppSettingsEntity;", "removeMembership", "(JJLkotlin/coroutines/Continuation;)Ljava/lang/Object;", "reserveNextEamNumber", "settingsOnce", "upsertContact", "contact", "(Lcom/cag/emergencyactionmessenger/data/ContactEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "upsertContacts", "contacts", "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "upsertGroup", "group", "(Lcom/cag/emergencyactionmessenger/data/ContactGroupEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "upsertSettings", "settings", "(Lcom/cag/emergencyactionmessenger/data/AppSettingsEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "app_release"})
@androidx.room.Dao()
public abstract interface AppDao {
    
    @androidx.room.Query(value = "SELECT * FROM contacts ORDER BY displayName COLLATE NOCASE ASC")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<java.util.List<com.cag.emergencyactionmessenger.data.ContactEntity>> observeContacts();
    
    @androidx.room.Query(value = "SELECT * FROM contact_groups ORDER BY name COLLATE NOCASE ASC")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<java.util.List<com.cag.emergencyactionmessenger.data.ContactGroupEntity>> observeGroups();
    
    @androidx.room.Query(value = "SELECT c.* FROM contacts c INNER JOIN group_memberships gm ON c.id = gm.contactId WHERE gm.groupId = :groupId ORDER BY c.displayName COLLATE NOCASE ASC")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<java.util.List<com.cag.emergencyactionmessenger.data.ContactEntity>> observeContactsForGroup(long groupId);
    
    @androidx.room.Query(value = "SELECT c.* FROM contacts c INNER JOIN group_memberships gm ON c.id = gm.contactId WHERE gm.groupId = :groupId ORDER BY c.displayName COLLATE NOCASE ASC")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object contactsForGroupOnce(long groupId, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.util.List<com.cag.emergencyactionmessenger.data.ContactEntity>> $completion);
    
    @androidx.room.Query(value = "SELECT * FROM contacts")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object allContactsOnce(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.util.List<com.cag.emergencyactionmessenger.data.ContactEntity>> $completion);
    
    @androidx.room.Insert(onConflict = 1)
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object upsertContact(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.data.ContactEntity contact, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Long> $completion);
    
    @androidx.room.Insert(onConflict = 1)
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object upsertContacts(@org.jetbrains.annotations.NotNull()
    java.util.List<com.cag.emergencyactionmessenger.data.ContactEntity> contacts, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Insert(onConflict = 1)
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object upsertGroup(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.data.ContactGroupEntity group, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Long> $completion);
    
    @androidx.room.Insert(onConflict = 5)
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object addMembership(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.data.GroupMembershipEntity membership, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "DELETE FROM group_memberships WHERE groupId = :groupId AND contactId = :contactId")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object removeMembership(long groupId, long contactId, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "DELETE FROM contact_groups WHERE id = :groupId")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object deleteGroup(long groupId, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "DELETE FROM contacts WHERE id = :contactId")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object deleteContact(long contactId, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "SELECT * FROM sent_messages ORDER BY timestampMillis DESC, eamNumber DESC")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<java.util.List<com.cag.emergencyactionmessenger.data.SentMessageEntity>> observeSentMessages();
    
    @androidx.room.Query(value = "SELECT * FROM received_messages ORDER BY timestampMillis DESC, COALESCE(eamNumber, 0) DESC")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<java.util.List<com.cag.emergencyactionmessenger.data.ReceivedMessageEntity>> observeReceivedMessages();
    
    @androidx.room.Query(value = "SELECT * FROM received_messages WHERE latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY timestampMillis DESC")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<java.util.List<com.cag.emergencyactionmessenger.data.ReceivedMessageEntity>> observeReceivedWithLocation();
    
    @androidx.room.Insert()
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object insertSentMessage(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.data.SentMessageEntity message, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Long> $completion);
    
    @androidx.room.Insert()
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object insertReceivedMessage(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.data.ReceivedMessageEntity message, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Long> $completion);
    
    @androidx.room.Query(value = "DELETE FROM sent_messages")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object clearSentMessages(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "DELETE FROM received_messages")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object clearReceivedMessages(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "SELECT * FROM app_settings WHERE id = 1")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object settingsOnce(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super com.cag.emergencyactionmessenger.data.AppSettingsEntity> $completion);
    
    @androidx.room.Query(value = "SELECT * FROM app_settings WHERE id = 1")
    @org.jetbrains.annotations.NotNull()
    public abstract kotlinx.coroutines.flow.Flow<com.cag.emergencyactionmessenger.data.AppSettingsEntity> observeSettings();
    
    @androidx.room.Insert(onConflict = 1)
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object upsertSettings(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.data.AppSettingsEntity settings, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Transaction()
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object reserveNextEamNumber(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Long> $completion);
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 3, xi = 48)
    public static final class DefaultImpls {
        
        @androidx.room.Transaction()
        @org.jetbrains.annotations.Nullable()
        public static java.lang.Object reserveNextEamNumber(@org.jetbrains.annotations.NotNull()
        com.cag.emergencyactionmessenger.data.AppDao $this, @org.jetbrains.annotations.NotNull()
        kotlin.coroutines.Continuation<? super java.lang.Long> $completion) {
            return null;
        }
    }
}