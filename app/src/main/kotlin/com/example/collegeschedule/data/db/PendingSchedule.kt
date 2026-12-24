package com.example.collegeschedule.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_schedules")
data class PendingSchedule(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val sourceApp: String,
  val sender: String,
  val rawText: String,
  val title: String,
  val location: String = "",
  val startMillis: Long,
  val endMillis: Long,
  val allDay: Boolean = false,
  val fingerprint: String,
  val createdAt: Long = System.currentTimeMillis(),
)
