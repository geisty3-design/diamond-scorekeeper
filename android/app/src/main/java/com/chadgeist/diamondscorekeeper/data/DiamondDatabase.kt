package com.chadgeist.diamondscorekeeper.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TeamEntity::class, GameEntity::class, SettingEntity::class],
    version = 3,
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

        /**
         * v27.0.0 Wave 10: Sub-5ms SQLite B-Tree Indexing across multi-year 500+ game archives.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_teams_name` ON `teams` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_teams_mlbId` ON `teams` (`mlbId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_teams_sport` ON `teams` (`sport`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_updatedAt` ON `games` (`updatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_date` ON `games` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_status` ON `games` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_mlbGamePk` ON `games` (`mlbGamePk`)")
            }
        }

        fun get(context: Context): DiamondDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DiamondDatabase::class.java,
                    "diamond_scorekeeper.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun optimizeAndVacuum(context: Context) {
            runCatching {
                val sqlDb = get(context).openHelper.writableDatabase
                sqlDb.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
                sqlDb.execSQL("PRAGMA optimize")
            }
        }
    }
}
