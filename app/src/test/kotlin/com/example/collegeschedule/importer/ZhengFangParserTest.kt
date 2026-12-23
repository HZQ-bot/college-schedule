package com.example.collegeschedule.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZhengFangParserTest {
  @Test
  fun parse_zhengfangGridSample_extractsCoursesCorrectly() {
    val html = javaClass.classLoader!!.getResource("zhengfang_grid.html")!!.readText()
    val parser = ZhengFangParser()
    assertTrue(parser.canParse(html))

    val courses = TimetableParserRegistry.parse(html)
    assertEquals(2, courses.size)

    val math = courses[0]
    assertEquals("高等数学", math.name)
    assertEquals(1, math.dayOfWeek)
    assertEquals(1, math.startPeriod)
    assertEquals(2, math.endPeriod)
    assertEquals((1..16).toList(), math.weeks)
    assertEquals("教2-101", math.room)
    assertEquals("张三", math.teacher)

    val english = courses[1]
    assertEquals("大学英语", english.name)
    assertEquals(3, english.dayOfWeek)
    assertEquals(5, english.startPeriod)
    assertEquals(6, english.endPeriod)
    assertEquals(listOf(2, 4, 6, 8, 10, 12, 14, 16), english.weeks)
    assertEquals("教3-202", english.room)
    assertEquals("李四", english.teacher)
  }
}
