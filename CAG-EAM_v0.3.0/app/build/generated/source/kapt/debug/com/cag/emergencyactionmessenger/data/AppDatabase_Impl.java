package com.cag.emergencyactionmessenger.data;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AppDatabase_Impl extends AppDatabase {
  private volatile AppDao _appDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(6) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `contacts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `displayName` TEXT NOT NULL, `phoneNumber` TEXT NOT NULL, `source` TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `contact_groups` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `group_memberships` (`groupId` INTEGER NOT NULL, `contactId` INTEGER NOT NULL, PRIMARY KEY(`groupId`, `contactId`), FOREIGN KEY(`groupId`) REFERENCES `contact_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`contactId`) REFERENCES `contacts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_group_memberships_groupId` ON `group_memberships` (`groupId`)");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_group_memberships_contactId` ON `group_memberships` (`contactId`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `sent_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eamNumber` INTEGER NOT NULL, `groupId` INTEGER, `recipientName` TEXT NOT NULL, `recipientNumber` TEXT NOT NULL, `body` TEXT NOT NULL, `status` TEXT NOT NULL, `sendChannel` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `error` TEXT)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `received_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eamNumber` INTEGER, `senderNumber` TEXT NOT NULL, `senderName` TEXT, `body` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `app_settings` (`id` INTEGER NOT NULL, `nextEamNumber` INTEGER NOT NULL, `defaultCallsign` TEXT NOT NULL, `defaultGpsFormat` TEXT NOT NULL, `defaultCommsMethod` TEXT NOT NULL, `theme` TEXT NOT NULL, `meshtasticChannelIndex` INTEGER NOT NULL, `defaultLocation` TEXT NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '32cd2eacfcf8ba58b07e431f733fc7e7')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `contacts`");
        db.execSQL("DROP TABLE IF EXISTS `contact_groups`");
        db.execSQL("DROP TABLE IF EXISTS `group_memberships`");
        db.execSQL("DROP TABLE IF EXISTS `sent_messages`");
        db.execSQL("DROP TABLE IF EXISTS `received_messages`");
        db.execSQL("DROP TABLE IF EXISTS `app_settings`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        db.execSQL("PRAGMA foreign_keys = ON");
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsContacts = new HashMap<String, TableInfo.Column>(4);
        _columnsContacts.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsContacts.put("displayName", new TableInfo.Column("displayName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsContacts.put("phoneNumber", new TableInfo.Column("phoneNumber", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsContacts.put("source", new TableInfo.Column("source", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysContacts = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesContacts = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoContacts = new TableInfo("contacts", _columnsContacts, _foreignKeysContacts, _indicesContacts);
        final TableInfo _existingContacts = TableInfo.read(db, "contacts");
        if (!_infoContacts.equals(_existingContacts)) {
          return new RoomOpenHelper.ValidationResult(false, "contacts(com.cag.emergencyactionmessenger.data.ContactEntity).\n"
                  + " Expected:\n" + _infoContacts + "\n"
                  + " Found:\n" + _existingContacts);
        }
        final HashMap<String, TableInfo.Column> _columnsContactGroups = new HashMap<String, TableInfo.Column>(2);
        _columnsContactGroups.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsContactGroups.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysContactGroups = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesContactGroups = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoContactGroups = new TableInfo("contact_groups", _columnsContactGroups, _foreignKeysContactGroups, _indicesContactGroups);
        final TableInfo _existingContactGroups = TableInfo.read(db, "contact_groups");
        if (!_infoContactGroups.equals(_existingContactGroups)) {
          return new RoomOpenHelper.ValidationResult(false, "contact_groups(com.cag.emergencyactionmessenger.data.ContactGroupEntity).\n"
                  + " Expected:\n" + _infoContactGroups + "\n"
                  + " Found:\n" + _existingContactGroups);
        }
        final HashMap<String, TableInfo.Column> _columnsGroupMemberships = new HashMap<String, TableInfo.Column>(2);
        _columnsGroupMemberships.put("groupId", new TableInfo.Column("groupId", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsGroupMemberships.put("contactId", new TableInfo.Column("contactId", "INTEGER", true, 2, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysGroupMemberships = new HashSet<TableInfo.ForeignKey>(2);
        _foreignKeysGroupMemberships.add(new TableInfo.ForeignKey("contact_groups", "CASCADE", "NO ACTION", Arrays.asList("groupId"), Arrays.asList("id")));
        _foreignKeysGroupMemberships.add(new TableInfo.ForeignKey("contacts", "CASCADE", "NO ACTION", Arrays.asList("contactId"), Arrays.asList("id")));
        final HashSet<TableInfo.Index> _indicesGroupMemberships = new HashSet<TableInfo.Index>(2);
        _indicesGroupMemberships.add(new TableInfo.Index("index_group_memberships_groupId", false, Arrays.asList("groupId"), Arrays.asList("ASC")));
        _indicesGroupMemberships.add(new TableInfo.Index("index_group_memberships_contactId", false, Arrays.asList("contactId"), Arrays.asList("ASC")));
        final TableInfo _infoGroupMemberships = new TableInfo("group_memberships", _columnsGroupMemberships, _foreignKeysGroupMemberships, _indicesGroupMemberships);
        final TableInfo _existingGroupMemberships = TableInfo.read(db, "group_memberships");
        if (!_infoGroupMemberships.equals(_existingGroupMemberships)) {
          return new RoomOpenHelper.ValidationResult(false, "group_memberships(com.cag.emergencyactionmessenger.data.GroupMembershipEntity).\n"
                  + " Expected:\n" + _infoGroupMemberships + "\n"
                  + " Found:\n" + _existingGroupMemberships);
        }
        final HashMap<String, TableInfo.Column> _columnsSentMessages = new HashMap<String, TableInfo.Column>(10);
        _columnsSentMessages.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("eamNumber", new TableInfo.Column("eamNumber", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("groupId", new TableInfo.Column("groupId", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("recipientName", new TableInfo.Column("recipientName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("recipientNumber", new TableInfo.Column("recipientNumber", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("body", new TableInfo.Column("body", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("status", new TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("sendChannel", new TableInfo.Column("sendChannel", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("timestampMillis", new TableInfo.Column("timestampMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSentMessages.put("error", new TableInfo.Column("error", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSentMessages = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSentMessages = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSentMessages = new TableInfo("sent_messages", _columnsSentMessages, _foreignKeysSentMessages, _indicesSentMessages);
        final TableInfo _existingSentMessages = TableInfo.read(db, "sent_messages");
        if (!_infoSentMessages.equals(_existingSentMessages)) {
          return new RoomOpenHelper.ValidationResult(false, "sent_messages(com.cag.emergencyactionmessenger.data.SentMessageEntity).\n"
                  + " Expected:\n" + _infoSentMessages + "\n"
                  + " Found:\n" + _existingSentMessages);
        }
        final HashMap<String, TableInfo.Column> _columnsReceivedMessages = new HashMap<String, TableInfo.Column>(8);
        _columnsReceivedMessages.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("eamNumber", new TableInfo.Column("eamNumber", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("senderNumber", new TableInfo.Column("senderNumber", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("senderName", new TableInfo.Column("senderName", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("body", new TableInfo.Column("body", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("timestampMillis", new TableInfo.Column("timestampMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("latitude", new TableInfo.Column("latitude", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsReceivedMessages.put("longitude", new TableInfo.Column("longitude", "REAL", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysReceivedMessages = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesReceivedMessages = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoReceivedMessages = new TableInfo("received_messages", _columnsReceivedMessages, _foreignKeysReceivedMessages, _indicesReceivedMessages);
        final TableInfo _existingReceivedMessages = TableInfo.read(db, "received_messages");
        if (!_infoReceivedMessages.equals(_existingReceivedMessages)) {
          return new RoomOpenHelper.ValidationResult(false, "received_messages(com.cag.emergencyactionmessenger.data.ReceivedMessageEntity).\n"
                  + " Expected:\n" + _infoReceivedMessages + "\n"
                  + " Found:\n" + _existingReceivedMessages);
        }
        final HashMap<String, TableInfo.Column> _columnsAppSettings = new HashMap<String, TableInfo.Column>(8);
        _columnsAppSettings.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("nextEamNumber", new TableInfo.Column("nextEamNumber", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("defaultCallsign", new TableInfo.Column("defaultCallsign", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("defaultGpsFormat", new TableInfo.Column("defaultGpsFormat", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("defaultCommsMethod", new TableInfo.Column("defaultCommsMethod", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("theme", new TableInfo.Column("theme", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("meshtasticChannelIndex", new TableInfo.Column("meshtasticChannelIndex", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppSettings.put("defaultLocation", new TableInfo.Column("defaultLocation", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysAppSettings = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesAppSettings = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoAppSettings = new TableInfo("app_settings", _columnsAppSettings, _foreignKeysAppSettings, _indicesAppSettings);
        final TableInfo _existingAppSettings = TableInfo.read(db, "app_settings");
        if (!_infoAppSettings.equals(_existingAppSettings)) {
          return new RoomOpenHelper.ValidationResult(false, "app_settings(com.cag.emergencyactionmessenger.data.AppSettingsEntity).\n"
                  + " Expected:\n" + _infoAppSettings + "\n"
                  + " Found:\n" + _existingAppSettings);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "32cd2eacfcf8ba58b07e431f733fc7e7", "6c5d4cad9d5130368eb8c35cf38286e7");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "contacts","contact_groups","group_memberships","sent_messages","received_messages","app_settings");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    final boolean _supportsDeferForeignKeys = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP;
    try {
      if (!_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA foreign_keys = FALSE");
      }
      super.beginTransaction();
      if (_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA defer_foreign_keys = TRUE");
      }
      _db.execSQL("DELETE FROM `contacts`");
      _db.execSQL("DELETE FROM `contact_groups`");
      _db.execSQL("DELETE FROM `group_memberships`");
      _db.execSQL("DELETE FROM `sent_messages`");
      _db.execSQL("DELETE FROM `received_messages`");
      _db.execSQL("DELETE FROM `app_settings`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      if (!_supportsDeferForeignKeys) {
        _db.execSQL("PRAGMA foreign_keys = TRUE");
      }
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(AppDao.class, AppDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public AppDao dao() {
    if (_appDao != null) {
      return _appDao;
    } else {
      synchronized(this) {
        if(_appDao == null) {
          _appDao = new AppDao_Impl(this);
        }
        return _appDao;
      }
    }
  }
}
