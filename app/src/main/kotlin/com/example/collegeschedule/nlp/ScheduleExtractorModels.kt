package com.example.collegeschedule.nlp

import com.example.collegeschedule.data.settings.AppSettings

data class ExtractedSchedule(
  val title: String,
  val location: String,
  val note: String,
  val startMillis: Long,
  val endMillis: Long,
  val allDay: Boolean,
)

object MessageFilter {
  private val PLACEHOLDER_REGEX = Regex("^\\[(图片|语音|动画表情|视频|文件|表情|转账|红包)]$")
  private val TIME_HINT_REGEX = Regex(
    "今天|今日|明天|明日|后天|大后天|今晚|今早|明早|明晚|下周|本周|这周|周[一二三四五六日天]|星期[一二三四五六日天]|\\d{1,2}月\\d{1,2}|\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}[:：]\\d{2}|\\d{1,2}\\s*点|截止|之前|第?\\d{1,2}\\s*节"
  )
  private val SCHEDULE_HINT_REGEX = Regex(
    "通知|作业|提交|上交|截止|考试|测验|实验|上课|调课|补课|停课|开会|会议|讲座|班会|答辩|汇报|签到|集合|比赛|地点|教室|教学楼|实验楼|报告厅|会议室|腾讯会议|老师|全体|所有人|活动|请于|准时|安排|提醒"
  )

  fun splitKeywords(raw: String): List<String> =
    raw.split(Regex("[,，\\n;；]"))
      .map { it.trim() }
      .filter { it.isNotEmpty() }

  fun shouldProcess(
    sourceApp: String,
    sender: String,
    text: String,
    settings: AppSettings,
  ): Boolean {
    val clean = text.trim()
    if (clean.length < 6) return false
    if (PLACEHOLDER_REGEX.matches(clean)) return false

    val whitelist = splitKeywords(settings.senderWhitelist)
    if (whitelist.isNotEmpty()) {
      val hit = whitelist.any { kw ->
        sender.contains(kw, ignoreCase = true) || clean.contains(kw, ignoreCase = true)
      }
      if (!hit) return false
    }

    val blacklist = splitKeywords(settings.keywordBlacklist)
    if (blacklist.any { kw -> sender.contains(kw, ignoreCase = true) || clean.contains(kw, ignoreCase = true) }) {
      return false
    }

    if (sourceApp == "学习通") return true

    return TIME_HINT_REGEX.containsMatchIn(clean) && SCHEDULE_HINT_REGEX.containsMatchIn(clean)
  }
}
