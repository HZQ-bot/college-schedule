package com.example.collegeschedule.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class ScheduleEvent(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val location: String = "",
  val note: String = "",
  val startMillis: Long,
  val endMillis: Long,
  val allDay: Boolean = false,
  val remindMinutes: Int? = 15,
  val done: Boolean = false,
  val color: Int,
)
