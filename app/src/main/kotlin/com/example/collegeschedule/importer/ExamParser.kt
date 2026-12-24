package com.example.collegeschedule.importer

import com.example.collegeschedule.data.settings.AppSettings
import com.example.collegeschedule.data.settings.PeriodTime
import com.example.collegeschedule.domain.WeekUtils
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import org.jsoup.Jsoup

data class ParsedExam(
  val batch: String = "",
  val courseName: String,
  val date: LocalDate,
  val startTime: LocalTime,
  val endTime: LocalTime,
  val room: String = "",
  val seat: String = "",
)

object ExamParser {
  private val EXAM_TIME_REGEX =
    Regex("(\\d{4}-\\d{1,2}-\\d{1,2})\\s+(\\d{1,2}:\\d{2})\\s*[~至-]\\s*(\\d{1,2}:\\d{2})")
  private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

  fun parseExamsFromHtml(html: String): List<ParsedExam> {
    if (html.isBlank()) return emptyList()
    val doc = Jsoup.parse(html)
    val tables = doc.select("table")
    val results = mutableListOf<ParsedExam>()
    val seen = mutableSetOf<String>()

    for (table in tables) {
      val headerRow = table.selectFirst("thead tr") ?: table.selectFirst("tr") ?: continue
      val headers = headerRow.select("th, td").map { it.text().trim() }
      val nameCol = headers.indexOfFirst { it.contains("考试课程") || it.contains("课程名称") }
      val timeCol = headers.indexOfFirst { it.contains("考试时间") }
      if (nameCol < 0 || timeCol < 0) continue

      val batchCol = headers.indexOfFirst { it.contains("考试批次") || it.contains("批次") }
      val roomCol = headers.indexOfFirst { it.contains("考试地点") || it.contains("地点") || it.contains("考场") }
      val seatCol = headers.indexOfFirst { it.contains("座位") }

      val bodyRows = table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
      for (tr in bodyRows) {
        val cells = tr.select("> td, > th")
        if (cells.size <= maxOf(nameCol, timeCol)) continue

        val courseName = cells[nameCol].text().trim()
        if (courseName.isEmpty() || courseName == "-") continue

        val timeText = cells[timeCol].text().trim()
        val match = EXAM_TIME_REGEX.find(timeText) ?: continue
        val date = parseLocalDate(match.groupValues[1]) ?: continue
        val startTime = parseLocalTime(match.groupValues[2]) ?: continue
        val endTime = parseLocalTime(match.groupValues[3]) ?: continue

        val batch = if (batchCol in cells.indices) cells[batchCol].text().trim() else ""
        val room = if (roomCol in cells.indices) cells[roomCol].text().trim().let { if (it == "-") "" else it } else ""
        val seat = if (seatCol in cells.indices) cells[seatCol].text().trim().let { if (it == "-") "" else it } else ""

        val key = "${courseName}_${date}_${startTime}"
        if (seen.add(key)) {
          results.add(
            ParsedExam(
              batch = batch,
              courseName = courseName,
              date = date,
              startTime = startTime,
              endTime = endTime,
              room = room,
              seat = seat,
            )
          )
        }
      }
    }
    return results
  }

  fun toParsedCourses(
    exams: List<ParsedExam>,
    semesterStartDate: LocalDate?,
    periodTimes: List<PeriodTime>,
  ): Pair<List<ParsedCourse>, Int?> {
    if (exams.isEmpty() || semesterStartDate == null) return emptyList<ParsedCourse>() to null
    val effectivePeriods = periodTimes.ifEmpty { AppSettings.DEFAULT_PERIOD_TIMES }

    val courses = mutableListOf<ParsedCourse>()
    var maxWeek = 0

    for (exam in exams) {
      val week = WeekUtils.currentWeek(semesterStartDate, exam.date)
      if (week <= 0) continue
      if (week > maxWeek) maxWeek = week

      val (startP, endP) = mapTimeRangeToPeriods(exam.startTime, exam.endTime, effectivePeriods)
      val timeRangeStr = "${exam.startTime.format(TIME_FMT)}-${exam.endTime.format(TIME_FMT)}"
      val roomText = when {
        exam.room.isNotBlank() && exam.seat.isNotBlank() -> "${exam.room} (${exam.seat}座)"
        exam.room.isNotBlank() -> exam.room
        exam.seat.isNotBlank() -> "${exam.seat}座"
        else -> ""
      }
      val noteText = buildString {
        if (exam.batch.isNotBlank()) appendLine("批次：${exam.batch}")
        appendLine("日期：${exam.date}")
        appendLine("时间：$timeRangeStr")
        if (exam.room.isNotBlank()) appendLine("地点：${exam.room}")
        if (exam.seat.isNotBlank()) append("座位号：${exam.seat}")
      }.trim()

      courses.add(
        ParsedCourse(
          name = "[考试] ${exam.courseName}",
          teacher = timeRangeStr,
          room = roomText,
          dayOfWeek = exam.date.dayOfWeek.value,
          startPeriod = startP,
          endPeriod = endP,
          weeks = listOf(week),
          note = noteText,
          isExam = true,
        )
      )
    }

    return courses to maxWeek.takeIf { it > 0 }
  }

  private fun mapTimeRangeToPeriods(
    examStart: LocalTime,
    examEnd: LocalTime,
    periodTimes: List<PeriodTime>,
  ): Pair<Int, Int> {
    val parsedPeriods = periodTimes.mapIndexedNotNull { idx, pt ->
      val s = parseLocalTime(pt.start) ?: return@mapIndexedNotNull null
      val e = parseLocalTime(pt.end) ?: return@mapIndexedNotNull null
      Triple(idx + 1, s, e)
    }
    if (parsedPeriods.isEmpty()) return 1 to 2

    val strongOverlap = mutableListOf<Int>()
    val anyOverlap = mutableListOf<Int>()

    for ((periodNum, pStart, pEnd) in parsedPeriods) {
      val overlapStart = if (examStart.isAfter(pStart)) examStart else pStart
      val overlapEnd = if (examEnd.isBefore(pEnd)) examEnd else pEnd
      val overlapMinutes = ChronoUnit.MINUTES.between(overlapStart, overlapEnd)
      if (overlapMinutes >= 10) {
        strongOverlap.add(periodNum)
      }
      if (overlapMinutes > 0) {
        anyOverlap.add(periodNum)
      }
    }

    if (strongOverlap.isNotEmpty()) {
      return strongOverlap.first() to strongOverlap.last()
    }
    if (anyOverlap.isNotEmpty()) {
      return anyOverlap.first() to anyOverlap.last()
    }

    // 无直接交集时，取开始时间最接近的节次并按考试时长估算节数
    val nearest = parsedPeriods.minByOrNull { (_, pStart, _) ->
      abs(ChronoUnit.MINUTES.between(pStart, examStart))
    }!!.first
    val durationMin = ChronoUnit.MINUTES.between(examStart, examEnd).coerceAtLeast(30)
    val span = ceil(durationMin / 50.0).toInt().coerceAtLeast(1)
    val endP = (nearest + span - 1).coerceAtMost(parsedPeriods.last().first)
    return nearest to endP
  }

  private fun parseLocalDate(raw: String): LocalDate? {
    val parts = raw.trim().split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    return runCatching { LocalDate.of(y, m, d) }.getOrNull()
  }

  private fun parseLocalTime(raw: String): LocalTime? {
    val parts = raw.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val min = parts[1].toIntOrNull() ?: return null
    return runCatching { LocalTime.of(h, min) }.getOrNull()
  }
}
