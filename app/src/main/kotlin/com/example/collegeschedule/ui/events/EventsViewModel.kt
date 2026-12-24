package com.example.collegeschedule.ui.events

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.collegeschedule.data.db.EventDao
import com.example.collegeschedule.data.db.PendingSchedule
import com.example.collegeschedule.data.db.PendingScheduleDao
import com.example.collegeschedule.data.db.ScheduleEvent
import com.example.collegeschedule.nlp.ExtractedSchedule
import com.example.collegeschedule.nlp.ScheduleIntakeProcessor
import com.example.collegeschedule.ui.theme.COURSE_COLORS
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EventGroup(
  val date: LocalDate,
  val events: List<ScheduleEvent>,
)

data class EventsUiState(
  val upcomingGroups: List<EventGroup> = emptyList(),
  val pastGroups: List<EventGroup> = emptyList(),
  val pendingSchedules: List<PendingSchedule> = emptyList(),
)

class EventsViewModel(
  private val eventDao: EventDao,
  private val pendingScheduleDao: PendingScheduleDao,
  private val onDataChanged: () -> Unit = {},
) : ViewModel() {

  val uiState: StateFlow<EventsUiState> = combine(
    eventDao.observeAll(),
    pendingScheduleDao.observeAll(),
  ) { all, pending ->
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val grouped = all.groupBy {
      Instant.ofEpochMilli(it.startMillis).atZone(zone).toLocalDate()
    }
    val upcoming = grouped
      .filterKeys { !it.isBefore(today) }
      .toSortedMap()
      .map { (d, list) -> EventGroup(d, list) }
    val past = grouped
      .filterKeys { it.isBefore(today) }
      .toSortedMap(compareByDescending { it })
      .map { (d, list) -> EventGroup(d, list) }
    EventsUiState(
      upcomingGroups = upcoming,
      pastGroups = past,
      pendingSchedules = pending,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = EventsUiState(),
  )

  private val _editingEvent = MutableStateFlow<ScheduleEvent?>(null)
  val editingEvent: StateFlow<ScheduleEvent?> = _editingEvent

  private val _extracting = MutableStateFlow(false)
  val extracting: StateFlow<Boolean> = _extracting

  private val _extractedPreview = MutableStateFlow<ExtractedSchedule?>(null)
  val extractedPreview: StateFlow<ExtractedSchedule?> = _extractedPreview

  private val _extractFailed = MutableStateFlow(false)
  val extractFailed: StateFlow<Boolean> = _extractFailed

  fun loadEvent(eventId: Long?) {
    viewModelScope.launch {
      if (eventId != null && eventId > 0L) {
        _editingEvent.value = eventDao.getById(eventId)
      } else {
        val zone = ZoneId.systemDefault()
        val now = LocalTime.now(zone)
        val startHour = (now.hour + 1).coerceAtMost(22)
        val today = LocalDate.now(zone)
        val startMillis = today.atTime(startHour, 0).atZone(zone).toInstant().toEpochMilli()
        val endMillis = today.atTime((startHour + 1).coerceAtMost(23), 0).atZone(zone).toInstant().toEpochMilli()
        _editingEvent.value = ScheduleEvent(
          title = "",
          startMillis = startMillis,
          endMillis = endMillis,
          remindMinutes = 15,
          color = COURSE_COLORS[1],
        )
      }
    }
  }

  fun toggleDone(event: ScheduleEvent) {
    viewModelScope.launch {
      eventDao.setDone(event.id, !event.done)
      onDataChanged()
    }
  }

  fun saveEvent(event: ScheduleEvent, onSaved: () -> Unit) {
    viewModelScope.launch {
      eventDao.upsert(event)
      onDataChanged()
      onSaved()
    }
  }

  fun deleteEvent(eventId: Long, onDeleted: () -> Unit) {
    viewModelScope.launch {
      eventDao.deleteById(eventId)
      onDataChanged()
      onDeleted()
    }
  }

  fun approvePending(item: PendingSchedule) {
    viewModelScope.launch {
      val note = buildString {
        append("[${item.sourceApp}")
        if (item.sender.isNotBlank()) append(" · ${item.sender}")
        append("]\n${item.rawText}")
      }
      eventDao.upsert(
        ScheduleEvent(
          title = item.title,
          location = item.location,
          note = note,
          startMillis = item.startMillis,
          endMillis = item.endMillis,
          allDay = item.allDay,
          remindMinutes = 15,
          done = false,
          color = COURSE_COLORS[1],
        )
      )
      pendingScheduleDao.deleteById(item.id)
      onDataChanged()
    }
  }

  fun dismissPending(id: Long) {
    viewModelScope.launch {
      pendingScheduleDao.deleteById(id)
    }
  }

  fun extractFromText(context: Context, text: String) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    _extractFailed.value = false
    _extracting.value = true
    viewModelScope.launch {
      val result = runCatching {
        ScheduleIntakeProcessor.extractOnly(context.applicationContext, clean)
      }.getOrNull()
      _extracting.value = false
      if (result != null) {
        _extractedPreview.value = result
      } else {
        _extractFailed.value = true
      }
    }
  }

  fun confirmExtracted(title: String, location: String, schedule: ExtractedSchedule) {
    viewModelScope.launch {
      eventDao.upsert(
        ScheduleEvent(
          title = title.trim().ifEmpty { schedule.title },
          location = location.trim(),
          note = schedule.note,
          startMillis = schedule.startMillis,
          endMillis = schedule.endMillis,
          allDay = schedule.allDay,
          remindMinutes = 15,
          done = false,
          color = COURSE_COLORS[1],
        )
      )
      _extractedPreview.value = null
      onDataChanged()
    }
  }

  fun clearExtractedPreview() {
    _extractedPreview.value = null
  }

  fun clearExtractFailed() {
    _extractFailed.value = false
  }
}
