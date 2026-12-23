package com.example.collegeschedule.importer

import com.example.collegeschedule.domain.WeekUtils
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 新版正方教务系统（jwglxt）课表解析器：
 * 支持网格视图（table#kbgrid_table_0）与列表视图（table#kblist_table）。
 */
class ZhengFangParser : TimetableParser {

  override fun canParse(html: String): Boolean {
    return html.contains("kbgrid_table_0") ||
      html.contains("kblist_table") ||
      html.contains("timetable_con")
  }

  override fun parse(html: String): List<ParsedCourse> {
    val doc = Jsoup.parse(html)
    val grid = doc.selectFirst("table#kbgrid_table_0")
    if (grid != null) {
      val fromGrid = parseGrid(grid)
      if (fromGrid.isNotEmpty()) return fromGrid
    }
    val listTable = doc.selectFirst("table#kblist_table")
    if (listTable != null) {
      val fromList = parseList(listTable)
      if (fromList.isNotEmpty()) return fromList
    }
    return emptyList()
  }

  private fun parseGrid(table: Element): List<ParsedCourse> {
    val results = mutableListOf<ParsedCourse>()
    val cells = table.select("td[id]")
    for (td in cells) {
      val idParts = td.id().split("-")
      if (idParts.size != 2) continue
      val dayOfWeek = idParts[0].trim().toIntOrNull() ?: continue
      val fallbackPeriod = idParts[1].trim().toIntOrNull() ?: 1
      if (dayOfWeek !in 1..7) continue

      val blocks = td.select("div.timetable_con")
      for (block in blocks) {
        val name = block.selectFirst("span.title")?.text()?.trim()
          ?.takeIf { it.isNotEmpty() } ?: continue

        var periodWeekText = ""
        var room = ""
        var teacher = ""

        val spans = block.select("p span[title]")
        for (span in spans) {
          val titleAttr = span.attr("title").trim()
          val text = span.parent()?.text()?.trim().orEmpty().ifEmpty { span.text().trim() }
          when {
            titleAttr.contains("节") || titleAttr.contains("周") -> periodWeekText = text
            titleAttr.contains("地点") || titleAttr.contains("教室") -> room = cleanPrefix(text, "上课地点", "地点", "教室")
            titleAttr.contains("教师") || titleAttr.contains("老师") -> teacher = cleanPrefix(text, "教师", "老师")
          }
        }

        if (periodWeekText.isBlank()) {
          periodWeekText = block.text()
        }

        val (startP, endP) = extractPeriodRange(periodWeekText, fallbackPeriod)
        val weeks = extractWeeks(periodWeekText)
        if (weeks.isEmpty()) continue

        results.add(
          ParsedCourse(
            name = name,
            teacher = teacher,
            room = room,
            dayOfWeek = dayOfWeek,
            startPeriod = startP,
            endPeriod = endP,
            weeks = weeks,
          )
        )
      }
    }
    return results
  }

  private fun parseList(table: Element): List<ParsedCourse> {
    val results = mutableListOf<ParsedCourse>()
    var currentDay = 1
    for (tr in table.select("tr")) {
      val dayCell = tr.selectFirst("td[id^=jc_], td.td_wrap, th")
      dayCell?.text()?.let { txt ->
        parseChineseDay(txt)?.let { currentDay = it }
      }
      val blocks = tr.select("div.timetable_con")
      for (block in blocks) {
        val name = block.selectFirst("span.title")?.text()?.trim()
          ?.takeIf { it.isNotEmpty() } ?: continue
        val text = block.text()
        val (startP, endP) = extractPeriodRange(text, 1)
        val weeks = extractWeeks(text)
        if (weeks.isEmpty()) continue
        val room = block.selectFirst("span[title*=地点], span[title*=教室]")?.parent()?.text()?.trim().orEmpty()
        val teacher = block.selectFirst("span[title*=教师]")?.parent()?.text()?.trim().orEmpty()
        results.add(
          ParsedCourse(
            name = name,
            teacher = cleanPrefix(teacher, "教师", "老师"),
            room = cleanPrefix(room, "上课地点", "地点", "教室"),
            dayOfWeek = currentDay,
            startPeriod = startP,
            endPeriod = endP,
            weeks = weeks,
          )
        )
      }
    }
    return results
  }

  private fun extractPeriodRange(text: String, fallback: Int): Pair<Int, Int> {
    val match = Regex("(\\d+)\\s*[-~至]\\s*(\\d+)\\s*节").find(text)
      ?: Regex("(\\d+)\\s*节").find(text)
    if (match == null) return fallback to fallback
    val start = match.groupValues[1].toIntOrNull() ?: fallback
    val end = match.groupValues.getOrNull(2)?.toIntOrNull() ?: start
    return start.coerceAtLeast(1) to end.coerceAtLeast(start)
  }

  private fun extractWeeks(text: String): List<Int> {
    // 去掉 "(1-2节)" 等节次前缀，只保留周次部分
    val withoutPeriod = text.replace(Regex("\\(\\d+(-\\d+)?节\\)"), " ")
    val weekMatches = Regex("[\\d,\\-，、]+周(?:\\s*[（(][单双][）)])?").findAll(withoutPeriod)
      .map { it.value }
      .toList()
    if (weekMatches.isNotEmpty()) {
      return WeekUtils.parseWeeks(weekMatches.joinToString(","))
    }
    return WeekUtils.parseWeeks(withoutPeriod)
  }

  private fun cleanPrefix(raw: String, vararg prefixes: String): String {
    var s = raw.trim()
    for (p in prefixes) {
      s = s.removePrefix(p).removePrefix("：").removePrefix(":").trim()
    }
    return s
  }

  private fun parseChineseDay(text: String): Int? = when {
    text.contains("一") -> 1
    text.contains("二") -> 2
    text.contains("三") -> 3
    text.contains("四") -> 4
    text.contains("五") -> 5
    text.contains("六") -> 6
    text.contains("日") || text.contains("天") -> 7
    else -> null
  }
}
