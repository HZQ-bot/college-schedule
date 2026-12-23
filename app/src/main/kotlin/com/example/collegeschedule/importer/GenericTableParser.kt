package com.example.collegeschedule.importer

import com.example.collegeschedule.domain.WeekUtils
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 通用 HTML 表格兜底解析器：
 * 查找表头包含“星期一”或“周一”的 table，按行/列与正则提取课程。
 */
class GenericTableParser : TimetableParser {

  override fun canParse(html: String): Boolean {
    return html.contains("星期一") || html.contains("周一")
  }

  override fun parse(html: String): List<ParsedCourse> {
    val doc = Jsoup.parse(html)
    val tables = doc.select("table")
    for (table in tables) {
      val headerText = table.select("tr").firstOrNull()?.text().orEmpty()
      if (!headerText.contains("星期一") && !headerText.contains("周一")) continue
      val parsed = parseTable(table)
      if (parsed.isNotEmpty()) return parsed
    }
    return emptyList()
  }

  private fun parseTable(table: Element): List<ParsedCourse> {
    val rows = table.select("tr")
    if (rows.size < 2) return emptyList()

    val headerCells = rows[0].select("th, td")
    val colToDay = mutableMapOf<Int, Int>()
    headerCells.forEachIndexed { idx, cell ->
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
      if (day != null) colToDay[idx] = day
    }
    if (colToDay.isEmpty()) return emptyList()

    val results = mutableListOf<ParsedCourse>()
    for (rowIdx in 1 until rows.size) {
      val cells = rows[rowIdx].select("th, td")
      cells.forEachIndexed { colIdx, cell ->
        val day = colToDay[colIdx] ?: return@forEachIndexed
        val raw = cell.text().trim()
        if (raw.isBlank() || raw == "&nbsp;") return@forEachIndexed

        val periodMatch = Regex("(\\d+)-(\\d+)节").find(raw)
        val startP = periodMatch?.groupValues?.get(1)?.toIntOrNull() ?: rowIdx
        val endP = periodMatch?.groupValues?.get(2)?.toIntOrNull() ?: startP
        val weekMatch = Regex("\\d+(?:-\\d+)?周(?:\\([单双]\\))?").findAll(raw).map { it.value }.toList()
        val weeks = if (weekMatch.isNotEmpty()) {
          WeekUtils.parseWeeks(weekMatch.joinToString(","))
        } else {
          (1..16).toList()
        }

        val lines = cell.html()
          .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
          .let { Jsoup.parse(it).text() }
          .split("\n")
          .map { it.trim() }
          .filter { it.isNotEmpty() }
        val name = lines.firstOrNull() ?: raw.take(20)
        results.add(
          ParsedCourse(
            name = name,
            dayOfWeek = day,
            startPeriod = startP.coerceAtLeast(1),
            endPeriod = endP.coerceAtLeast(startP),
            weeks = weeks,
          )
        )
      }
    }
    return results
  }
}
