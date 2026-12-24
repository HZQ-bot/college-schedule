package com.example.collegeschedule.ui.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.collegeschedule.data.db.Course
import com.example.collegeschedule.data.db.CourseDao
import com.example.collegeschedule.data.settings.AppSettings
import com.example.collegeschedule.data.settings.SettingsRepository
import com.example.collegeschedule.domain.WeekUtils
import com.example.collegeschedule.ui.theme.pickUnusedCourseColor
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TimetableUiState(
  val courses: List<Course> = emptyList(),
  val settings: AppSettings = AppSettings(),
  val todayWeek: Int = 1,
)

class TimetableViewModel(
  private val courseDao: CourseDao,
  private val settingsRepository: SettingsRepository,
  private val onDataChanged: () -> Unit = {},
) : ViewModel() {

  val uiState: StateFlow<TimetableUiState> = combine(
    courseDao.observeAll(),
    settingsRepository.settingsFlow,
  ) { courses, settings ->
    val todayWeek = WeekUtils.currentWeek(settings.semesterStartDate, LocalDate.now())
      .coerceIn(1, settings.totalWeeks)
    TimetableUiState(
      courses = courses,
      settings = settings,
      todayWeek = todayWeek,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = TimetableUiState(),
  )

  private val _editingCourse = MutableStateFlow<Course?>(null)
  val editingCourse: StateFlow<Course?> = _editingCourse

  fun loadCourse(courseId: Long?, defaultDay: Int = 1, defaultPeriod: Int = 1) {
    viewModelScope.launch {
      if (courseId != null && courseId > 0L) {
        _editingCourse.value = courseDao.getById(courseId)
      } else {
        val total = uiState.value.settings.totalWeeks
        val end = (defaultPeriod + 1).coerceAtMost(uiState.value.settings.periodsPerDay)
        _editingCourse.value = Course(
          name = "",
          dayOfWeek = defaultDay.coerceIn(1, 7),
          startPeriod = defaultPeriod.coerceIn(1, uiState.value.settings.periodsPerDay),
          endPeriod = end,
          weeks = (1..total).joinToString(","),
          color = pickUnusedCourseColor(uiState.value.courses.map { it.color }),
          source = Course.SOURCE_MANUAL,
        )
      }
    }
  }

  fun saveCourse(course: Course, onSaved: () -> Unit) {
    viewModelScope.launch {
      courseDao.upsert(course)
      onDataChanged()
      onSaved()
    }
  }

  fun deleteCourse(courseId: Long, onDeleted: () -> Unit) {
    viewModelScope.launch {
      courseDao.deleteById(courseId)
      onDataChanged()
      onDeleted()
    }
  }
}
