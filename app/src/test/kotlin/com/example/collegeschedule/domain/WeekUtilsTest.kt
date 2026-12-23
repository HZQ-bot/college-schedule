package com.example.collegeschedule.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekUtilsTest {
  @Test
  fun parseWeeks_handlesAllCommonFormats() {
    assertEquals((1..16).toList(), WeekUtils.parseWeeks("1-16周"))
    assertEquals(listOf(1, 3, 5, 7, 9, 11, 13, 15), WeekUtils.parseWeeks("1-16周(单)"))
    assertEquals(listOf(2, 4, 6, 8, 10, 12, 14, 16), WeekUtils.parseWeeks("2-16周（双）"))
    assertEquals((1..8).toList() + (10..16).toList(), WeekUtils.parseWeeks("1-8,10-16周"))
    assertEquals(listOf(3), WeekUtils.parseWeeks("3周"))
    assertEquals(listOf(1, 2, 3, 4, 6), WeekUtils.parseWeeks("1-4周，6周"))
    assertEquals(listOf(1, 3, 5, 8, 10), WeekUtils.parseWeeks("1-5周(单),8-10周(双)"))
  }

  @Test
  fun currentWeek_and_dateOf_workCorrectly() {
    val start = LocalDate.of(2026, 9, 7) // 周一
    assertEquals(1, WeekUtils.currentWeek(start, LocalDate.of(2026, 9, 7)))
    assertEquals(1, WeekUtils.currentWeek(start, LocalDate.of(2026, 9, 13)))
    assertEquals(2, WeekUtils.currentWeek(start, LocalDate.of(2026, 9, 14)))
    assertEquals(0, WeekUtils.currentWeek(start, LocalDate.of(2026, 9, 6)))
    assertEquals(LocalDate.of(2026, 9, 16), WeekUtils.dateOf(start, week = 2, dayOfWeek = 3))
  }
}
