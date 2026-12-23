package com.example.collegeschedule.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class Course(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val teacher: String = "",
  val room: String = "",
  val dayOfWeek: Int,
  val startPeriod: Int,
  val endPeriod: Int,
  val weeks: String,
  val color: Int,
  val note: String = "",
  val source: String = SOURCE_MANUAL,
) {
  fun weekSet(): Set<Int> =
    weeks.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

  companion object {
    const val SOURCE_IMPORT = "IMPORT"
    const val SOURCE_MANUAL = "MANUAL"
  }
}
