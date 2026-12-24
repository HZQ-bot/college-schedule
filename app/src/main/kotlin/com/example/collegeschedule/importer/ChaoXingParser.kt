package com.example.collegeschedule.importer

import com.example.collegeschedule.data.settings.PeriodTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import org.json.JSONObject
import org.jsoup.Jsoup

object ChaoXingJsonParser {
  private val TIME_FMT_REGEX = Regex("^(\\d{1,2}):(\\d{2})$")

  fun parse(json: String, today: LocalDate = LocalDate.now()): ImportResult {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return ImportResult()
    val currentWeek = root.optInt("currentWeek", 0)

    val allWeeksArr = root.optJSONArray("allWeeks")
    val positiveWeeks = mutableListOf<Int>()
    if (allWeeksArr != null) {
      for (i in 0 until allWeeksArr.length()) {
        val w = allWeeksArr.optInt(i, -1)
        if (w > 0) positiveWeeks.add(w)
      }
    }

    val weeksData = root.optJSONObject("weeksData") ?: return ImportResult()
    val entries = mutableListOf<WeeklyCellCourse>()
    val periodTimeMap = sortedMapOf<Int, PeriodTime>()
    var maxWeekInData = 0

    val keys = weeksData.keys()
    while (keys.hasNext()) {
      val keyStr = keys.next()
      val week = keyStr.toIntOrNull() ?: continue
      if (week <= 0) continue
      if (week > maxWeekInData) maxWeekInData = week

      val weekObj = weeksData.optJSONObject(keyStr) ?: continue
      val jcKcxx = weekObj.optJSONArray("jcKcxx") ?: continue

      for (rowIdx in 0 until jcKcxx.length()) {
        val rowObj = jcKcxx.optJSONObject(rowIdx) ?: continue
        val period = rowObj.optInt("jc", rowIdx + 1).let { if (it > 0) it else rowIdx + 1 }

        val startStr = normalizeTime(rowObj.optString("kssj", ""))
        val endStr = normalizeTime(rowObj.optString("jssj", ""))
        if (startStr != null && endStr != null && !periodTimeMap.containsKey(period)) {
          periodTimeMap[period] = PeriodTime(startStr, endStr)
        }

        val kbxx = rowObj.optJSONArray("kbxx") ?: continue
        val dayCount = minOf(kbxx.length(), 7)
        for (dayIdx in 0 until dayCount) {
          val cellObj = kbxx.optJSONObject(dayIdx) ?: continue
          val kcxx = cellObj.optJSONArray("kcxx") ?: continue
          for (cIdx in 0 until kcxx.length()) {
            val info = kcxx.optJSONObject(cIdx) ?: continue
            val name = info.optString("kcmc", "").trim()
            if (name.isEmpty() || name == "-") continue
            val teacher = info.optString("teacher", "").trim().let { if (it == "-") "" else it }
            val room = info.optString("classroom", "").trim().let { if (it == "-") "" else it }
            entries.add(
              WeeklyCellCourse(
                week = week,
                dayOfWeek = dayIdx + 1,
                period = period,
                name = name,
                teacher = teacher,
                room = room,
              )
            )
          }
        }
      }
    }

    val totalWeeks = maxOf(positiveWeeks.maxOrNull() ?: 0, maxWeekInData).takeIf { it > 0 }
    val semesterStart = if (currentWeek > 0) {
      today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .minusWeeks((currentWeek - 1).toLong())
    } else {
      null
    }

    val orderedTimes = if (periodTimeMap.isNotEmpty()) {
      val maxPeriod = periodTimeMap.keys.max()
      (1..maxPeriod).map { p -> periodTimeMap[p] ?: PeriodTime("08:00", "08:45") }
    } else {
      emptyList()
    }

    val mergedCourses = CourseMerger.aggregateWeeklyEntries(entries)
    val examHtml = root.optString("examHtml", "")
    val exams = ExamParser.parseExamsFromHtml(examHtml)
    val (examCourses, maxExamWeek) = ExamParser.toParsedCourses(exams, semesterStart, orderedTimes)
    val finalTotalWeeks = maxOf(totalWeeks ?: 0, maxExamWeek ?: 0).takeIf { it > 0 }

    return ImportResult(
      courses = mergedCourses + examCourses,
      semesterStartDate = semesterStart,
      totalWeeks = finalTotalWeeks,
      periodsPerDay = orderedTimes.size.takeIf { it > 0 },
      periodTimes = orderedTimes,
    )
  }

