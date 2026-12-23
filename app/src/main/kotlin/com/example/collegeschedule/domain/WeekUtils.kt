package com.example.collegeschedule.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object WeekUtils {
  fun currentWeek(semesterStart: LocalDate, today: LocalDate = LocalDate.now()): Int {
    val startMonday = semesterStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = ChronoUnit.DAYS.between(startMonday, today)
    return Math.floorDiv(days, 7L).toInt() + 1
  }

  fun dateOf(semesterStart: LocalDate, week: Int, dayOfWeek: Int): LocalDate {
    val startMonday = semesterStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return startMonday.plusWeeks((week - 1).toLong()).plusDays((dayOfWeek - 1).toLong())
  }

  /**
   * 解析周次表达式，例如：
   * "1-16周"、"1-16周(单)"、"2-16周(双)"、"1-8,10-16周"、"3周"、"1-4周,6周"
   */
  fun parseWeeks(text: String): List<Int> {
    if (text.isBlank()) return emptyList()
    val normalized = text
      .replace("（", "(")
      .replace("）", ")")
      .replace("，", ",")
      .replace("、", ",")
      .replace("—", "-")
      .replace("~", "-")
      .replace("至", "-")

    val result = sortedSetOf<Int>()
    for (segment in normalized.split(",")) {
      val s = segment.trim()
      if (s.isEmpty()) continue
      val oddOnly = s.contains("单")
      val evenOnly = s.contains("双")
      val cleaned = s
        .replace(Regex("\\([^)]*\\)"), "")
        .replace("周", "")
        .replace("单", "")
        .replace("双", "")
        .trim()
      if (cleaned.isEmpty()) continue

      val rangeParts = cleaned.split("-")
      val weeksInSegment = when (rangeParts.size) {
        1 -> {
          val n = rangeParts[0].trim().toIntOrNull()
          if (n != null && n > 0) listOf(n) else emptyList()
        }
        2 -> {
          val start = rangeParts[0].trim().toIntOrNull()
          val end = rangeParts[1].trim().toIntOrNull()
          if (start != null && end != null && start > 0 && end >= start) {
            (start..end).toList()
          } else {
            emptyList()
          }
        }
        else -> emptyList()
      }

      for (w in weeksInSegment) {
        when {
          oddOnly -> if (w % 2 == 1) result.add(w)
          evenOnly -> if (w % 2 == 0) result.add(w)
          else -> result.add(w)
        }
      }
    }
    return result.toList()
  }

  fun formatWeeks(weeks: Collection<Int>): String {
    val sorted = weeks.filter { it > 0 }.distinct().sorted()
    if (sorted.isEmpty()) return "未选择"
    val ranges = mutableListOf<String>()
    var start = sorted.first()
    var prev = start
    for (i in 1 until sorted.size) {
      val cur = sorted[i]
      if (cur == prev + 1) {
        prev = cur
      } else {
        ranges.add(if (start == prev) "$start" else "$start-$prev")
        start = cur
        prev = cur
      }
    }
    ranges.add(if (start == prev) "$start" else "$start-$prev")
    return ranges.joinToString(",") + "周"
  }
}
