package com.cag.emergencyactionmessenger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ContactEntity::class,
        ContactGroupEntity::class,
        GroupMembershipEntity::class,
        SentMessageEntity::class,
        ReceivedMessageEntity::class,
        AppSettingsEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        // Preserve contacts/groups through version bumps.
        // Versions 1-3 are pre-production; destructive migration is acceptable for those.
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sent_messages ADD COLUMN sendChannel TEXT NOT NULL DEFAULT 'SMS'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN meshtasticChannelIndex INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN defaultLocation TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE received_messages ADD COLUMN callsign TEXT")
                db.execSQL("ALTER TABLE received_messages ADD COLUMN securityStatus TEXT")
                db.execSQL("ALTER TABLE received_messages ADD COLUMN securityCapability TEXT")
                db.execSQL("ALTER TABLE received_messages ADD COLUMN preparedness TEXT")
                db.execSQL("ALTER TABLE received_messages ADD COLUMN medicalStatus TEXT")
                db.execSQL("ALTER TABLE received_messages ADD COLUMN mobilityStatus TEXT")
                db.execSQL("ALTER TABLE received_messages ADD COLUMN commsStatus TEXT")
            }
        }

        // Records how each received EAM arrived. Older rows are worked out from the sender:
        // the internet channel stores "net:<id>", paste-in "MANUAL_PASTE", mesh a "!<node>" id.
        // Text EAMs default to SMS; RCS ones saved before this version cannot be told apart.
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE received_messages ADD COLUMN receiveChannel TEXT NOT NULL DEFAULT 'SMS'")
                db.execSQL("UPDATE received_messages SET receiveChannel = 'Internet' WHERE senderNumber LIKE 'net:%'")
                db.execSQL("UPDATE received_messages SET receiveChannel = 'Pasted' WHERE senderNumber = 'MANUAL_PASTE'")
                db.execSQL("UPDATE received_messages SET receiveChannel = 'Mesh' WHERE senderNumber LIKE '!%' OR senderNumber = 'mesh'")
            }
        }

        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "cag_eam.db")
                .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .fallbackToDestructiveMigrationFrom(1, 2, 3)
                .build()
                .also { INSTANCE = it }
        }
    }
}
