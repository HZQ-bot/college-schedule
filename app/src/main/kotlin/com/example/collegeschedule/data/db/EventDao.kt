package com.example.collegeschedule.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
  @Query("SELECT * FROM events ORDER BY startMillis ASC")
  fun observeAll(): Flow<List<ScheduleEvent>>

  @Query("SELECT * FROM events WHERE startMillis >= :startMillis AND startMillis < :endMillis ORDER BY startMillis ASC")
  fun observeBetween(startMillis: Long, endMillis: Long): Flow<List<ScheduleEvent>>

  @Query("SELECT * FROM events ORDER BY startMillis ASC")
  suspend fun getAllOnce(): List<ScheduleEvent>

  @Query("SELECT * FROM events WHERE id = :id")
  suspend fun getById(id: Long): ScheduleEvent?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(event: ScheduleEvent): Long

  @Query("DELETE FROM events WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("UPDATE events SET done = :done WHERE id = :id")
  suspend fun setDone(id: Long, done: Boolean)

  @Query("SELECT * FROM events WHERE title = :title AND ABS(startMillis - :startMillis) <= 900000 LIMIT 1")
  suspend fun findSimilar(title: String, startMillis: Long): ScheduleEvent?
}
