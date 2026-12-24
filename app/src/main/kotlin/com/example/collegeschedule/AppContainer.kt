package com.example.collegeschedule

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.room.Room
import com.example.collegeschedule.data.db.AppDatabase
import com.example.collegeschedule.data.db.CourseDao
import com.example.collegeschedule.data.db.EventDao
import com.example.collegeschedule.data.db.PendingScheduleDao
import com.example.collegeschedule.data.settings.SettingsRepository
import com.example.collegeschedule.reminder.ReminderScheduler
import com.example.collegeschedule.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val database: AppDatabase by lazy {
    Room.databaseBuilder(appContext, AppDatabase::class.java, "college_schedule.db")
      .addMigrations(AppDatabase.MIGRATION_1_2)
      .build()
  }

  val courseDao: CourseDao get() = database.courseDao()
  val eventDao: EventDao get() = database.eventDao()
  val pendingScheduleDao: PendingScheduleDao get() = database.pendingScheduleDao()
  val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }

  fun onDataChanged() {
    applicationScope.launch {
      runCatching { ReminderScheduler.reschedule(appContext) }
      runCatching { TodayWidget().updateAll(appContext) }
    }
  }
}
