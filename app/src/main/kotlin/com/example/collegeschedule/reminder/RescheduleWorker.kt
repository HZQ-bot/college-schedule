package com.example.collegeschedule.reminder

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.collegeschedule.widget.TodayWidget

class RescheduleWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    ReminderScheduler.reschedule(applicationContext)
    TodayWidget().updateAll(applicationContext)
    return Result.success()
  }
}
