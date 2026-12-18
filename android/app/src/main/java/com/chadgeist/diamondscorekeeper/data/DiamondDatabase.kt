package com.chadgeist.diamondscorekeeper.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TeamEntity::class, GameEntity::class, SettingEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DiamondDatabase : RoomDatabase() {
    abstract fun dao(): DiamondDao

    companion object {
        @Volatile
        private var INSTANCE: DiamondDatabase? = null

        fun get(context: Context): DiamondDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DiamondDatabase::class.java,
                    "diamond_scorekeeper.db",
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
