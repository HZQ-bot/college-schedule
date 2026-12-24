package com.example.collegeschedule.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [Course::class, ScheduleEvent::class, PendingSchedule::class],
  version = 2,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun courseDao(): CourseDao
  abstract fun eventDao(): EventDao
  abstract fun pendingScheduleDao(): PendingScheduleDao

  companion object {
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `pending_schedules` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `sourceApp` TEXT NOT NULL,
            `sender` TEXT NOT NULL,
            `rawText` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `location` TEXT NOT NULL,
            `startMillis` INTEGER NOT NULL,
            `endMillis` INTEGER NOT NULL,
            `allDay` INTEGER NOT NULL,
            `fingerprint` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }
  }
}
