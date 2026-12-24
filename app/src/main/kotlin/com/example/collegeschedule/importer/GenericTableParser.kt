package com.example.collegeschedule.importer

import com.example.collegeschedule.data.settings.PeriodTime
import com.example.collegeschedule.domain.WeekUtils
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 通用 HTML 表格兜底解析器：
 * 查找表头包含“星期一”或“周一”的 table，保留换行、处理合并单元格并拆分课程名/教师/地点/周次。
 */
class GenericTableParser : TimetableParser {

  override fun canParse(html: String): Boolean {
    return html.contains("星期一") || html.contains("周一")
  }

  override fun parse(html: String): List<ParsedCourse> = parseResult(html).courses

  override fun parseResult(html: String): ImportResult {
    val doc = Jsoup.parse(html)
    val tables = doc.select("table")
    for (table in tables) {
      val headerText = table.select("tr").firstOrNull()?.text().orEmpty()
      if (!headerText.contains("星期一") && !headerText.contains("周一")) continue
      val parsed = parseTable(table)
      if (parsed.courses.isNotEmpty()) return parsed
    }
    return ImportResult()
  }

  private fun parseTable(table: Element): ImportResult {
    val rows = table.select("tr")
    if (rows.size < 2) return ImportResult()

    val headerCells = rows[0].select("th, td")
    val colToDay = mutableMapOf<Int, Int>()
    var curHeaderCol = 0
    for (cell in headerCells) {
      val colspan = cell.attr("colspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
      val t = cell.text().trim()
      val day = when {
        t.contains("星期一") || t.contains("周一") -> 1
        t.contains("星期二") || t.contains("周二") -> 2
        t.contains("星期三") || t.contains("周三") -> 3
        t.contains("星期四") || t.contains("周四") -> 4
        t.contains("星期五") || t.contains("周五") -> 5
        t.contains("星期六") || t.contains("周六") -> 6
        t.contains("星期日") || t.contains("星期天") || t.contains("周日") || t.contains("周天") -> 7
        else -> null
      }
      if (day != null) colToDay[curHeaderCol] = day
      curHeaderCol += colspan
    }
    if (colToDay.isEmpty()) return ImportResult()

    val occupied = mutableMapOf<Pair<Int, Int>, Boolean>()
    val results = mutableListOf<ParsedCourse>()
    val periodTimes = mutableListOf<PeriodTime>()

    for (rowIdx in 1 until rows.size) {
      val cells = rows[rowIdx].select("> th, > td")
      var colIdx = 0
      var rowPeriod = rowIdx

      for ((cellIndexInRow, cell) in cells.withIndex()) {
        val style = cell.attr("style").replace(" ", "").lowercase()
        if (style.contains("display:none")) continue

        while (occupied[rowIdx to colIdx] == true) {
          colIdx++
        }

        val rowspan = cell.attr("rowspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
        val colspan = cell.attr("colspan").toIntOrNull()?.coerceAtLeast(1) ?: 1

        for (r in rowIdx until (rowIdx + rowspan)) {
          for (c in colIdx until (colIdx + colspan)) {
            if (r != rowIdx || c != colIdx) {
              occupied[r to c] = true
            }
          }
        }

        if (cellIndexInRow == 0 && colToDay[colIdx] == null) {
          val lines = extractLines(cell)
          val num = lines.firstNotNullOfOrNull { Regex("^(\\d{1,2})$").find(it)?.groupValues?.get(1)?.toIntOrNull() }
          if (num != null && num > 0) {
            rowPeriod = num
            val times = lines.flatMap { Regex("\\d{1,2}:\\d{2}").findAll(it).map { m -> m.value.padStart(5, '0') }.toList() }
            if (times.size >= 2) {
              while (periodTimes.size < rowPeriod - 1) {
                periodTimes.add(PeriodTime("08:00", "08:45"))
              }
              periodTimes.add(PeriodTime(times[0], times[1]))
            }
          }
          colIdx += colspan
          continue
        }

        val day = colToDay[colIdx]
        if (day != null) {
          val lines = extractLines(cell)
          if (lines.isNotEmpty()) {
            val joined = lines.joinToString(" ")
            val periodMatch = Regex("(\\d+)\\s*[-~至]\\s*(\\d+)\\s*节").find(joined)
            val startP = periodMatch?.groupValues?.get(1)?.toIntOrNull() ?: rowPeriod
            val endP = periodMatch?.groupValues?.get(2)?.toIntOrNull() ?: (startP + rowspan - 1)

            val weekMatches = Regex("[\\d,\\-，、]+周(?:\\s*[（(][单双][）)])?").findAll(joined)
              .map { it.value }
              .toList()
            val weeks = if (weekMatches.isNotEmpty()) {
              WeekUtils.parseWeeks(weekMatches.joinToString(","))
            } else {
              (1..16).toList()
            }

            val courseLines = lines.filter { line ->
              !line.matches(Regex("^\\(?\\d+(-\\d+)?节\\)?$")) &&
                !line.matches(Regex("^[\\d,\\-，、]+周(\\s*[（(][单双][）)])?$"))
            }
            val name = courseLines.firstOrNull() ?: lines.first()
            var teacher = ""
            var room = ""
            val extraLines = courseLines.drop(1)
            if (extraLines.size == 1 && extraLines[0].contains(",")) {
              val parts = extraLines[0].split(",", limit = 2)
              teacher = parts[0].trim()
              room = parts.getOrElse(1) { "" }.trim()
            } else {
              for (extra in extraLines) {
                when {
                  extra.contains("地点") || extra.contains("教室") ||
                    Regex("[楼室馆区园堂房号]|线上|操场|\\d{3}").containsMatchIn(extra) -> {
                    if (room.isEmpty()) room = extra.removePrefix("上课地点：").removePrefix("地点：").trim()
                  }
                  else -> {
                    if (teacher.isEmpty()) teacher = extra.removePrefix("教师：").removePrefix("老师：").trim()
                  }
                }
              }
            }

            results.add(
              ParsedCourse(
                name = name,
                teacher = teacher,
                room = room,
                dayOfWeek = day,
                startPeriod = startP.coerceAtLeast(1),
                endPeriod = endP.coerceAtLeast(startP),
                weeks = weeks,
              )
            )
          }
        }
        colIdx += colspan
      }
    }

    return ImportResult(
      courses = CourseMerger.mergeConsecutive(results),
      periodsPerDay = periodTimes.size.takeIf { it > 0 },
      periodTimes = periodTimes,
    )
  }

  private fun extractLines(cell: Element): List<String> {
    val htmlWithNewlines = cell.html()
      .replace(Regex("(?i)<br\\s*/?>"), "\n")
      .replace(Regex("(?i)</(div|p|li|tr)>"), "\n")
    val doc = Jsoup.parse(htmlWithNewlines)
    doc.outputSettings().prettyPrint(false)
    return doc.wholeText()
      .split("\n")
      .map { it.replace("\u00A0", " ").trim() }
      .filter { it.isNotEmpty() && it != "&nbsp;" }
  }
}
