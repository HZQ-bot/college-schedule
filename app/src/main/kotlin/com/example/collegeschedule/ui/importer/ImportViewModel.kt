package com.example.collegeschedule.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.collegeschedule.data.db.Course
import com.example.collegeschedule.data.db.CourseDao
import com.example.collegeschedule.data.settings.SettingsRepository
import com.example.collegeschedule.importer.ParsedCourse
import com.example.collegeschedule.importer.TimetableParserRegistry
import com.example.collegeschedule.ui.theme.pickCourseColor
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

  private val _previewCourses = MutableStateFlow<List<ParsedCourse>?>(null)
  val previewCourses: StateFlow<List<ParsedCourse>?> = _previewCourses

  private val _parseFailed = MutableStateFlow(false)
  val parseFailed: StateFlow<Boolean> = _parseFailed

  fun parseHtml(html: String) {
    val parsed = TimetableParserRegistry.parse(html)
    if (parsed.isEmpty()) {
      _parseFailed.value = true
    } else {
      _previewCourses.value = parsed
    }
  }

  fun dismissPreview() {
    _previewCourses.value = null
  }

  fun dismissFailure() {
    _parseFailed.value = false
  }

  fun confirmImport(onDone: () -> Unit) {
    val list = _previewCourses.value ?: return
    viewModelScope.launch {
      val entities = list.map { p ->
        Course(
          name = p.name,
          teacher = p.teacher,
          room = p.room,
          dayOfWeek = p.dayOfWeek,
          startPeriod = p.startPeriod,
          endPeriod = p.endPeriod,
          weeks = p.weeks.sorted().joinToString(","),
          color = pickCourseColor(p.name),
          source = Course.SOURCE_IMPORT,
        )
      }
      courseDao.replaceImported(entities)
      _previewCourses.value = null
      onDataChanged()
      onDone()
    }
  }
}
