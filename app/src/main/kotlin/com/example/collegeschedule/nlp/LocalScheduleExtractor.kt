package com.example.collegeschedule.nlp

import com.example.collegeschedule.data.settings.PeriodTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object LocalScheduleExtractor {
  private val FULL_DATE_REGEX = Regex("(\\d{4})\\s*[年\\-/]\\s*(\\d{1,2})\\s*[月\\-/]\\s*(\\d{1,2})\\s*日?")
  private val MONTH_DAY_REGEX = Regex("(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*[日号]?")
  private val WEEK_DAY_REGEX = Regex("(下周|本周|这周)?(?:星期|周)([一二三四五六日天末])")

  private val TIME_RANGE_24_REGEX = Regex("(\\d{1,2})[:：](\\d{2})\\s*[-~至到—]\\s*(\\d{1,2})[:：](\\d{2})")
  private val CN_TIME_RANGE_REGEX = Regex(
    "(早上|上午|中午|下午|晚上|傍晚|今晚|今早|明早|明晚|早|晚)?\\s*([0-9一二两三四五六七八九十]{1,3})\\s*点\\s*(半|\\d{1,2}分?)?\\s*[-~至到—]\\s*(早上|上午|中午|下午|晚上|傍晚|早|晚)?\\s*([0-9一二两三四五六七八九十]{1,3})\\s*点\\s*(半|\\d{1,2}分?)?"
  )
  private val TIME_24_REGEX = Regex("(?<!\\d)(\\d{1,2})[:：](\\d{2})(?!\\d)")
  private val CN_TIME_REGEX = Regex(
    "(早上|上午|中午|下午|晚上|傍晚|今晚|今早|明早|明晚|早|晚)?\\s*([0-9一二两三四五六七八九十]{1,3})\\s*点\\s*(半|\\d{1,2}分?)?"
  )
  private val PERIOD_REGEX = Regex("第?\\s*(\\d{1,2})(?:\\s*[-~至到]\\s*(\\d{1,2}))?\\s*节")

  private val EXPLICIT_LOC_REGEX = Regex("(?:上课|开会|集合|考试)?(?:地点|教室|考场|地址|会议室)\\s*[：:为在]?\\s*([^\\n，。；,;！!]{2,28})")
  private val TENCENT_MEETING_REGEX = Regex("腾讯会议(?:号|ID|id)?\\s*[：:\\s]*(\\d{3}[\\s-]?\\d{3}[\\s-]?\\d{3,4})")
  private val IN_PLACE_REGEX = Regex("在\\s*((?:[A-Za-z0-9一二三四五六七八九十\\-]{0,12}(?:教学楼|实验楼|综合楼|图书馆|体育馆|报告厅|会议室|教室|操场|实验室|礼堂|广场)[A-Za-z0-9\\-一二三四五六七八九十号室]*)|线上|[A-Za-z]?\\d{1,2}-\\d{2,4})")
  private val ROOM_CODE_REGEX = Regex("(?<![\\d:-])([A-Za-z]?[一二三四五六七八九十0-9]{1,2}-[0-9]{3,4})(?![\\d:])")

  private val DEADLINE_HINT_REGEX = Regex("截止|上交|提交|交作业|前交|之前完成|前完成")

  fun extract(
    text: String,
    sender: String = "",
    sourceApp: String = "",
    periodTimes: List<PeriodTime> = emptyList(),
    now: LocalDateTime = LocalDateTime.now(),
    zone: ZoneId = ZoneId.systemDefault(),
  ): ExtractedSchedule? {
    val clean = text.trim()
    if (clean.isEmpty()) return null

    val today = now.toLocalDate()
    val parsedDate = parseDate(clean, today)
    val parsedTime = parseTimeRange(clean, periodTimes)

    if (parsedDate == null && parsedTime == null) return null

    val finalDate = parsedDate ?: today
    val allDay: Boolean
    val startTime: LocalTime
    val endTime: LocalTime

    if (parsedTime != null) {
      allDay = false
      startTime = parsedTime.first
      endTime = parsedTime.second
    } else if (DEADLINE_HINT_REGEX.containsMatchIn(clean)) {
      allDay = false
      startTime = LocalTime.of(23, 0)
      endTime = LocalTime.of(23, 59)
    } else {
      allDay = true
      startTime = LocalTime.MIN
      endTime = LocalTime.of(23, 59)
    }

    val startMillis = finalDate.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
    val endMillis = finalDate.atTime(endTime).atZone(zone).toInstant().toEpochMilli()
      .let { if (it < startMillis) startMillis + 3600_000L else it }

    val location = parseLocation(clean)
    val title = buildTitle(clean, sender)
    val header = buildString {
      if (sourceApp.isNotBlank()) append(sourceApp)
      if (sender.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append(sender)
      }
    }
    val note = if (header.isNotEmpty()) "[$header]\n$clean" else clean

    return ExtractedSchedule(
      title = title,
      location = location,
      note = note,
      startMillis = startMillis,
      endMillis = endMillis,
      allDay = allDay,
    )
  }

  private fun parseDate(text: String, today: LocalDate): LocalDate? {
    FULL_DATE_REGEX.find(text)?.let { m ->
      val y = m.groupValues[1].toIntOrNull()
      val mo = m.groupValues[2].toIntOrNull()
      val d = m.groupValues[3].toIntOrNull()
      if (y != null && mo != null && d != null) {
        return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
      }
    }

    MONTH_DAY_REGEX.find(text)?.let { m ->
      val mo = m.groupValues[1].toIntOrNull()
      val d = m.groupValues[2].toIntOrNull()
      if (mo != null && d != null) {
        val candidate = runCatching { LocalDate.of(today.year, mo, d) }.getOrNull()
        if (candidate != null) {
          return if (candidate.isBefore(today.minusDays(30))) candidate.plusYears(1) else candidate
        }
      }
    }

    when {
      text.contains("大后天") -> return today.plusDays(3)
      text.contains("后天") -> return today.plusDays(2)
      text.contains("明天") || text.contains("明日") || text.contains("明早") || text.contains("明晚") -> return today.plusDays(1)
      text.contains("今天") || text.contains("今日") || text.contains("今晚") || text.contains("今早") -> return today
    }

    WEEK_DAY_REGEX.find(text)?.let { m ->
      val prefix = m.groupValues[1]
      val targetDow = when (m.groupValues[2]) {
        "一" -> DayOfWeek.MONDAY
        "二" -> DayOfWeek.TUESDAY
        "三" -> DayOfWeek.WEDNESDAY
        "四" -> DayOfWeek.THURSDAY
        "五" -> DayOfWeek.FRIDAY
        "六", "末" -> DayOfWeek.SATURDAY
        "日", "天" -> DayOfWeek.SUNDAY
        else -> return null
      }
      val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
      val thisWeekTarget = thisMonday.plusDays((targetDow.value - 1).toLong())
      return when (prefix) {
        "下周" -> thisWeekTarget.plusWeeks(1)
        "本周", "这周" -> thisWeekTarget
        else -> if (thisWeekTarget.isBefore(today)) thisWeekTarget.plusWeeks(1) else thisWeekTarget
      }
    }

    return null
  }

  private fun parseTimeRange(text: String, periodTimes: List<PeriodTime>): Pair<LocalTime, LocalTime>? {
    TIME_RANGE_24_REGEX.find(text)?.let { m ->
      val s = toLocalTime(m.groupValues[1].toIntOrNull(), m.groupValues[2].toIntOrNull())
      val e = toLocalTime(m.groupValues[3].toIntOrNull(), m.groupValues[4].toIntOrNull())
      if (s != null && e != null) return s to e
    }

    CN_TIME_RANGE_REGEX.find(text)?.let { m ->
      val p1 = m.groupValues[1]
      val h1Raw = parseChineseNumber(m.groupValues[2])
      val min1 = parseMinute(m.groupValues[3])
      val p2 = m.groupValues[4].ifEmpty { p1 }
      val h2Raw = parseChineseNumber(m.groupValues[5])
      val min2 = parseMinute(m.groupValues[6])
      val h1 = adjustHourByPeriod(h1Raw, p1)
      val h2 = adjustHourByPeriod(h2Raw, p2)
      val s = toLocalTime(h1, min1)
      val e = toLocalTime(h2, min2)
      if (s != null && e != null) return s to e
    }

    PERIOD_REGEX.find(text)?.let { m ->
      val startP = m.groupValues[1].toIntOrNull()
      val endP = m.groupValues[2].toIntOrNull() ?: startP
      if (startP != null && endP != null && startP in 1..periodTimes.size) {
        val ps = periodTimes[startP - 1].start
        val pe = periodTimes[(endP.coerceIn(startP, periodTimes.size)) - 1].end
        val s = runCatching { LocalTime.parse(ps) }.getOrNull()
        val e = runCatching { LocalTime.parse(pe) }.getOrNull()
        if (s != null && e != null) return s to e
      }
    }

    TIME_24_REGEX.find(text)?.let { m ->
      val s = toLocalTime(m.groupValues[1].toIntOrNull(), m.groupValues[2].toIntOrNull())
      if (s != null) return s to s.plusHours(1).let { if (it.isBefore(s)) LocalTime.of(23, 59) else it }
    }

    CN_TIME_REGEX.find(text)?.let { m ->
      val period = m.groupValues[1]
      val hRaw = parseChineseNumber(m.groupValues[2])
      val min = parseMinute(m.groupValues[3])
      val h = adjustHourByPeriod(hRaw, period)
      val s = toLocalTime(h, min)
      if (s != null) return s to s.plusHours(1).let { if (it.isBefore(s)) LocalTime.of(23, 59) else it }
    }

    return null
  }

  private fun parseLocation(text: String): String {
    TENCENT_MEETING_REGEX.find(text)?.let { m ->
      return "腾讯会议 ${m.groupValues[1].trim()}"
    }
    EXPLICIT_LOC_REGEX.find(text)?.let { m ->
      return m.groupValues[1].trim().trimEnd('。', '，', ',', '；', ';', '！', '!')
    }
    IN_PLACE_REGEX.find(text)?.let { m ->
      return m.groupValues[1].trim()
    }
    ROOM_CODE_REGEX.find(text)?.let { m ->
      return m.groupValues[1].trim()
    }
    if (text.contains("线上") || text.contains("腾讯会议")) {
      return "线上"
    }
    return ""
  }

  private fun buildTitle(text: String, sender: String): String {
    Regex("【([^】]{2,24})】").find(text)?.let { m ->
      return m.groupValues[1].trim()
    }

    var candidate = text
      .replace(Regex("\\s+"), " ")
      .replace(Regex("^(各位同学|同学们|大家|全体成员|所有人|@全体成员|老师通知|通知)[：:,，\\s!！]*"), "")
      .trim()

    val firstClause = candidate
      .split(Regex("[。！!；;\n]"))
      .map { it.trim() }
      .firstOrNull { it.length >= 2 }
      ?: candidate

    val cleaned = firstClause
      .replace(FULL_DATE_REGEX, "")
      .replace(MONTH_DAY_REGEX, "")
      .replace(WEEK_DAY_REGEX, "")
      .replace(TIME_RANGE_24_REGEX, "")
      .replace(CN_TIME_RANGE_REGEX, "")
      .replace(TIME_24_REGEX, "")
      .replace(CN_TIME_REGEX, "")
      .replace(EXPLICIT_LOC_REGEX, "")
      .replace(Regex("^(请于|请|于|在|今天|今晚|明天|明晚|后天|下周|本周)+"), "")
      .replace(Regex("^[,，:：\\s]+|[,，:：\\s]+$"), "")
      .trim()

    val finalTitle = cleaned.ifEmpty { firstClause }.ifEmpty { sender.ifBlank { "提醒事项" } }
    return if (finalTitle.length > 28) finalTitle.take(28) + "…" else finalTitle
  }

  private fun adjustHourByPeriod(hour: Int?, period: String): Int? {
    if (hour == null || hour !in 0..23) return null
    return when {
      period.contains("下午") || period.contains("晚上") || period.contains("晚") || period.contains("傍晚") ->
        if (hour in 1..11) hour + 12 else hour
      period.contains("中午") ->
        if (hour in 1..10) hour + 12 else hour
      else -> hour
    }
  }

  private fun parseChineseNumber(raw: String): Int? {
    raw.toIntOrNull()?.let { return it }
    return when (raw) {
      "零", "〇" -> 0
      "一" -> 1
      "二", "两" -> 2
      "三" -> 3
      "四" -> 4
      "五" -> 5
      "六" -> 6
      "七" -> 7
      "八" -> 8
      "九" -> 9
      "十" -> 10
      "十一" -> 11
      "十二" -> 12
      else -> null
    }
  }

  private fun parseMinute(raw: String): Int {
    if (raw.isBlank()) return 0
    if (raw == "半") return 30
    return raw.removeSuffix("分").toIntOrNull()?.coerceIn(0, 59) ?: 0
  }

  private fun toLocalTime(hour: Int?, minute: Int?): LocalTime? {
    if (hour == null || minute == null) return null
    return runCatching { LocalTime.of(hour, minute) }.getOrNull()
  }
}
