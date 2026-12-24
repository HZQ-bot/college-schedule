package com.example.collegeschedule.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.collegeschedule.CollegeApp
import com.example.collegeschedule.domain.WeekUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
  private const val PREFS_NAME = "reminder_prefs"
  private const val KEY_CODES = "scheduled_request_codes"
  private const val WINDOW_MILLIS = 48L * 60L * 60L * 1000L

  suspend fun reschedule(context: Context) {
    val app = context.applicationContext as? CollegeApp ?: return
    val container = app.container
    val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // 取消上一轮已排程的闹钟
    val previousCodes = prefs.getStringSet(KEY_CODES, emptySet()).orEmpty()
    for (codeStr in previousCodes) {
      val code = codeStr.toIntOrNull() ?: continue
      val cancelPi = PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
      )
      if (cancelPi != null) {
        alarmManager.cancel(cancelPi)
        cancelPi.cancel()
      }
    }

    val nowMillis = System.currentTimeMillis()
    val horizonMillis = nowMillis + WINDOW_MILLIS
    val zone = ZoneId.systemDefault()
    val settings = container.settingsRepository.getOnce()
    val courses = container.courseDao.getAllOnce()
    val events = container.eventDao.getAllOnce()

    val newCodes = mutableSetOf<String>()

    // 1. 未来 48 小时课程提醒
    if (settings.courseRemindMinutes > 0) {
      val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
      for (offset in 0L..2L) {
        val d = today.plusDays(offset)
        val week = WeekUtils.currentWeek(settings.semesterStartDate, d)
        if (week !in 1..settings.totalWeeks) continue
        val dow = d.dayOfWeek.value
        for (course in courses) {
          if (course.dayOfWeek != dow || week !in course.weekSet()) continue
          val isExam = course.name.startsWith("[考试]")
          val examStartStr = if (isExam) {
            Regex("^(\\d{2}:\\d{2})-(\\d{2}:\\d{2})$").find(course.teacher.trim())?.groupValues?.get(1)
          } else null
          val pt = settings.periodTimes.getOrNull(course.startPeriod - 1)
          val startStr = examStartStr ?: pt?.start ?: continue
          val startTime = runCatching { LocalTime.parse(startStr) }.getOrNull() ?: continue
          val classStartMillis = d.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
          val triggerMillis = classStartMillis - settings.courseRemindMinutes * 60_000L
          if (triggerMillis <= nowMillis || triggerMillis > horizonMillis) continue

          val reqCode = ("course_${course.id}_${d}_${course.startPeriod}").hashCode()
          val body = buildString {
            if (isExam && examStartStr != null) {
              append(course.teacher)
            } else {
              append("$startStr 第${course.startPeriod}-${course.endPeriod}节")
            }
            if (course.room.isNotBlank()) append(" · ${course.room}")
          }
          val notifyTitle = if (isExam) {
            "考试提醒：${course.name.removePrefix("[考试]").trim()}"
          } else {
            "即将上课：${course.name}"
          }
          scheduleAlarm(
            context = context,
            alarmManager = alarmManager,
            requestCode = reqCode,
            triggerMillis = triggerMillis,
            channelId = NotificationChannels.COURSE_CHANNEL_ID,
            title = notifyTitle,
            body = body,
          )
          newCodes.add(reqCode.toString())
        }
      }
    }

    // 2. 未来 48 小时日程提醒
    for (event in events) {
      val remindMin = event.remindMinutes ?: continue
      if (event.done) continue
      val triggerMillis = event.startMillis - remindMin * 60_000L
      if (triggerMillis <= nowMillis || triggerMillis > horizonMillis) continue

      val reqCode = ("event_${event.id}_${event.startMillis}").hashCode()
      val body = buildString {
        if (remindMin == 0) append("日程现在开始") else append("${remindMin}分钟后开始")
        if (event.location.isNotBlank()) append(" · ${event.location}")
      }
      scheduleAlarm(
        context = context,
        alarmManager = alarmManager,
        requestCode = reqCode,
        triggerMillis = triggerMillis,
        channelId = NotificationChannels.EVENT_CHANNEL_ID,
        title = "日程提醒：${event.title}",
        body = body,
      )
      newCodes.add(reqCode.toString())
    }

    prefs.edit().putStringSet(KEY_CODES, newCodes).apply()
  }

  private fun scheduleAlarm(
    context: Context,
    alarmManager: AlarmManager,
    requestCode: Int,
    triggerMillis: Long,
    channelId: String,
    title: String,
    body: String,
  ) {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      putExtra(ReminderReceiver.EXTRA_CHANNEL_ID, channelId)
      putExtra(ReminderReceiver.EXTRA_TITLE, title)
      putExtra(ReminderReceiver.EXTRA_BODY, body)
      putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
    }
    val pi = PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      alarmManager.canScheduleExactAlarms()
    } else {
      true
    }
    if (canExact) {
      alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
    } else {
      alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerMillis, 5 * 60_000L, pi)
    }
  }
}
