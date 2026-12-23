package com.example.collegeschedule.ui.events

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.data.db.ScheduleEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_HEADER_FMT = DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINESE)
private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
  viewModel: EventsViewModel,
  onAddEvent: () -> Unit,
  onEditEvent: (Long) -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  var pastExpanded by remember { mutableStateOf(false) }

  Scaffold(
    topBar = { TopAppBar(title = { Text("日程与待办") }) },
    floatingActionButton = {
      FloatingActionButton(onClick = onAddEvent) {
        Icon(Icons.Default.Add, contentDescription = "新建日程")
      }
    },
  ) { innerPadding ->
    if (state.upcomingGroups.isEmpty() && state.pastGroups.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "暂无日程，点击右下角 + 添加",
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        state.upcomingGroups.forEach { group ->
          item(key = "header_${group.date}") {
            DateGroupHeader(group.date)
          }
          items(group.events, key = { it.id }) { event ->
            EventItemCard(
              event = event,
              onToggleDone = { viewModel.toggleDone(event) },
              onClick = { onEditEvent(event.id) },
            )
          }
        }

        if (state.pastGroups.isNotEmpty()) {
          item(key = "past_toggle") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { pastExpanded = !pastExpanded }
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "已过去的日程 (${state.pastGroups.sumOf { it.events.size }})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Icon(
                imageVector = if (pastExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (pastExpanded) {
            state.pastGroups.forEach { group ->
              item(key = "past_header_${group.date}") {
                DateGroupHeader(group.date)
              }
              items(group.events, key = { it.id }) { event ->
                EventItemCard(
                  event = event,
                  onToggleDone = { viewModel.toggleDone(event) },
                  onClick = { onEditEvent(event.id) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DateGroupHeader(date: LocalDate) {
  val today = LocalDate.now()
  val prefix = when (date) {
    today -> "今天 · "
    today.plusDays(1) -> "明天 · "
    else -> ""
  }
  Text(
    text = prefix + date.format(DATE_HEADER_FMT),
    style = MaterialTheme.typography.titleSmall,
    fontWeight = FontWeight.SemiBold,
    color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.padding(top = 6.dp),
  )
}

@Composable
private fun EventItemCard(
  event: ScheduleEvent,
  onToggleDone: () -> Unit,
  onClick: () -> Unit,
) {
  val zone = ZoneId.systemDefault()
  val startTime = Instant.ofEpochMilli(event.startMillis).atZone(zone).toLocalTime()
  val endTime = Instant.ofEpochMilli(event.endMillis).atZone(zone).toLocalTime()
  val timeText = if (event.allDay) "全天" else "${startTime.format(TIME_FMT)} - ${endTime.format(TIME_FMT)}"

  Surface(
    tonalElevation = 1.dp,
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .width(4.dp)
          .height(36.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color(event.color)),
      )
      Checkbox(checked = event.done, onCheckedChange = { onToggleDone() })
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = event.title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.Medium,
          textDecoration = if (event.done) TextDecoration.LineThrough else TextDecoration.None,
          color = if (event.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val sub = buildString {
          append(timeText)
          if (event.location.isNotBlank()) append("  ·  ${event.location}")
        }
        Text(
          text = sub,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
