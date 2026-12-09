package com.boxtap.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [PickupEntity::class, LockerLinkEntity::class], version = 3, exportSchema = false)
@TypeConverters(PickupConverters::class)
abstract class BoxTapDatabase : RoomDatabase() {
    abstract fun pickupDao(): PickupDao
    abstract fun lockerLinkDao(): LockerLinkDao

    companion object {
        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pickups ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS locker_links (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        keyword TEXT NOT NULL,
                        url TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: BoxTapDatabase? = null

        fun getInstance(context: Context): BoxTapDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                BoxTapDatabase::class.java,
                "boxtap.db",
            ).addMigrations(migration1To2, MIGRATION_2_3).build().also { instance = it }
        }
    }
}
