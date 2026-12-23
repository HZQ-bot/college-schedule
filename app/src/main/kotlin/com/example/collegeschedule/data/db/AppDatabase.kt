package com.example.collegeschedule.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
  entities = [Course::class, ScheduleEvent::class],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun courseDao(): CourseDao
  abstract fun eventDao(): EventDao
}
