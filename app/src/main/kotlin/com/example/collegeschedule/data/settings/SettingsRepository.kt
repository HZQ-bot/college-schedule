package com.example.collegeschedule.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class PeriodTime(val start: String, val end: String)

data class AppSettings(
  val semesterStartDate: LocalDate = defaultMonday(),
  val totalWeeks: Int = 20,
  val periodsPerDay: Int = 12,
  val periodTimes: List<PeriodTime> = DEFAULT_PERIOD_TIMES,
  val courseRemindMinutes: Int = 15,
  val showWeekend: Boolean = true,
  val jwxtUrl: String = DEFAULT_JWXT_URL,
) {
  companion object {
    const val DEFAULT_JWXT_URL = ""

    val DEFAULT_PERIOD_TIMES = listOf(
      PeriodTime("08:00", "08:45"),
      PeriodTime("08:55", "09:40"),
      PeriodTime("10:00", "10:45"),
      PeriodTime("10:55", "11:40"),
      PeriodTime("14:00", "14:45"),
      PeriodTime("14:55", "15:40"),
      PeriodTime("16:00", "16:45"),
      PeriodTime("16:55", "17:40"),
      PeriodTime("19:00", "19:45"),
      PeriodTime("19:55", "20:40"),
      PeriodTime("20:50", "21:35"),
      PeriodTime("21:45", "22:30"),
    )

    fun defaultMonday(today: LocalDate = LocalDate.now()): LocalDate =
      today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
  }
}

class SettingsRepository(private val context: Context) {
  private object Keys {
    val SEMESTER_START = stringPreferencesKey("semester_start_date")
    val TOTAL_WEEKS = intPreferencesKey("total_weeks")
    val PERIODS_PER_DAY = intPreferencesKey("periods_per_day")
    val PERIOD_TIMES = stringPreferencesKey("period_times")
    val COURSE_REMIND_MINUTES = intPreferencesKey("course_remind_minutes")
    val SHOW_WEEKEND = booleanPreferencesKey("show_weekend")
    val JWXT_URL = stringPreferencesKey("jwxt_url")
  }

  val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
    val startStr = prefs[Keys.SEMESTER_START]
    val startDate = runCatching { startStr?.let(LocalDate::parse) }.getOrNull()
      ?: AppSettings.defaultMonday()
    val totalWeeks = (prefs[Keys.TOTAL_WEEKS] ?: 20).coerceIn(1, 30)
    val periodsPerDay = (prefs[Keys.PERIODS_PER_DAY] ?: 12).coerceIn(4, 16)
    val periodTimes = parsePeriodTimes(prefs[Keys.PERIOD_TIMES], periodsPerDay)
    AppSettings(
      semesterStartDate = startDate,
      totalWeeks = totalWeeks,
      periodsPerDay = periodsPerDay,
      periodTimes = periodTimes,
      courseRemindMinutes = (prefs[Keys.COURSE_REMIND_MINUTES] ?: 15).coerceAtLeast(0),
      showWeekend = prefs[Keys.SHOW_WEEKEND] ?: true,
      jwxtUrl = prefs[Keys.JWXT_URL]?.trim().orEmpty(),
    )
  }

  suspend fun getOnce(): AppSettings = settingsFlow.first()

  suspend fun setSemesterStartDate(date: LocalDate) {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    context.dataStore.edit { it[Keys.SEMESTER_START] = monday.toString() }
  }

  suspend fun setTotalWeeks(weeks: Int) {
    context.dataStore.edit { it[Keys.TOTAL_WEEKS] = weeks.coerceIn(1, 30) }
  }

  suspend fun setPeriodsPerDay(count: Int) {
    context.dataStore.edit { it[Keys.PERIODS_PER_DAY] = count.coerceIn(4, 16) }
  }

  suspend fun setPeriodTimes(times: List<PeriodTime>) {
    val serialized = times.joinToString(";") { "${it.start}-${it.end}" }
    context.dataStore.edit { it[Keys.PERIOD_TIMES] = serialized }
  }

  suspend fun setCourseRemindMinutes(minutes: Int) {
    context.dataStore.edit { it[Keys.COURSE_REMIND_MINUTES] = minutes.coerceAtLeast(0) }
  }

  suspend fun setShowWeekend(show: Boolean) {
    context.dataStore.edit { it[Keys.SHOW_WEEKEND] = show }
  }

  suspend fun setJwxtUrl(url: String) {
    context.dataStore.edit { it[Keys.JWXT_URL] = url.trim() }
  }

  private fun parsePeriodTimes(raw: String?, periodsPerDay: Int): List<PeriodTime> {
    val parsed = raw?.split(";")?.mapNotNull { item ->
      val parts = item.split("-")
      if (parts.size == 2) PeriodTime(parts[0].trim(), parts[1].trim()) else null
    }.orEmpty()
    val base = if (parsed.isNotEmpty()) parsed else AppSettings.DEFAULT_PERIOD_TIMES
    return List(periodsPerDay) { index ->
      base.getOrElse(index) {
        AppSettings.DEFAULT_PERIOD_TIMES.getOrElse(index) { PeriodTime("22:00", "22:45") }
      }
    }
  }
}
