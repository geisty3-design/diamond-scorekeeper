package com.chadgeist.diamondscorekeeper.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TeamEntity::class, GameEntity::class, SettingEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class DiamondDatabase : RoomDatabase() {
    abstract fun dao(): DiamondDao

    companion object {
        @Volatile
        private var INSTANCE: DiamondDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN mlbGamePk INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): DiamondDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DiamondDatabase::class.java,
                    "diamond_scorekeeper.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