  private fun normalizeTime(raw: String): String? {
    val m = TIME_FMT_REGEX.matchEntire(raw.trim()) ?: return null
    val h = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: return null
    if (h !in 0..23 || min !in 0..59) return null
    return "%02d:%02d".format(h, min)
  }
}

class ChaoXingHtmlParser(
  private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : TimetableParser {

  override fun canParse(html: String): Boolean {
    return html.contains("personal-course-table") ||
      html.contains("td-course-info") ||
      html.contains("id=\"kbxx\"")
  }

  override fun parse(html: String): List<ParsedCourse> = parseResult(html).courses

  override fun parseResult(html: String): ImportResult {
    val doc = Jsoup.parse(html)
    val table = doc.selectFirst("table#kbxx") ?: return ImportResult()

    val weekHeader = table.selectFirst("#weekTr th")?.text().orEmpty()
    val displayedWeek = Regex("(\\d+)\\s*周").find(weekHeader)?.groupValues?.get(1)?.toIntOrNull() ?: 1
    val hasCurDay = table.selectFirst("#weekTr th.curDay") != null
    val semesterStart = if (hasCurDay && displayedWeek > 0) {
      todayProvider().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .minusWeeks((displayedWeek - 1).toLong())
    } else {
      null
    }

    val totalWeeks = doc.select("#zxkbWeeks > div").mapNotNull { el ->
      Regex("(\\d+)").find(el.text())?.groupValues?.get(1)?.toIntOrNull()
    }.filter { it > 0 }.maxOrNull()

    val periodTimes = mutableListOf<PeriodTime>()
    val parsedCourses = mutableListOf<ParsedCourse>()
    val rows = table.select("#kbInfo tr")

    for (tr in rows) {
      val tds = tr.select("> td")
      if (tds.isEmpty()) continue
      val timeCell = tds.first() ?: continue
      val numText = timeCell.selectFirst(".course-num")?.text()?.trim().orEmpty()
      val period = numText.toIntOrNull() ?: continue
      if (period <= 0) continue

      val startStr = timeCell.selectFirst(".time-start")?.text()?.trim().orEmpty()
      val endStr = timeCell.selectFirst(".time-end")?.text()?.trim().orEmpty()
      if (startStr.matches(Regex("\\d{1,2}:\\d{2}")) && endStr.matches(Regex("\\d{1,2}:\\d{2}"))) {
        while (periodTimes.size < period - 1) {
          periodTimes.add(PeriodTime("08:00", "08:45"))
        }
        periodTimes.add(PeriodTime(startStr.padStart(5, '0'), endStr.padStart(5, '0')))
      }

      val maxCol = minOf(tds.size - 1, 7)
      for (day in 1..maxCol) {
        val td = tds[day]
        val style = td.attr("style").replace(" ", "").lowercase()
        if (style.contains("display:none")) continue

        val rowspan = td.attr("rowspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
        val endPeriod = period + rowspan - 1

        val multiCourses = td.select(".mycourse")
        val blocks = if (multiCourses.isNotEmpty()) multiCourses else listOfNotNull(td.selectFirst(".td-course-info"))

        for (block in blocks) {
          val name = block.selectFirst(".course-name")?.text()?.trim().orEmpty()
          if (name.isEmpty() || name == "-") continue
          val teacher = block.selectFirst(".teacher-info")?.text()?.trim().orEmpty().let { if (it == "-") "" else it }
          val room = block.selectFirst(".place-info")?.text()?.trim().orEmpty().let { if (it == "-") "" else it }
          parsedCourses.add(
            ParsedCourse(
              name = name,
              teacher = teacher,
              room = room,
              dayOfWeek = day,
              startPeriod = period,
              endPeriod = endPeriod,
              weeks = listOf(displayedWeek),
            )
          )
        }
      }
    }

    val mergedCourses = CourseMerger.mergeConsecutive(parsedCourses)
    val exams = ExamParser.parseExamsFromHtml(html)
    val (examCourses, maxExamWeek) = ExamParser.toParsedCourses(exams, semesterStart, periodTimes)
    val finalTotalWeeks = maxOf(totalWeeks ?: 0, maxExamWeek ?: 0).takeIf { it > 0 }

    return ImportResult(
      courses = mergedCourses + examCourses,
      semesterStartDate = semesterStart,
      totalWeeks = finalTotalWeeks,
      periodsPerDay = periodTimes.size.takeIf { it > 0 },
      periodTimes = periodTimes,
    )
  }
}
