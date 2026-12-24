package com.example.collegeschedule.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
  const val COURSE_CHANNEL_ID = "course_reminders"
  const val EVENT_CHANNEL_ID = "event_reminders"
  const val AUTO_CAPTURE_CHANNEL_ID = "auto_capture_schedules"

  fun createAll(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val courseChannel = NotificationChannel(
      COURSE_CHANNEL_ID,
      "课程提醒",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "上课前提醒通知"
    }
    val eventChannel = NotificationChannel(
      EVENT_CHANNEL_ID,
      "日程提醒",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "自定义日程与待办提醒通知"
    }
    val captureChannel = NotificationChannel(
      AUTO_CAPTURE_CHANNEL_ID,
      "消息自动识别",
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = "从学习通/QQ 消息自动识别并添加日程的通知"
    }
    manager.createNotificationChannel(courseChannel)
    manager.createNotificationChannel(eventChannel)
    manager.createNotificationChannel(captureChannel)
  }
}
