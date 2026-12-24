package com.example.collegeschedule.importer

import com.example.collegeschedule.data.settings.PeriodTime
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChaoXingParserTest {

  @Test
  fun parseChaoXingJson_mergesConsecutiveAndAggregatesWeeks() {
    val json = """
      {
        "currentWeek": 3,
        "allWeeks": [0, 1, 2, 3, 4, 5],
        "weeksData": {
          "1": {
            "jcKcxx": [
              {
                "jc": 1, "kssj": "08:20", "jssj": "09:05",
                "kbxx": [
                  { "kcxx": [ { "kcmc": "高等数学", "teacher": "张老师", "classroom": "A1-101" } ] },
                  { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }
                ]
              },
              {
                "jc": 2, "kssj": "09:10", "jssj": "09:55",
                "kbxx": [
                  { "kcxx": [ { "kcmc": "高等数学", "teacher": "张老师", "classroom": "A1-101" } ] },
                  { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }
                ]
              }
            ]
          },
          "3": {
            "jcKcxx": [
              {
                "jc": 1, "kssj": "08:20", "jssj": "09:05",
                "kbxx": [
                  { "kcxx": [ { "kcmc": "高等数学", "teacher": "张老师", "classroom": "A1-101" } ] },
                  { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }
                ]
              },
              {
                "jc": 2, "kssj": "09:10", "jssj": "09:55",
                "kbxx": [
                  { "kcxx": [ { "kcmc": "高等数学", "teacher": "张老师", "classroom": "A1-101" } ] },
                  { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }, { "kcxx": [] }
                ]
              }
            ]
          }
        }
      }
    """.trimIndent()

    val today = LocalDate.of(2026, 9, 16) // 周三，当前第3周 -> 第1周周一是 2026-08-31
    val result = TimetableParserRegistry.parseChaoXingJson(json, today)

    assertEquals(LocalDate.of(2026, 8, 31), result.semesterStartDate)
    assertEquals(5, result.totalWeeks)
    assertEquals(2, result.periodsPerDay)
    assertEquals(
      listOf(PeriodTime("08:20", "09:05"), PeriodTime("09:10", "09:55")),
      result.periodTimes,
    )

    assertEquals(1, result.courses.size)
    val course = result.courses.first()
    assertEquals("高等数学", course.name)
    assertEquals("张老师", course.teacher)
    assertEquals("A1-101", course.room)
    assertEquals(1, course.dayOfWeek)
    assertEquals(1, course.startPeriod)
    assertEquals(2, course.endPeriod)
    assertEquals(listOf(1, 3), course.weeks)
  }

  @Test
  fun parseChaoXingHtml_handlesRowspanDisplayNoneAndConflict() {
    val html = """
      <html><body>
      <div class="personal-course-table">
        <table id="kbxx">
          <thead>
            <tr id="weekTr">
              <th>17周</th>
              <th><div class="week-info">周一</div></th>
              <th><div class="week-info">周二</div></th>
              <th class="curDay"><div class="week-info">周三</div></th>
              <th><div class="week-info">周四</div></th>
              <th><div class="week-info">周五</div></th>
              <th><div class="week-info">周六</div></th>
              <th><div class="week-info">周日</div></th>
            </tr>
          </thead>
          <tbody id="kbInfo">
            <tr>
              <td><div class="td-course-time"><div class="course-num">1</div><div class="time-start">08:20</div><div class="time-end">09:05</div></div></td>
              <td rowspan="2"><div class="td-course-info"><div class="course-name">大学物理</div><div class="teacherAndPlace"><span class="teacher-info">李老师</span><span class="split-symbol">,</span><span class="place-info">B2-201</span></div></div></td>
              <td></td><td></td><td></td><td></td><td></td><td></td>
            </tr>
            <tr>
              <td><div class="td-course-time"><div class="course-num">2</div><div class="time-start">09:10</div><div class="time-end">09:55</div></div></td>
              <td style="display: none;"><div class="td-course-info"><div class="course-name">大学物理</div></div></td>
              <td></td>
              <td class="tdrelative"><div class="td-course-info">
                <div class="mycourse"><div class="course-name">选修课A</div><div class="teacherAndPlace"><span class="teacher-info">王老师</span>,<span class="place-info">线上教学</span></div></div>
                <div class="mycourse"><div class="course-name">选修课B</div><div class="teacherAndPlace"><span class="teacher-info">赵老师</span>,<span class="place-info">C1-305</span></div></div>
              </div></td>
              <td></td><td></td><td></td><td></td>
            </tr>
          </tbody>
        </table>
        <div id="zxkbWeeks"><div>1<br>周</div><div>21<br>周</div></div>
      </div>
      </body></html>
    """.trimIndent()

    val today = LocalDate.of(2026, 12, 23)
    val parser = ChaoXingHtmlParser { today }
    assertTrue(parser.canParse(html))

    val result = parser.parseResult(html)
    assertEquals(21, result.totalWeeks)
    assertEquals(2, result.periodsPerDay)
    assertEquals(3, result.courses.size)

    val physics = result.courses.first { it.name == "大学物理" }
    assertEquals(1, physics.dayOfWeek)
    assertEquals(1, physics.startPeriod)
    assertEquals(2, physics.endPeriod)
    assertEquals("李老师", physics.teacher)
    assertEquals("B2-201", physics.room)
    assertEquals(listOf(17), physics.weeks)
  }

  @Test
  fun parseGenericTable_preservesNewlinesAndSplitsTeacherRoom() {
    val html = """
      <table>
        <tr><th>节次</th><th>星期一</th><th>星期二</th></tr>
        <tr>
          <td>1<br>08:00<br>08:45</td>
          <td rowspan="2">数据结构<br>陈老师<br>实验楼302<br>1-16周</td>
          <td></td>
        </tr>
        <tr>
          <td>2<br>08:55<br>09:40</td>
          <td></td>
        </tr>
      </table>
    """.trimIndent()

    val result = GenericTableParser().parseResult(html)
    assertEquals(1, result.courses.size)
    val c = result.courses.first()
    assertEquals("数据结构", c.name)
    assertEquals("陈老师", c.teacher)
    assertEquals("实验楼302", c.room)
    assertEquals(1, c.dayOfWeek)
    assertEquals(1, c.startPeriod)
    assertEquals(2, c.endPeriod)
    assertEquals((1..16).toList(), c.weeks)
    assertEquals(2, result.periodTimes.size)
  }

  @Test
  fun parseChaoXingJson_withExams_mapsDatesTimesAndExtendsWeeks() {
    val examHtml = """
      <table>
        <thead>
          <tr>
            <th>考试批次</th>
            <th>考试课程</th>
            <th>考试时间</th>
            <th>考试地点</th>
            <th>座位号</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <td>2026期末</td>
            <td>软件工程</td>
            <td>2026-09-19 18:30~20:30</td>
            <td>教学楼A-101</td>
            <td>12</td>
          </tr>
          <tr>
            <td>2026期末</td>
            <td>线性代数</td>
            <td>2026-09-28 09:00~11:00</td>
            <td>教学楼B-202</td>
            <td>35</td>
          </tr>
        </tbody>
      </table>
    """.trimIndent()

    val json = """
      {
        "currentWeek": 3,
        "allWeeks": [1, 2, 3, 4],
        "examHtml": ${org.json.JSONObject.quote(examHtml)},
        "weeksData": {
          "1": {
            "jcKcxx": [
              { "jc": 1, "kssj": "08:20", "jssj": "09:05", "kbxx": [] },
              { "jc": 2, "kssj": "09:10", "jssj": "09:55", "kbxx": [] },
              { "jc": 3, "kssj": "10:15", "jssj": "11:00", "kbxx": [] },
              { "jc": 4, "kssj": "11:05", "jssj": "11:50", "kbxx": [] },
              { "jc": 5, "kssj": "14:00", "jssj": "14:45", "kbxx": [] },
              { "jc": 6, "kssj": "14:50", "jssj": "15:35", "kbxx": [] },
              { "jc": 7, "kssj": "15:55", "jssj": "16:40", "kbxx": [] },
              { "jc": 8, "kssj": "16:45", "jssj": "17:30", "kbxx": [] },
              { "jc": 9, "kssj": "18:30", "jssj": "19:15", "kbxx": [] },
              { "jc": 10, "kssj": "19:20", "jssj": "20:05", "kbxx": [] },
              { "jc": 11, "kssj": "20:10", "jssj": "20:55", "kbxx": [] }
            ]
          }
        }
      }
    """.trimIndent()

    val today = LocalDate.of(2026, 9, 16) // 第3周 -> 第1周周一为 2026-08-31
    val result = TimetableParserRegistry.parseChaoXingJson(json, today)

    // 2026-09-28 在第5周，自动将 totalWeeks 从 4 扩展到 5
    assertEquals(5, result.totalWeeks)
    val exams = result.courses.filter { it.isExam }
    assertEquals(2, exams.size)

    val seExam = exams.first { it.name == "[考试] 软件工程" }
    assertEquals(6, seExam.dayOfWeek) // 2026-09-19 周六
    assertEquals(listOf(3), seExam.weeks)
    assertEquals(9, seExam.startPeriod)
    assertEquals(11, seExam.endPeriod)
    assertEquals("18:30-20:30", seExam.teacher)
    assertEquals("教学楼A-101 (12座)", seExam.room)

    val laExam = exams.first { it.name == "[考试] 线性代数" }
    assertEquals(1, laExam.dayOfWeek) // 2026-09-28 周一
    assertEquals(listOf(5), laExam.weeks)
    assertEquals(2, laExam.startPeriod)
    assertEquals(3, laExam.endPeriod)
    assertEquals("09:00-11:00", laExam.teacher)
    assertEquals("教学楼B-202 (35座)", laExam.room)
  }
}
