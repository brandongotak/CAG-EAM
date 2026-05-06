package com.cag.emergencyactionmessenger.data;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomDatabaseKt;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Double;
import java.lang.Exception;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AppDao_Impl implements AppDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ContactEntity> __insertionAdapterOfContactEntity;

  private final EntityInsertionAdapter<ContactGroupEntity> __insertionAdapterOfContactGroupEntity;

  private final EntityInsertionAdapter<GroupMembershipEntity> __insertionAdapterOfGroupMembershipEntity;

  private final EntityInsertionAdapter<SentMessageEntity> __insertionAdapterOfSentMessageEntity;

  private final EntityInsertionAdapter<ReceivedMessageEntity> __insertionAdapterOfReceivedMessageEntity;

  private final EntityInsertionAdapter<AppSettingsEntity> __insertionAdapterOfAppSettingsEntity;

  private final SharedSQLiteStatement __preparedStmtOfRemoveMembership;

  private final SharedSQLiteStatement __preparedStmtOfDeleteGroup;

  private final SharedSQLiteStatement __preparedStmtOfDeleteContact;

  private final SharedSQLiteStatement __preparedStmtOfClearSentMessages;

  private final SharedSQLiteStatement __preparedStmtOfClearReceivedMessages;

  public AppDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfContactEntity = new EntityInsertionAdapter<ContactEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `contacts` (`id`,`displayName`,`phoneNumber`,`source`) VALUES (nullif(?, 0),?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ContactEntity entity) {
        statement.bindLong(1, entity.getId());
        if (entity.getDisplayName() == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.getDisplayName());
        }
        if (entity.getPhoneNumber() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getPhoneNumber());
        }
        if (entity.getSource() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getSource());
        }
      }
    };
    this.__insertionAdapterOfContactGroupEntity = new EntityInsertionAdapter<ContactGroupEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `contact_groups` (`id`,`name`) VALUES (nullif(?, 0),?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ContactGroupEntity entity) {
        statement.bindLong(1, entity.getId());
        if (entity.getName() == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.getName());
        }
      }
    };
    this.__insertionAdapterOfGroupMembershipEntity = new EntityInsertionAdapter<GroupMembershipEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `group_memberships` (`groupId`,`contactId`) VALUES (?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final GroupMembershipEntity entity) {
        statement.bindLong(1, entity.getGroupId());
        statement.bindLong(2, entity.getContactId());
      }
    };
    this.__insertionAdapterOfSentMessageEntity = new EntityInsertionAdapter<SentMessageEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `sent_messages` (`id`,`eamNumber`,`groupId`,`recipientName`,`recipientNumber`,`body`,`status`,`sendChannel`,`timestampMillis`,`error`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SentMessageEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindLong(2, entity.getEamNumber());
        if (entity.getGroupId() == null) {
          statement.bindNull(3);
        } else {
          statement.bindLong(3, entity.getGroupId());
        }
        if (entity.getRecipientName() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getRecipientName());
        }
        if (entity.getRecipientNumber() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getRecipientNumber());
        }
        if (entity.getBody() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getBody());
        }
        if (entity.getStatus() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getStatus());
        }
        if (entity.getSendChannel() == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.getSendChannel());
        }
        statement.bindLong(9, entity.getTimestampMillis());
        if (entity.getError() == null) {
          statement.bindNull(10);
        } else {
          statement.bindString(10, entity.getError());
        }
      }
    };
    this.__insertionAdapterOfReceivedMessageEntity = new EntityInsertionAdapter<ReceivedMessageEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `received_messages` (`id`,`eamNumber`,`senderNumber`,`senderName`,`body`,`timestampMillis`,`latitude`,`longitude`) VALUES (nullif(?, 0),?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ReceivedMessageEntity entity) {
        statement.bindLong(1, entity.getId());
        if (entity.getEamNumber() == null) {
          statement.bindNull(2);
        } else {
          statement.bindLong(2, entity.getEamNumber());
        }
        if (entity.getSenderNumber() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getSenderNumber());
        }
        if (entity.getSenderName() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getSenderName());
        }
        if (entity.getBody() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getBody());
        }
        statement.bindLong(6, entity.getTimestampMillis());
        if (entity.getLatitude() == null) {
          statement.bindNull(7);
        } else {
          statement.bindDouble(7, entity.getLatitude());
        }
        if (entity.getLongitude() == null) {
          statement.bindNull(8);
        } else {
          statement.bindDouble(8, entity.getLongitude());
        }
      }
    };
    this.__insertionAdapterOfAppSettingsEntity = new EntityInsertionAdapter<AppSettingsEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `app_settings` (`id`,`nextEamNumber`,`defaultCallsign`,`defaultGpsFormat`,`defaultCommsMethod`,`theme`,`meshtasticChannelIndex`,`defaultLocation`) VALUES (?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final AppSettingsEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindLong(2, entity.getNextEamNumber());
        if (entity.getDefaultCallsign() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getDefaultCallsign());
        }
        if (entity.getDefaultGpsFormat() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getDefaultGpsFormat());
        }
        if (entity.getDefaultCommsMethod() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getDefaultCommsMethod());
        }
        if (entity.getTheme() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getTheme());
        }
        statement.bindLong(7, entity.getMeshtasticChannelIndex());
        if (entity.getDefaultLocation() == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.getDefaultLocation());
        }
      }
    };
    this.__preparedStmtOfRemoveMembership = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM group_memberships WHERE groupId = ? AND contactId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteGroup = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM contact_groups WHERE id = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteContact = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM contacts WHERE id = ?";
        return _query;
      }
    };
    this.__preparedStmtOfClearSentMessages = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM sent_messages";
        return _query;
      }
    };
    this.__preparedStmtOfClearReceivedMessages = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM received_messages";
        return _query;
      }
    };
  }

  @Override
  public Object upsertContact(final ContactEntity contact,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfContactEntity.insertAndReturnId(contact);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object upsertContacts(final List<ContactEntity> contacts,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfContactEntity.insert(contacts);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object upsertGroup(final ContactGroupEntity group,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfContactGroupEntity.insertAndReturnId(group);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object addMembership(final GroupMembershipEntity membership,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfGroupMembershipEntity.insert(membership);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertSentMessage(final SentMessageEntity message,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfSentMessageEntity.insertAndReturnId(message);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertReceivedMessage(final ReceivedMessageEntity message,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfReceivedMessageEntity.insertAndReturnId(message);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object upsertSettings(final AppSettingsEntity settings,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfAppSettingsEntity.insert(settings);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object reserveNextEamNumber(final Continuation<? super Long> $completion) {
    return RoomDatabaseKt.withTransaction(__db, (__cont) -> AppDao.DefaultImpls.reserveNextEamNumber(AppDao_Impl.this, __cont), $completion);
  }

  @Override
  public Object removeMembership(final long groupId, final long contactId,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfRemoveMembership.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, groupId);
        _argIndex = 2;
        _stmt.bindLong(_argIndex, contactId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfRemoveMembership.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteGroup(final long groupId, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteGroup.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, groupId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteGroup.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteContact(final long contactId, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteContact.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, contactId);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteContact.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearSentMessages(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearSentMessages.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearSentMessages.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearReceivedMessages(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearReceivedMessages.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearReceivedMessages.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ContactEntity>> observeContacts() {
    final String _sql = "SELECT * FROM contacts ORDER BY displayName COLLATE NOCASE ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"contacts"}, new Callable<List<ContactEntity>>() {
      @Override
      @NonNull
      public List<ContactEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfDisplayName = CursorUtil.getColumnIndexOrThrow(_cursor, "displayName");
          final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
          final int _cursorIndexOfSource = CursorUtil.getColumnIndexOrThrow(_cursor, "source");
          final List<ContactEntity> _result = new ArrayList<ContactEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ContactEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpDisplayName;
            if (_cursor.isNull(_cursorIndexOfDisplayName)) {
              _tmpDisplayName = null;
            } else {
              _tmpDisplayName = _cursor.getString(_cursorIndexOfDisplayName);
            }
            final String _tmpPhoneNumber;
            if (_cursor.isNull(_cursorIndexOfPhoneNumber)) {
              _tmpPhoneNumber = null;
            } else {
              _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
            }
            final String _tmpSource;
            if (_cursor.isNull(_cursorIndexOfSource)) {
              _tmpSource = null;
            } else {
              _tmpSource = _cursor.getString(_cursorIndexOfSource);
            }
            _item = new ContactEntity(_tmpId,_tmpDisplayName,_tmpPhoneNumber,_tmpSource);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<ContactGroupEntity>> observeGroups() {
    final String _sql = "SELECT * FROM contact_groups ORDER BY name COLLATE NOCASE ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"contact_groups"}, new Callable<List<ContactGroupEntity>>() {
      @Override
      @NonNull
      public List<ContactGroupEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final List<ContactGroupEntity> _result = new ArrayList<ContactGroupEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ContactGroupEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpName;
            if (_cursor.isNull(_cursorIndexOfName)) {
              _tmpName = null;
            } else {
              _tmpName = _cursor.getString(_cursorIndexOfName);
            }
            _item = new ContactGroupEntity(_tmpId,_tmpName);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<ContactEntity>> observeContactsForGroup(final long groupId) {
    final String _sql = "SELECT c.* FROM contacts c INNER JOIN group_memberships gm ON c.id = gm.contactId WHERE gm.groupId = ? ORDER BY c.displayName COLLATE NOCASE ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, groupId);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"contacts",
        "group_memberships"}, new Callable<List<ContactEntity>>() {
      @Override
      @NonNull
      public List<ContactEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfDisplayName = CursorUtil.getColumnIndexOrThrow(_cursor, "displayName");
          final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
          final int _cursorIndexOfSource = CursorUtil.getColumnIndexOrThrow(_cursor, "source");
          final List<ContactEntity> _result = new ArrayList<ContactEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ContactEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpDisplayName;
            if (_cursor.isNull(_cursorIndexOfDisplayName)) {
              _tmpDisplayName = null;
            } else {
              _tmpDisplayName = _cursor.getString(_cursorIndexOfDisplayName);
            }
            final String _tmpPhoneNumber;
            if (_cursor.isNull(_cursorIndexOfPhoneNumber)) {
              _tmpPhoneNumber = null;
            } else {
              _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
            }
            final String _tmpSource;
            if (_cursor.isNull(_cursorIndexOfSource)) {
              _tmpSource = null;
            } else {
              _tmpSource = _cursor.getString(_cursorIndexOfSource);
            }
            _item = new ContactEntity(_tmpId,_tmpDisplayName,_tmpPhoneNumber,_tmpSource);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object contactsForGroupOnce(final long groupId,
      final Continuation<? super List<ContactEntity>> $completion) {
    final String _sql = "SELECT c.* FROM contacts c INNER JOIN group_memberships gm ON c.id = gm.contactId WHERE gm.groupId = ? ORDER BY c.displayName COLLATE NOCASE ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, groupId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ContactEntity>>() {
      @Override
      @NonNull
      public List<ContactEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfDisplayName = CursorUtil.getColumnIndexOrThrow(_cursor, "displayName");
          final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
          final int _cursorIndexOfSource = CursorUtil.getColumnIndexOrThrow(_cursor, "source");
          final List<ContactEntity> _result = new ArrayList<ContactEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ContactEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpDisplayName;
            if (_cursor.isNull(_cursorIndexOfDisplayName)) {
              _tmpDisplayName = null;
            } else {
              _tmpDisplayName = _cursor.getString(_cursorIndexOfDisplayName);
            }
            final String _tmpPhoneNumber;
            if (_cursor.isNull(_cursorIndexOfPhoneNumber)) {
              _tmpPhoneNumber = null;
            } else {
              _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
            }
            final String _tmpSource;
            if (_cursor.isNull(_cursorIndexOfSource)) {
              _tmpSource = null;
            } else {
              _tmpSource = _cursor.getString(_cursorIndexOfSource);
            }
            _item = new ContactEntity(_tmpId,_tmpDisplayName,_tmpPhoneNumber,_tmpSource);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object allContactsOnce(final Continuation<? super List<ContactEntity>> $completion) {
    final String _sql = "SELECT * FROM contacts";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ContactEntity>>() {
      @Override
      @NonNull
      public List<ContactEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfDisplayName = CursorUtil.getColumnIndexOrThrow(_cursor, "displayName");
          final int _cursorIndexOfPhoneNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "phoneNumber");
          final int _cursorIndexOfSource = CursorUtil.getColumnIndexOrThrow(_cursor, "source");
          final List<ContactEntity> _result = new ArrayList<ContactEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ContactEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpDisplayName;
            if (_cursor.isNull(_cursorIndexOfDisplayName)) {
              _tmpDisplayName = null;
            } else {
              _tmpDisplayName = _cursor.getString(_cursorIndexOfDisplayName);
            }
            final String _tmpPhoneNumber;
            if (_cursor.isNull(_cursorIndexOfPhoneNumber)) {
              _tmpPhoneNumber = null;
            } else {
              _tmpPhoneNumber = _cursor.getString(_cursorIndexOfPhoneNumber);
            }
            final String _tmpSource;
            if (_cursor.isNull(_cursorIndexOfSource)) {
              _tmpSource = null;
            } else {
              _tmpSource = _cursor.getString(_cursorIndexOfSource);
            }
            _item = new ContactEntity(_tmpId,_tmpDisplayName,_tmpPhoneNumber,_tmpSource);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<SentMessageEntity>> observeSentMessages() {
    final String _sql = "SELECT * FROM sent_messages ORDER BY timestampMillis DESC, eamNumber DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"sent_messages"}, new Callable<List<SentMessageEntity>>() {
      @Override
      @NonNull
      public List<SentMessageEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfEamNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "eamNumber");
          final int _cursorIndexOfGroupId = CursorUtil.getColumnIndexOrThrow(_cursor, "groupId");
          final int _cursorIndexOfRecipientName = CursorUtil.getColumnIndexOrThrow(_cursor, "recipientName");
          final int _cursorIndexOfRecipientNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "recipientNumber");
          final int _cursorIndexOfBody = CursorUtil.getColumnIndexOrThrow(_cursor, "body");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfSendChannel = CursorUtil.getColumnIndexOrThrow(_cursor, "sendChannel");
          final int _cursorIndexOfTimestampMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "timestampMillis");
          final int _cursorIndexOfError = CursorUtil.getColumnIndexOrThrow(_cursor, "error");
          final List<SentMessageEntity> _result = new ArrayList<SentMessageEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SentMessageEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpEamNumber;
            _tmpEamNumber = _cursor.getLong(_cursorIndexOfEamNumber);
            final Long _tmpGroupId;
            if (_cursor.isNull(_cursorIndexOfGroupId)) {
              _tmpGroupId = null;
            } else {
              _tmpGroupId = _cursor.getLong(_cursorIndexOfGroupId);
            }
            final String _tmpRecipientName;
            if (_cursor.isNull(_cursorIndexOfRecipientName)) {
              _tmpRecipientName = null;
            } else {
              _tmpRecipientName = _cursor.getString(_cursorIndexOfRecipientName);
            }
            final String _tmpRecipientNumber;
            if (_cursor.isNull(_cursorIndexOfRecipientNumber)) {
              _tmpRecipientNumber = null;
            } else {
              _tmpRecipientNumber = _cursor.getString(_cursorIndexOfRecipientNumber);
            }
            final String _tmpBody;
            if (_cursor.isNull(_cursorIndexOfBody)) {
              _tmpBody = null;
            } else {
              _tmpBody = _cursor.getString(_cursorIndexOfBody);
            }
            final String _tmpStatus;
            if (_cursor.isNull(_cursorIndexOfStatus)) {
              _tmpStatus = null;
            } else {
              _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            }
            final String _tmpSendChannel;
            if (_cursor.isNull(_cursorIndexOfSendChannel)) {
              _tmpSendChannel = null;
            } else {
              _tmpSendChannel = _cursor.getString(_cursorIndexOfSendChannel);
            }
            final long _tmpTimestampMillis;
            _tmpTimestampMillis = _cursor.getLong(_cursorIndexOfTimestampMillis);
            final String _tmpError;
            if (_cursor.isNull(_cursorIndexOfError)) {
              _tmpError = null;
            } else {
              _tmpError = _cursor.getString(_cursorIndexOfError);
            }
            _item = new SentMessageEntity(_tmpId,_tmpEamNumber,_tmpGroupId,_tmpRecipientName,_tmpRecipientNumber,_tmpBody,_tmpStatus,_tmpSendChannel,_tmpTimestampMillis,_tmpError);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<ReceivedMessageEntity>> observeReceivedMessages() {
    final String _sql = "SELECT * FROM received_messages ORDER BY timestampMillis DESC, COALESCE(eamNumber, 0) DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"received_messages"}, new Callable<List<ReceivedMessageEntity>>() {
      @Override
      @NonNull
      public List<ReceivedMessageEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfEamNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "eamNumber");
          final int _cursorIndexOfSenderNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "senderNumber");
          final int _cursorIndexOfSenderName = CursorUtil.getColumnIndexOrThrow(_cursor, "senderName");
          final int _cursorIndexOfBody = CursorUtil.getColumnIndexOrThrow(_cursor, "body");
          final int _cursorIndexOfTimestampMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "timestampMillis");
          final int _cursorIndexOfLatitude = CursorUtil.getColumnIndexOrThrow(_cursor, "latitude");
          final int _cursorIndexOfLongitude = CursorUtil.getColumnIndexOrThrow(_cursor, "longitude");
          final List<ReceivedMessageEntity> _result = new ArrayList<ReceivedMessageEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ReceivedMessageEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final Long _tmpEamNumber;
            if (_cursor.isNull(_cursorIndexOfEamNumber)) {
              _tmpEamNumber = null;
            } else {
              _tmpEamNumber = _cursor.getLong(_cursorIndexOfEamNumber);
            }
            final String _tmpSenderNumber;
            if (_cursor.isNull(_cursorIndexOfSenderNumber)) {
              _tmpSenderNumber = null;
            } else {
              _tmpSenderNumber = _cursor.getString(_cursorIndexOfSenderNumber);
            }
            final String _tmpSenderName;
            if (_cursor.isNull(_cursorIndexOfSenderName)) {
              _tmpSenderName = null;
            } else {
              _tmpSenderName = _cursor.getString(_cursorIndexOfSenderName);
            }
            final String _tmpBody;
            if (_cursor.isNull(_cursorIndexOfBody)) {
              _tmpBody = null;
            } else {
              _tmpBody = _cursor.getString(_cursorIndexOfBody);
            }
            final long _tmpTimestampMillis;
            _tmpTimestampMillis = _cursor.getLong(_cursorIndexOfTimestampMillis);
            final Double _tmpLatitude;
            if (_cursor.isNull(_cursorIndexOfLatitude)) {
              _tmpLatitude = null;
            } else {
              _tmpLatitude = _cursor.getDouble(_cursorIndexOfLatitude);
            }
            final Double _tmpLongitude;
            if (_cursor.isNull(_cursorIndexOfLongitude)) {
              _tmpLongitude = null;
            } else {
              _tmpLongitude = _cursor.getDouble(_cursorIndexOfLongitude);
            }
            _item = new ReceivedMessageEntity(_tmpId,_tmpEamNumber,_tmpSenderNumber,_tmpSenderName,_tmpBody,_tmpTimestampMillis,_tmpLatitude,_tmpLongitude);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<ReceivedMessageEntity>> observeReceivedWithLocation() {
    final String _sql = "SELECT * FROM received_messages WHERE latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY timestampMillis DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"received_messages"}, new Callable<List<ReceivedMessageEntity>>() {
      @Override
      @NonNull
      public List<ReceivedMessageEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfEamNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "eamNumber");
          final int _cursorIndexOfSenderNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "senderNumber");
          final int _cursorIndexOfSenderName = CursorUtil.getColumnIndexOrThrow(_cursor, "senderName");
          final int _cursorIndexOfBody = CursorUtil.getColumnIndexOrThrow(_cursor, "body");
          final int _cursorIndexOfTimestampMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "timestampMillis");
          final int _cursorIndexOfLatitude = CursorUtil.getColumnIndexOrThrow(_cursor, "latitude");
          final int _cursorIndexOfLongitude = CursorUtil.getColumnIndexOrThrow(_cursor, "longitude");
          final List<ReceivedMessageEntity> _result = new ArrayList<ReceivedMessageEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ReceivedMessageEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final Long _tmpEamNumber;
            if (_cursor.isNull(_cursorIndexOfEamNumber)) {
              _tmpEamNumber = null;
            } else {
              _tmpEamNumber = _cursor.getLong(_cursorIndexOfEamNumber);
            }
            final String _tmpSenderNumber;
            if (_cursor.isNull(_cursorIndexOfSenderNumber)) {
              _tmpSenderNumber = null;
            } else {
              _tmpSenderNumber = _cursor.getString(_cursorIndexOfSenderNumber);
            }
            final String _tmpSenderName;
            if (_cursor.isNull(_cursorIndexOfSenderName)) {
              _tmpSenderName = null;
            } else {
              _tmpSenderName = _cursor.getString(_cursorIndexOfSenderName);
            }
            final String _tmpBody;
            if (_cursor.isNull(_cursorIndexOfBody)) {
              _tmpBody = null;
            } else {
              _tmpBody = _cursor.getString(_cursorIndexOfBody);
            }
            final long _tmpTimestampMillis;
            _tmpTimestampMillis = _cursor.getLong(_cursorIndexOfTimestampMillis);
            final Double _tmpLatitude;
            if (_cursor.isNull(_cursorIndexOfLatitude)) {
              _tmpLatitude = null;
            } else {
              _tmpLatitude = _cursor.getDouble(_cursorIndexOfLatitude);
            }
            final Double _tmpLongitude;
            if (_cursor.isNull(_cursorIndexOfLongitude)) {
              _tmpLongitude = null;
            } else {
              _tmpLongitude = _cursor.getDouble(_cursorIndexOfLongitude);
            }
            _item = new ReceivedMessageEntity(_tmpId,_tmpEamNumber,_tmpSenderNumber,_tmpSenderName,_tmpBody,_tmpTimestampMillis,_tmpLatitude,_tmpLongitude);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object settingsOnce(final Continuation<? super AppSettingsEntity> $completion) {
    final String _sql = "SELECT * FROM app_settings WHERE id = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<AppSettingsEntity>() {
      @Override
      @Nullable
      public AppSettingsEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfNextEamNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "nextEamNumber");
          final int _cursorIndexOfDefaultCallsign = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultCallsign");
          final int _cursorIndexOfDefaultGpsFormat = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultGpsFormat");
          final int _cursorIndexOfDefaultCommsMethod = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultCommsMethod");
          final int _cursorIndexOfTheme = CursorUtil.getColumnIndexOrThrow(_cursor, "theme");
          final int _cursorIndexOfMeshtasticChannelIndex = CursorUtil.getColumnIndexOrThrow(_cursor, "meshtasticChannelIndex");
          final int _cursorIndexOfDefaultLocation = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultLocation");
          final AppSettingsEntity _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final long _tmpNextEamNumber;
            _tmpNextEamNumber = _cursor.getLong(_cursorIndexOfNextEamNumber);
            final String _tmpDefaultCallsign;
            if (_cursor.isNull(_cursorIndexOfDefaultCallsign)) {
              _tmpDefaultCallsign = null;
            } else {
              _tmpDefaultCallsign = _cursor.getString(_cursorIndexOfDefaultCallsign);
            }
            final String _tmpDefaultGpsFormat;
            if (_cursor.isNull(_cursorIndexOfDefaultGpsFormat)) {
              _tmpDefaultGpsFormat = null;
            } else {
              _tmpDefaultGpsFormat = _cursor.getString(_cursorIndexOfDefaultGpsFormat);
            }
            final String _tmpDefaultCommsMethod;
            if (_cursor.isNull(_cursorIndexOfDefaultCommsMethod)) {
              _tmpDefaultCommsMethod = null;
            } else {
              _tmpDefaultCommsMethod = _cursor.getString(_cursorIndexOfDefaultCommsMethod);
            }
            final String _tmpTheme;
            if (_cursor.isNull(_cursorIndexOfTheme)) {
              _tmpTheme = null;
            } else {
              _tmpTheme = _cursor.getString(_cursorIndexOfTheme);
            }
            final int _tmpMeshtasticChannelIndex;
            _tmpMeshtasticChannelIndex = _cursor.getInt(_cursorIndexOfMeshtasticChannelIndex);
            final String _tmpDefaultLocation;
            if (_cursor.isNull(_cursorIndexOfDefaultLocation)) {
              _tmpDefaultLocation = null;
            } else {
              _tmpDefaultLocation = _cursor.getString(_cursorIndexOfDefaultLocation);
            }
            _result = new AppSettingsEntity(_tmpId,_tmpNextEamNumber,_tmpDefaultCallsign,_tmpDefaultGpsFormat,_tmpDefaultCommsMethod,_tmpTheme,_tmpMeshtasticChannelIndex,_tmpDefaultLocation);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<AppSettingsEntity> observeSettings() {
    final String _sql = "SELECT * FROM app_settings WHERE id = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"app_settings"}, new Callable<AppSettingsEntity>() {
      @Override
      @Nullable
      public AppSettingsEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfNextEamNumber = CursorUtil.getColumnIndexOrThrow(_cursor, "nextEamNumber");
          final int _cursorIndexOfDefaultCallsign = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultCallsign");
          final int _cursorIndexOfDefaultGpsFormat = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultGpsFormat");
          final int _cursorIndexOfDefaultCommsMethod = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultCommsMethod");
          final int _cursorIndexOfTheme = CursorUtil.getColumnIndexOrThrow(_cursor, "theme");
          final int _cursorIndexOfMeshtasticChannelIndex = CursorUtil.getColumnIndexOrThrow(_cursor, "meshtasticChannelIndex");
          final int _cursorIndexOfDefaultLocation = CursorUtil.getColumnIndexOrThrow(_cursor, "defaultLocation");
          final AppSettingsEntity _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final long _tmpNextEamNumber;
            _tmpNextEamNumber = _cursor.getLong(_cursorIndexOfNextEamNumber);
            final String _tmpDefaultCallsign;
            if (_cursor.isNull(_cursorIndexOfDefaultCallsign)) {
              _tmpDefaultCallsign = null;
            } else {
              _tmpDefaultCallsign = _cursor.getString(_cursorIndexOfDefaultCallsign);
            }
            final String _tmpDefaultGpsFormat;
            if (_cursor.isNull(_cursorIndexOfDefaultGpsFormat)) {
              _tmpDefaultGpsFormat = null;
            } else {
              _tmpDefaultGpsFormat = _cursor.getString(_cursorIndexOfDefaultGpsFormat);
            }
            final String _tmpDefaultCommsMethod;
            if (_cursor.isNull(_cursorIndexOfDefaultCommsMethod)) {
              _tmpDefaultCommsMethod = null;
            } else {
              _tmpDefaultCommsMethod = _cursor.getString(_cursorIndexOfDefaultCommsMethod);
            }
            final String _tmpTheme;
            if (_cursor.isNull(_cursorIndexOfTheme)) {
              _tmpTheme = null;
            } else {
              _tmpTheme = _cursor.getString(_cursorIndexOfTheme);
            }
            final int _tmpMeshtasticChannelIndex;
            _tmpMeshtasticChannelIndex = _cursor.getInt(_cursorIndexOfMeshtasticChannelIndex);
            final String _tmpDefaultLocation;
            if (_cursor.isNull(_cursorIndexOfDefaultLocation)) {
              _tmpDefaultLocation = null;
            } else {
              _tmpDefaultLocation = _cursor.getString(_cursorIndexOfDefaultLocation);
            }
            _result = new AppSettingsEntity(_tmpId,_tmpNextEamNumber,_tmpDefaultCallsign,_tmpDefaultGpsFormat,_tmpDefaultCommsMethod,_tmpTheme,_tmpMeshtasticChannelIndex,_tmpDefaultLocation);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
