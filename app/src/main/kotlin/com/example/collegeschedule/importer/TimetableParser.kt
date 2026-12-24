package com.example.collegeschedule.importer

import com.example.collegeschedule.data.settings.PeriodTime
import java.time.LocalDate

data class ParsedCourse(
  val name: String,
  val teacher: String = "",
  val room: String = "",
  val dayOfWeek: Int,
  val startPeriod: Int,
  val endPeriod: Int,
  val weeks: List<Int>,
  val note: String = "",
  val isExam: Boolean = false,
)

data class ImportResult(
  val courses: List<ParsedCourse> = emptyList(),
  val semesterStartDate: LocalDate? = null,
  val totalWeeks: Int? = null,
  val periodsPerDay: Int? = null,
  val periodTimes: List<PeriodTime> = emptyList(),
)

interface TimetableParser {
  fun canParse(html: String): Boolean
  fun parse(html: String): List<ParsedCourse>
  fun parseResult(html: String): ImportResult = ImportResult(courses = parse(html))
}

object TimetableParserRegistry {
  private val parsers: List<TimetableParser> = listOf(
    ChaoXingHtmlParser(),
    ZhengFangParser(),
    GenericTableParser(),
  )

  fun parse(html: String): List<ParsedCourse> = parseResult(html).courses

  fun parseResult(html: String): ImportResult {
    for (parser in parsers) {
      if (parser.canParse(html)) {
        val result = parser.parseResult(html)
        if (result.courses.isNotEmpty()) {
          return result.copy(courses = CourseMerger.mergeConsecutive(result.courses))
        }
      }
    }
    return ImportResult()
  }

  fun parseChaoXingJson(json: String, today: LocalDate = LocalDate.now()): ImportResult {
    val result = ChaoXingJsonParser.parse(json, today)
    return result.copy(courses = CourseMerger.mergeConsecutive(result.courses))
  }
}
