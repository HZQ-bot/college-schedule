package com.example.collegeschedule.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingScheduleDao {
  @Query("SELECT * FROM pending_schedules ORDER BY createdAt DESC")
  fun observeAll(): Flow<List<PendingSchedule>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(item: PendingSchedule): Long

  @Query("DELETE FROM pending_schedules WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("SELECT COUNT(*) FROM pending_schedules WHERE fingerprint = :fingerprint")
  suspend fun countByFingerprint(fingerprint: String): Int

  @Query("DELETE FROM pending_schedules")
  suspend fun clearAll()
}
