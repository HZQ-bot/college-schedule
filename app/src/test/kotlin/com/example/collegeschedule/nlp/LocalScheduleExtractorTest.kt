package com.example.collegeschedule.nlp

import com.example.collegeschedule.data.settings.AppSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalScheduleExtractorTest {
  private val zone = ZoneId.of("Asia/Shanghai")
  private val now = LocalDateTime.of(2026, 12, 24, 10, 0) // 周四

  @Test
  fun extract_relativeDateAndChineseTime_parsesCorrectly() {
    val msg = "各位同学，明天下午3点半在教学楼A-203进行课程答疑，请准时参加。"
    val result = LocalScheduleExtractor.extract(msg, sender = "班级通知群", sourceApp = "QQ", now = now, zone = zone)
    assertNotNull(result)
    val zdt = Instant.ofEpochMilli(result!!.startMillis).atZone(zone)
    assertEquals(LocalDate.of(2026, 12, 25), zdt.toLocalDate())
    assertEquals(LocalTime.of(15, 30), zdt.toLocalTime())
    assertEquals("教学楼A-203", result.location)
    assertFalse(result.allDay)
  }

  @Test
  fun extract_nextWeekAndTencentMeeting_parsesCorrectly() {
    val msg = "【组会通知】下周二晚7点线上开会，腾讯会议号：123 456 789，请提前准备汇报。"
    val result = LocalScheduleExtractor.extract(msg, sender = "实验室群", sourceApp = "QQ", now = now, zone = zone)
    assertNotNull(result)
    val zdt = Instant.ofEpochMilli(result!!.startMillis).atZone(zone)
    assertEquals(LocalDate.of(2026, 12, 29), zdt.toLocalDate())
    assertEquals(LocalTime.of(19, 0), zdt.toLocalTime())
    assertEquals("组会通知", result.title)
    assertEquals("腾讯会议 123 456 789", result.location)
  }

  @Test
  fun extract_periodRange_usesPeriodTimes() {
    val msg = "通知：明天第3-4节调课到B2-101上课。"
    val result = LocalScheduleExtractor.extract(
      msg,
      periodTimes = AppSettings.DEFAULT_PERIOD_TIMES,
      now = now,
      zone = zone,
    )
    assertNotNull(result)
    val startZdt = Instant.ofEpochMilli(result!!.startMillis).atZone(zone)
    val endZdt = Instant.ofEpochMilli(result.endMillis).atZone(zone)
    assertEquals(LocalDate.of(2026, 12, 25), startZdt.toLocalDate())
    assertEquals(LocalTime.of(10, 0), startZdt.toLocalTime())
    assertEquals(LocalTime.of(11, 40), endZdt.toLocalTime())
    assertEquals("B2-101", result.location)
  }

  @Test
  fun extract_explicitDateAndRange_parsesCorrectly() {
    val msg = "12月28日 14:00-16:00 地点：实验楼305，开展软件测试实验。"
    val result = LocalScheduleExtractor.extract(msg, now = now, zone = zone)
    assertNotNull(result)
    val startZdt = Instant.ofEpochMilli(result!!.startMillis).atZone(zone)
    val endZdt = Instant.ofEpochMilli(result.endMillis).atZone(zone)
    assertEquals(LocalDate.of(2026, 12, 28), startZdt.toLocalDate())
    assertEquals(LocalTime.of(14, 0), startZdt.toLocalTime())
    assertEquals(LocalTime.of(16, 0), endZdt.toLocalTime())
    assertEquals("实验楼305", result.location)
  }

  @Test
  fun messageFilter_filtersNoiseAndRespectsLists() {
    val settings = AppSettings(
      senderWhitelist = "班级群,教务",
      keywordBlacklist = "拼车,代拿",
    )
    assertTrue(MessageFilter.shouldProcess("QQ", "2026班级群", "明天下午3点在A1-101开班会", settings))
    assertFalse(MessageFilter.shouldProcess("QQ", "闲聊群", "明天下午3点在A1-101开班会", settings))
    assertFalse(MessageFilter.shouldProcess("QQ", "2026班级群", "明天下午3点有人拼车去机场吗", settings))
    assertFalse(MessageFilter.shouldProcess("QQ", "2026班级群", "哈哈哈哈哈好的收到", settings))
    assertFalse(MessageFilter.shouldProcess("学习通", "通知", "[图片]", settings))
    assertTrue(MessageFilter.shouldProcess("学习通", "教务课程", "您有一份新作业待完成，截止12月28日", settings))
  }

  @Test
  fun aiJsonParser_handlesMarkdownFenceAndNotSchedule() {
    val fenced = """
      ```json
      {"is_schedule":true,"title":"高等数学测验","date":"2026-12-30","start_time":"09:00","end_time":"10:30","all_day":false,"location":"C1-202"}
      ```
    """.trimIndent()
    val parsed = AiScheduleExtractor.parseAiJsonResponse(fenced, "原文", "QQ · 班群", zone)
    assertTrue(parsed is AiParseResult.Extracted)
    val s = (parsed as AiParseResult.Extracted).schedule
    assertEquals("高等数学测验", s.title)
    assertEquals("C1-202", s.location)
    assertEquals(LocalTime.of(9, 0), Instant.ofEpochMilli(s.startMillis).atZone(zone).toLocalTime())

    val notSchedule = AiScheduleExtractor.parseAiJsonResponse("""{"is_schedule":false}""", "晚上吃啥", "", zone)
    assertEquals(AiParseResult.NotSchedule, notSchedule)
  }
}
