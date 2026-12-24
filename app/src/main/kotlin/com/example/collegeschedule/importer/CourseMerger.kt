package com.example.collegeschedule.importer

data class WeeklyCellCourse(
  val week: Int,
  val dayOfWeek: Int,
  val period: Int,
  val name: String,
  val teacher: String,
  val room: String,
)

object CourseMerger {

  private data class CourseTimeKey(
    val name: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int,
    val weeks: List<Int>,
  )

  private data class CourseSlotKey(
    val name: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
  )

  private data class WeekDayKey(
    val week: Int,
    val dayOfWeek: Int,
    val name: String,
    val teacher: String,
    val room: String,
  )

  /**
   * 合并同周次、同天、同课程/教师/教室且节次相邻（或重叠）的连堂课，并聚合相同时间段的周次。
   */
  fun mergeConsecutive(courses: List<ParsedCourse>): List<ParsedCourse> {
    if (courses.isEmpty()) return emptyList()

    val exams = courses.filter { it.isExam }
    val normal = courses.filterNot { it.isExam }

    val mergedPeriods = normal
      .groupBy {
        CourseTimeKey(
          name = it.name.trim(),
          teacher = it.teacher.trim(),
          room = it.room.trim(),
          dayOfWeek = it.dayOfWeek,
          weeks = it.weeks.distinct().sorted(),
        )
      }
      .flatMap { (key, list) ->
        val sorted = list.sortedWith(compareBy({ it.startPeriod }, { it.endPeriod }))
        val out = mutableListOf<ParsedCourse>()
        for (item in sorted) {
          val last = out.lastOrNull()
          if (last != null && item.startPeriod <= last.endPeriod + 1) {
            out[out.lastIndex] = last.copy(endPeriod = maxOf(last.endPeriod, item.endPeriod))
          } else {
            out.add(
              item.copy(
                name = key.name,
                teacher = key.teacher,
                room = key.room,
                weeks = key.weeks,
              )
            )
          }
        }
        out
      }

    return mergedPeriods
      .groupBy {
        CourseSlotKey(
          name = it.name,
          teacher = it.teacher,
          room = it.room,
          dayOfWeek = it.dayOfWeek,
          startPeriod = it.startPeriod,
          endPeriod = it.endPeriod,
        )
      }
      .map { (key, list) ->
        val allWeeks = list.flatMap { it.weeks }.distinct().sorted()
        ParsedCourse(
          name = key.name,
          teacher = key.teacher,
          room = key.room,
          dayOfWeek = key.dayOfWeek,
          startPeriod = key.startPeriod,
          endPeriod = key.endPeriod,
          weeks = allWeeks,
        )
      }
      .let { it + exams }
      .sortedWith(compareBy({ it.dayOfWeek }, { it.startPeriod }, { it.name }))
  }

  /**
   * 从按周展开的单元格列表聚合：先按单周合并相邻连堂课，再跨周聚合周次。
   */
  fun aggregateWeeklyEntries(entries: List<WeeklyCellCourse>): List<ParsedCourse> {
    if (entries.isEmpty()) return emptyList()

    val weeklyMerged = entries
      .groupBy {
        WeekDayKey(
          week = it.week,
          dayOfWeek = it.dayOfWeek,
          name = it.name.trim(),
          teacher = it.teacher.trim(),
          room = it.room.trim(),
        )
      }
      .flatMap { (key, list) ->
        val sortedPeriods = list.map { it.period }.distinct().sorted()
        val out = mutableListOf<ParsedCourse>()
        var startP = sortedPeriods.first()
        var endP = startP
        for (i in 1 until sortedPeriods.size) {
          val p = sortedPeriods[i]
          if (p <= endP + 1) {
            endP = p
          } else {
            out.add(
              ParsedCourse(
                name = key.name,
                teacher = key.teacher,
                room = key.room,
                dayOfWeek = key.dayOfWeek,
                startPeriod = startP,
                endPeriod = endP,
                weeks = listOf(key.week),
              )
            )
            startP = p
            endP = p
          }
        }
        out.add(
          ParsedCourse(
            name = key.name,
            teacher = key.teacher,
            room = key.room,
            dayOfWeek = key.dayOfWeek,
            startPeriod = startP,
            endPeriod = endP,
            weeks = listOf(key.week),
          )
        )
        out
      }

    return mergeConsecutive(weeklyMerged)
  }
}
