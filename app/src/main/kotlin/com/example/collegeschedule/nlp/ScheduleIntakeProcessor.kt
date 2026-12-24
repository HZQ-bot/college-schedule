package com.example.collegeschedule.nlp

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.collegeschedule.CollegeApp
import com.example.collegeschedule.MainActivity
import com.example.collegeschedule.data.db.PendingSchedule
import com.example.collegeschedule.data.db.ScheduleEvent
import com.example.collegeschedule.reminder.NotificationChannels
import com.example.collegeschedule.ui.theme.COURSE_COLORS
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ScheduleIntakeProcessor {
  private val TIME_FMT = DateTimeFormatter.ofPattern("M月d日 HH:mm")

  suspend fun extractOnly(
    context: Context,
    text: String,
    sender: String = "",
    sourceApp: String = "文本识别",
  ): ExtractedSchedule? {
    val app = context.applicationContext as? CollegeApp ?: return null
    val settings = app.container.settingsRepository.getOnce()

    if (settings.aiEnabled && settings.aiApiKey.isNotBlank()) {
      when (val aiResult = AiScheduleExtractor.extract(text, sender, sourceApp, settings)) {
        is AiParseResult.Extracted -> return aiResult.schedule
        AiParseResult.NotSchedule -> return null
        AiParseResult.Invalid -> { /* 降级本地规则 */ }
      }
    }
    return LocalScheduleExtractor.extract(
      text = text,
      sender = sender,
      sourceApp = sourceApp,
      periodTimes = settings.periodTimes,
    )
  }

  suspend fun processNotification(
    context: Context,
    sourceApp: String,
    sender: String,
    text: String,
  ) {
    val app = context.applicationContext as? CollegeApp ?: return
    val container = app.container
    val settings = container.settingsRepository.getOnce()

    if (!settings.notifyCaptureEnabled) return
    if (sourceApp == "学习通" && !settings.captureChaoxing) return
    if (sourceApp == "QQ" && !settings.captureQq) return

    if (!MessageFilter.shouldProcess(sourceApp, sender, text, settings)) return

    val extracted = if (settings.aiEnabled && settings.aiApiKey.isNotBlank()) {
      when (val aiResult = AiScheduleExtractor.extract(text, sender, sourceApp, settings)) {
        is AiParseResult.Extracted -> aiResult.schedule
        AiParseResult.NotSchedule -> return
        AiParseResult.Invalid -> LocalScheduleExtractor.extract(text, sender, sourceApp, settings.periodTimes)
      }
    } else {
      LocalScheduleExtractor.extract(text, sender, sourceApp, settings.periodTimes)
    } ?: return

    val fingerprint = "${extracted.title.trim()}_${extracted.startMillis / 900_000L}"
    if (container.eventDao.findSimilar(extracted.title, extracted.startMillis) != null) return
    if (container.pendingScheduleDao.countByFingerprint(fingerprint) > 0) return

    val timeStr = Instant.ofEpochMilli(extracted.startMillis)
      .atZone(ZoneId.systemDefault())
      .format(TIME_FMT)
    val locPart = if (extracted.location.isNotBlank()) " · ${extracted.location}" else ""

    if (settings.autoAddSchedule) {
      container.eventDao.upsert(
        ScheduleEvent(
          title = extracted.title,
          location = extracted.location,
          note = extracted.note,
          startMillis = extracted.startMillis,
          endMillis = extracted.endMillis,
          allDay = extracted.allDay,
          remindMinutes = 15,
          done = false,
          color = COURSE_COLORS[1],
        )
      )
      container.onDataChanged()
      postCaptureNotification(
        context = context,
        title = "已自动添加日程（$sourceApp）",
        body = "${extracted.title} · $timeStr$locPart",
        notifyId = fingerprint.hashCode(),
      )
    } else {
      container.pendingScheduleDao.insert(
        PendingSchedule(
          sourceApp = sourceApp,
          sender = sender,
          rawText = text,
          title = extracted.title,
          location = extracted.location,
          startMillis = extracted.startMillis,
          endMillis = extracted.endMillis,
          allDay = extracted.allDay,
          fingerprint = fingerprint,
        )
      )
      postCaptureNotification(
        context = context,
        title = "发现新日程待确认（$sourceApp）",
        body = "${extracted.title} · $timeStr$locPart",
        notifyId = fingerprint.hashCode(),
      )
    }
  }

  private fun postCaptureNotification(
    context: Context,
    title: String,
    body: String,
    notifyId: Int,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pi = PendingIntent.getActivity(
      context,
      notifyId,
      openIntent,
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val notification = NotificationCompat.Builder(context, NotificationChannels.AUTO_CAPTURE_CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_popup_reminder)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setAutoCancel(true)
      .setContentIntent(pi)
      .build()
    context.getSystemService(NotificationManager::class.java)?.notify(notifyId, notification)
  }
}
