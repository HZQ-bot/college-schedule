package com.example.collegeschedule.nlp

import com.example.collegeschedule.data.settings.AppSettings
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

sealed class AiParseResult {
  data object NotSchedule : AiParseResult()
  data class Extracted(val schedule: ExtractedSchedule) : AiParseResult()
  data object Invalid : AiParseResult()
}

object AiScheduleExtractor {
  private val NOW_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm E", Locale.CHINESE)

  suspend fun extract(
    text: String,
    sender: String,
    sourceApp: String,
    settings: AppSettings,
    now: LocalDateTime = LocalDateTime.now(),
    zone: ZoneId = ZoneId.systemDefault(),
  ): AiParseResult = withContext(Dispatchers.IO) {
    if (!settings.aiEnabled || settings.aiApiKey.isBlank()) return@withContext AiParseResult.Invalid

    val endpoint = "${settings.aiBaseUrl.trimEnd('/')}/chat/completions"
    val sourceLabel = listOf(sourceApp, sender).filter { it.isNotBlank() }.joinToString(" · ")

    val systemPrompt = """
      你是大学生日程提取助手。当前时间是 ${now.format(NOW_FMT)}。
      请判断用户给出的消息是否包含需要记录到日程表里的明确事项（例如上课调课、作业截止、考试、会议、讲座、集合、答辩、活动等）。
      只返回严格合法的 JSON，不要输出任何额外解释或 markdown 代码块：
      {"is_schedule":true,"title":"简短标题","date":"YYYY-MM-DD","start_time":"HH:mm","end_time":"HH:mm","all_day":false,"location":"地点或留空"}
      如果是普通闲聊、无日期时间的消息，返回：{"is_schedule":false}
    """.trimIndent()

    val userContent = if (sourceLabel.isNotBlank()) "来源：$sourceLabel\n内容：$text" else text

    val payload = JSONObject().apply {
      put("model", settings.aiModel.ifBlank { AppSettings.DEFAULT_AI_MODEL })
      put("temperature", 0.1)
      put("messages", JSONArray().apply {
        put(JSONObject().put("role", "system").put("content", systemPrompt))
        put(JSONObject().put("role", "user").put("content", userContent))
      })
    }.toString()

    val conn = runCatching {
      (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10_000
        readTimeout = 15_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        setRequestProperty("Authorization", "Bearer ${settings.aiApiKey.trim()}")
      }
    }.getOrNull() ?: return@withContext AiParseResult.Invalid

    return@withContext try {
      conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
      val code = conn.responseCode
      if (code !in 200..299) {
        AiParseResult.Invalid
      } else {
        val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        val respJson = JSONObject(body)
        val content = respJson
          .optJSONArray("choices")
          ?.optJSONObject(0)
          ?.optJSONObject("message")
          ?.optString("content", "")
          .orEmpty()
        parseAiJsonResponse(content, text, sourceLabel, zone)
      }
    } catch (_: Exception) {
      AiParseResult.Invalid
    } finally {
      conn.disconnect()
    }
  }

  fun parseAiJsonResponse(
    content: String,
    rawText: String,
    sourceLabel: String = "",
    zone: ZoneId = ZoneId.systemDefault(),
  ): AiParseResult {
    val cleaned = content.trim()
      .removePrefix("```json")
      .removePrefix("```JSON")
      .removePrefix("```")
      .removeSuffix("```")
      .trim()

    val startIdx = cleaned.indexOf('{')
    val endIdx = cleaned.lastIndexOf('}')
    if (startIdx < 0 || endIdx <= startIdx) return AiParseResult.Invalid

    val json = runCatching { JSONObject(cleaned.substring(startIdx, endIdx + 1)) }.getOrNull()
      ?: return AiParseResult.Invalid

    if (!json.optBoolean("is_schedule", false)) {
      return AiParseResult.NotSchedule
    }

    val title = json.optString("title", "").trim().takeIf { it.isNotEmpty() } ?: return AiParseResult.Invalid
    val dateStr = json.optString("date", "").trim()
    val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return AiParseResult.Invalid

    val allDay = json.optBoolean("all_day", false)
    val startStr = json.optString("start_time", "").trim()
    val endStr = json.optString("end_time", "").trim()
    val startTime = if (allDay) LocalTime.MIN else runCatching { LocalTime.parse(startStr) }.getOrNull() ?: LocalTime.of(9, 0)
    val endTime = if (allDay) LocalTime.of(23, 59) else runCatching { LocalTime.parse(endStr) }.getOrNull()
      ?: startTime.plusHours(1).let { if (it.isBefore(startTime)) LocalTime.of(23, 59) else it }

    val startMillis = date.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
    val endMillis = date.atTime(endTime).atZone(zone).toInstant().toEpochMilli()
      .let { if (it < startMillis) startMillis + 3600_000L else it }

    val location = json.optString("location", "").trim()
    val note = if (sourceLabel.isNotBlank()) "[$sourceLabel]\n$rawText" else rawText

    return AiParseResult.Extracted(
      ExtractedSchedule(
        title = title,
        location = location,
        note = note,
        startMillis = startMillis,
        endMillis = endMillis,
        allDay = allDay,
      )
    )
  }
}
