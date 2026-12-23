package com.example.collegeschedule.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
  @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startPeriod ASC")
  fun observeAll(): Flow<List<Course>>

  @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startPeriod ASC")
  suspend fun getAllOnce(): List<Course>

  @Query("SELECT * FROM courses WHERE id = :id")
  suspend fun getById(id: Long): Course?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(course: Course): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(courses: List<Course>)

  @Delete
  suspend fun delete(course: Course)

  @Query("DELETE FROM courses WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM courses WHERE source = :source")
  suspend fun deleteBySource(source: String)

  @Transaction
  suspend fun replaceImported(courses: List<Course>) {
    deleteBySource(Course.SOURCE_IMPORT)
    if (courses.isNotEmpty()) {
      insertAll(courses)
    }
  }
}
