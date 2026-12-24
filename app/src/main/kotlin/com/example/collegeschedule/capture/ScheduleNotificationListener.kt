package com.example.collegeschedule.capture

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.collegeschedule.CollegeApp
import com.example.collegeschedule.nlp.ScheduleIntakeProcessor
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.launch

class ScheduleNotificationListener : NotificationListenerService() {

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    sbn ?: return
    val pkg = sbn.packageName ?: return
    val sourceApp = SUPPORTED_PACKAGES[pkg] ?: return

    val extras = sbn.notification?.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
    val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    val content = bigText.ifEmpty { normalText }
    if (content.isBlank()) return

    val now = System.currentTimeMillis()
    val cacheKey = "${pkg}_${title}_${content}".hashCode()
    val lastTime = recentCache[cacheKey]
    if (lastTime != null && now - lastTime < 60_000L) return
    recentCache[cacheKey] = now
    if (recentCache.size > 120) {
      val cutoff = now - 120_000L
      recentCache.entries.removeIf { it.value < cutoff }
    }

    val app = applicationContext as? CollegeApp ?: return
    app.container.applicationScope.launch {
      runCatching {
        ScheduleIntakeProcessor.processNotification(
          context = app,
          sourceApp = sourceApp,
          sender = title,
          text = content,
        )
      }
    }
  }

  companion object {
    private val recentCache = ConcurrentHashMap<Int, Long>()

    private val SUPPORTED_PACKAGES = mapOf(
      "com.chaoxing.mobile" to "学习通",
      "com.tencent.mobileqq" to "QQ",
      "com.tencent.tim" to "QQ",
      "com.tencent.qqlite" to "QQ",
    )

    fun isAccessGranted(context: Context): Boolean {
      val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
      ).orEmpty()
      return enabled.contains(context.packageName)
    }

    fun openAccessSettings(context: Context) {
      val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    }
  }
}
