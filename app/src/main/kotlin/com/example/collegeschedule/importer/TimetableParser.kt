package com.example.collegeschedule.importer

data class ParsedCourse(
  val name: String,
  val teacher: String = "",
  val room: String = "",
  val dayOfWeek: Int,
  val startPeriod: Int,
  val endPeriod: Int,
  val weeks: List<Int>,
)

interface TimetableParser {
  fun canParse(html: String): Boolean
  fun parse(html: String): List<ParsedCourse>
}

object TimetableParserRegistry {
  private val parsers: List<TimetableParser> = listOf(
    ZhengFangParser(),
    GenericTableParser(),
  )

  fun parse(html: String): List<ParsedCourse> {
    for (parser in parsers) {
      if (parser.canParse(html)) {
        val result = parser.parse(html)
        if (result.isNotEmpty()) return result
      }
    }
    return emptyList()
  }
}
