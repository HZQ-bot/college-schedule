package com.example.collegeschedule

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.collegeschedule.reminder.NotificationChannels
import com.example.collegeschedule.reminder.RescheduleWorker
import java.util.concurrent.TimeUnit

class CollegeApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    NotificationChannels.createAll(this)

    val workRequest = PeriodicWorkRequestBuilder<RescheduleWorker>(12, TimeUnit.HOURS).build()
    WorkManager.getInstance(this).enqueueUniquePeriodicWork(
      "reschedule",
      ExistingPeriodicWorkPolicy.KEEP,
      workRequest,
    )

    container.onDataChanged()
  }
}
