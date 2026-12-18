package com.scrollbreaker.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [UsageDayEntity::class, LockSessionEntity::class, IntentEventEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class ScrollBreakerDatabase : RoomDatabase() {
    abstract fun usageDayDao(): UsageDayDao
    abstract fun lockSessionDao(): LockSessionDao
    abstract fun intentEventDao(): IntentEventDao

    companion object {
        /**
         * v1 stored lock levels, emergency passes, friction types and streak/bypass
         * fields. v2 kept raw daily usage and cooldown timestamps. This migration only
         * adds the monotonic timing columns needed for clock-tamper resistance.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `usage_days_new` (`date` TEXT NOT NULL, `instagramSeconds` INTEGER NOT NULL, `pickups` INTEGER NOT NULL, PRIMARY KEY(`date`))",
                )
                db.execSQL(
                    "INSERT INTO `usage_days_new` (`date`, `instagramSeconds`, `pickups`) SELECT `date`, `instagramSeconds`, `pickups` FROM `usage_days`",
                )
                db.execSQL("DROP TABLE `usage_days`")
                db.execSQL("ALTER TABLE `usage_days_new` RENAME TO `usage_days`")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lock_sessions_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startedAt` INTEGER NOT NULL, `endsAt` INTEGER NOT NULL, `completedAt` INTEGER)",
                )
                db.execSQL(
                    "INSERT INTO `lock_sessions_new` (`id`, `startedAt`, `endsAt`, `completedAt`) " +
                        "SELECT `id`, `startedAt`, `endsAt`, " +
                        "CASE WHEN `status` = 'ACTIVE' THEN NULL ELSE COALESCE(`completedAt`, `endsAt`) END " +
                        "FROM `lock_sessions`",
                )
                db.execSQL("DROP TABLE `lock_sessions`")
                db.execSQL("ALTER TABLE `lock_sessions_new` RENAME TO `lock_sessions`")
            }
        }

        /**
         * Adds monotonic timing to existing locks. Legacy rows get zeroed monotonic
         * columns and are re-based conservatively (never shortened by the wall clock)
         * the next time the repository observes them.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lock_sessions_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`startedAt` INTEGER NOT NULL, " +
                        "`endsAt` INTEGER NOT NULL, " +
                        "`startedAtElapsed` INTEGER NOT NULL, " +
                        "`endsAtElapsed` INTEGER NOT NULL, " +
                        "`lastObservedElapsed` INTEGER NOT NULL, " +
                        "`bootCount` INTEGER NOT NULL, " +
                        "`completedAt` INTEGER)",
                )
                db.execSQL(
                    "INSERT INTO `lock_sessions_new` (" +
                        "`id`, `startedAt`, `endsAt`, `startedAtElapsed`, `endsAtElapsed`, " +
                        "`lastObservedElapsed`, `bootCount`, `completedAt`) " +
                        "SELECT `id`, `startedAt`, `endsAt`, 0, 0, 0, -1, `completedAt` " +
                        "FROM `lock_sessions`",
                )
                db.execSQL("DROP TABLE `lock_sessions`")
                db.execSQL("ALTER TABLE `lock_sessions_new` RENAME TO `lock_sessions`")
            }
        }

        /**
         * v1.1.0 adds the local intent log used by the "Why did I open Instagram?"
         * prompt. No existing data is touched.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `intent_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `reason` TEXT NOT NULL, `occurredAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_intent_events_occurredAt` ON `intent_events` (`occurredAt`)",
                )
            }
        }

        @Volatile
        private var instance: ScrollBreakerDatabase? = null

        fun get(context: Context): ScrollBreakerDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScrollBreakerDatabase::class.java,
                    "scrollbreaker.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}
