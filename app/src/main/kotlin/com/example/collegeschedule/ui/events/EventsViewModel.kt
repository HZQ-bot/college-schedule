package com.example.collegeschedule.ui.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.collegeschedule.data.db.EventDao
import com.example.collegeschedule.data.db.ScheduleEvent
import com.example.collegeschedule.ui.theme.COURSE_COLORS
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EventGroup(
  val date: LocalDate,
  val events: List<ScheduleEvent>,
)

data class EventsUiState(
  val upcomingGroups: List<EventGroup> = emptyList(),
  val pastGroups: List<EventGroup> = emptyList(),
)

class EventsViewModel(
  private val eventDao: EventDao,
  private val onDataChanged: () -> Unit = {},
) : ViewModel() {

  val uiState: StateFlow<EventsUiState> = eventDao.observeAll()
    .map { all ->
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
      EventsUiState(upcomingGroups = upcoming, pastGroups = past)
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = EventsUiState(),
    )

  private val _editingEvent = MutableStateFlow<ScheduleEvent?>(null)
  val editingEvent: StateFlow<ScheduleEvent?> = _editingEvent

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
}
