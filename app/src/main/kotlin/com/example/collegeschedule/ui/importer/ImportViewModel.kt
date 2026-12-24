package com.example.collegeschedule.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.collegeschedule.data.db.Course
import com.example.collegeschedule.data.db.CourseDao
import com.example.collegeschedule.data.settings.SettingsRepository
import com.example.collegeschedule.importer.ImportResult
import com.example.collegeschedule.importer.TimetableParserRegistry
import com.example.collegeschedule.ui.theme.EXAM_COLOR
import com.example.collegeschedule.ui.theme.assignCourseColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ImportViewModel(
  private val courseDao: CourseDao,
  private val settingsRepository: SettingsRepository,
  private val onDataChanged: () -> Unit = {},
) : ViewModel() {

  val jwxtUrl: StateFlow<String> = settingsRepository.settingsFlow
    .map { it.jwxtUrl }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

  fun saveJwxtUrl(rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return
    val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
      trimmed
    } else {
      "https://$trimmed"
    }
    viewModelScope.launch {
      settingsRepository.setJwxtUrl(normalized)
    }
  }

  private val _importPreview = MutableStateFlow<ImportResult?>(null)
  val importPreview: StateFlow<ImportResult?> = _importPreview

  private val _parseFailed = MutableStateFlow(false)
  val parseFailed: StateFlow<Boolean> = _parseFailed

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading

  fun setLoading(loading: Boolean) {
    _isLoading.value = loading
  }

  fun parseChaoXingJson(json: String) {
    _isLoading.value = false
    val result = TimetableParserRegistry.parseChaoXingJson(json)
    if (result.courses.isEmpty()) {
      _parseFailed.value = true
    } else {
      _importPreview.value = result
    }
  }

  fun parseHtml(html: String) {
    _isLoading.value = false
    val result = TimetableParserRegistry.parseResult(html)
    if (result.courses.isEmpty()) {
      _parseFailed.value = true
    } else {
      _importPreview.value = result
    }
  }

  fun dismissPreview() {
    _importPreview.value = null
  }

  fun dismissFailure() {
    _parseFailed.value = false
  }

  fun confirmImport(onDone: () -> Unit) {
    val result = _importPreview.value ?: return
    viewModelScope.launch {
      val colorMap = assignCourseColors(result.courses.filterNot { it.isExam }.map { it.name })
      val entities = result.courses.map { p ->
        Course(
          name = p.name,
          teacher = p.teacher,
          room = p.room,
          dayOfWeek = p.dayOfWeek,
          startPeriod = p.startPeriod,
          endPeriod = p.endPeriod,
          weeks = p.weeks.sorted().joinToString(","),
          color = if (p.isExam) EXAM_COLOR else (colorMap[p.name.trim()] ?: EXAM_COLOR),
          note = p.note,
          source = Course.SOURCE_IMPORT,
        )
      }
      courseDao.replaceImported(entities)

      result.semesterStartDate?.let { settingsRepository.setSemesterStartDate(it) }
      result.totalWeeks?.let { settingsRepository.setTotalWeeks(it) }
      result.periodsPerDay?.let { settingsRepository.setPeriodsPerDay(it) }
      if (result.periodTimes.isNotEmpty()) {
        settingsRepository.setPeriodTimes(result.periodTimes)
      }

      _importPreview.value = null
      onDataChanged()
      onDone()
    }
  }
}
