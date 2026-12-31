package edu.bistu.cs4029.ibistu.login

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import edu.bistu.cs4029.ibistu.schedule.model.MajorPlanCacheEntity
import edu.bistu.cs4029.ibistu.schedule.model.MajorPlanDao
import edu.bistu.cs4029.ibistu.schedule.model.NoticeCacheEntity
import edu.bistu.cs4029.ibistu.schedule.model.NoticeDao
import edu.bistu.cs4029.ibistu.schedule.model.ScheduleCacheEntity
import edu.bistu.cs4029.ibistu.schedule.model.ScheduleDao
import edu.bistu.cs4029.ibistu.schedule.model.ExamCacheEntity
import edu.bistu.cs4029.ibistu.schedule.model.ExamDao

@Database(
    entities = [
        ScheduleCacheEntity::class, ExamCacheEntity::class,
        MajorPlanCacheEntity::class, NoticeCacheEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun scheduleDao(): ScheduleDao
    abstract fun examDao(): ExamDao
    abstract val majorPlanDao: MajorPlanDao
    abstract val noticeDao: NoticeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Migration 1→2：新增 schedule_cache 表。 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedule_cache` (
                        `id` INTEGER NOT NULL,
                        `term_name` TEXT NOT NULL,
                        `term_code` TEXT NOT NULL,
                        `json_hash` TEXT NOT NULL,
                        `courses_json` TEXT NOT NULL,
                        `term_weeks_json` TEXT NOT NULL DEFAULT '{}',
                        `cached_at` INTEGER NOT NULL DEFAULT 0,
                        `week_range_end` INTEGER NOT NULL DEFAULT 20,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** Migration 2→3：新增 exam_cache 表。 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exam_cache` (
                        `id` INTEGER NOT NULL,
                        `term_code` TEXT NOT NULL,
                        `json_hash` TEXT NOT NULL,
                        `exams_json` TEXT NOT NULL,
                        `cached_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** Migration 3→5：新增 major_plan_cache / notice_cache 表。 */
        private val MIGRATION_3_5 = object : Migration(3, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `major_plan_cache` (
                        `id` INTEGER NOT NULL,
                        `major_name` TEXT NOT NULL,
                        `json_hash` TEXT NOT NULL,
                        `major_plan_json` TEXT NOT NULL,
                        `cached_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notice_cache` (
                        `id` INTEGER NOT NULL,
                        `json_hash` TEXT NOT NULL,
                        `notices_json` TEXT NOT NULL,
                        `cached_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** Migration 4→5：删除旧 cookies 表（保留书包上下文），并补齐缓存表。 */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `cookies`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `major_plan_cache` (
                        `id` INTEGER NOT NULL,
                        `major_name` TEXT NOT NULL,
                        `json_hash` TEXT NOT NULL,
                        `major_plan_json` TEXT NOT NULL,
                        `cached_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notice_cache` (
                        `id` INTEGER NOT NULL,
                        `json_hash` TEXT NOT NULL,
                        `notices_json` TEXT NOT NULL,
                        `cached_at` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ibistu.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_5,
                        MIGRATION_4_5
                    )
                    .fallbackToDestructiveMigration(false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

