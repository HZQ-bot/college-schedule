package com.example.collegeschedule.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.collegeschedule.data.db.Course
import com.example.collegeschedule.data.db.CourseDao
import com.example.collegeschedule.data.settings.AppSettings
import com.example.collegeschedule.data.settings.PeriodTime
import com.example.collegeschedule.data.settings.SettingsRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
  private val settingsRepository: SettingsRepository,
  private val courseDao: CourseDao,
  private val onDataChanged: () -> Unit = {},
) : ViewModel() {

  val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = AppSettings(),
    )

  fun setSemesterStartDate(date: LocalDate) {
    viewModelScope.launch {
      settingsRepository.setSemesterStartDate(date)
      onDataChanged()
    }
  }

  fun setTotalWeeks(weeks: Int) {
    viewModelScope.launch {
      settingsRepository.setTotalWeeks(weeks)
      onDataChanged()
    }
  }

  fun setPeriodsPerDay(count: Int) {
    viewModelScope.launch {
      settingsRepository.setPeriodsPerDay(count)
      onDataChanged()
    }
  }

  fun updatePeriodTime(index: Int, start: String, end: String) {
    viewModelScope.launch {
      val current = settings.value.periodTimes.toMutableList()
      if (index in current.indices) {
        current[index] = PeriodTime(start, end)
        settingsRepository.setPeriodTimes(current)
        onDataChanged()
      }
    }
  }

  fun setCourseRemindMinutes(minutes: Int) {
    viewModelScope.launch {
      settingsRepository.setCourseRemindMinutes(minutes)
      onDataChanged()
    }
  }

  fun setShowWeekend(show: Boolean) {
    viewModelScope.launch {
      settingsRepository.setShowWeekend(show)
      onDataChanged()
    }
  }

  fun setJwxtUrl(url: String) {
    viewModelScope.launch {
      settingsRepository.setJwxtUrl(url)
    }
  }

  fun setNotifyCaptureEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setNotifyCaptureEnabled(enabled) }
  }

  fun setCaptureChaoxing(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setCaptureChaoxing(enabled) }
  }

  fun setCaptureQq(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setCaptureQq(enabled) }
  }

  fun setAutoAddSchedule(autoAdd: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoAddSchedule(autoAdd) }
  }

  fun setSenderWhitelist(raw: String) {
    viewModelScope.launch { settingsRepository.setSenderWhitelist(raw) }
  }

  fun setKeywordBlacklist(raw: String) {
    viewModelScope.launch { settingsRepository.setKeywordBlacklist(raw) }
  }

  fun setAiConfig(enabled: Boolean, baseUrl: String, apiKey: String, model: String) {
    viewModelScope.launch { settingsRepository.setAiConfig(enabled, baseUrl, apiKey, model) }
  }

  fun clearImportedCourses(onDone: () -> Unit = {}) {
    viewModelScope.launch {
      courseDao.deleteBySource(Course.SOURCE_IMPORT)
      onDataChanged()
      onDone()
    }
  }
}
