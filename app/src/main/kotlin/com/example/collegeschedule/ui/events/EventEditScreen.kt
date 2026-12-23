package com.example.collegeschedule.ui.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.data.db.ScheduleEvent
import com.example.collegeschedule.ui.theme.COURSE_COLORS
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val REMIND_OPTIONS = listOf<Pair<Int?, String>>(
  null to "不提醒",
  0 to "准时",
  5 to "5分钟前",
  15 to "15分钟前",
  30 to "30分钟前",
  60 to "1小时前",
)

private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditScreen(
  viewModel: EventsViewModel,
  eventId: Long?,
  onBack: () -> Unit,
) {
  val loaded by viewModel.editingEvent.collectAsStateWithLifecycle()
  val isEdit = eventId != null && eventId > 0L

  LaunchedEffect(eventId) {
    viewModel.loadEvent(eventId)
  }

  val zone = ZoneId.systemDefault()
  val initStartZdt = loaded?.let { Instant.ofEpochMilli(it.startMillis).atZone(zone) }
  val initEndZdt = loaded?.let { Instant.ofEpochMilli(it.endMillis).atZone(zone) }

  var title by remember(loaded?.id) { mutableStateOf(loaded?.title ?: "") }
  var location by remember(loaded?.id) { mutableStateOf(loaded?.location ?: "") }
  var note by remember(loaded?.id) { mutableStateOf(loaded?.note ?: "") }
  var date by remember(loaded?.id) { mutableStateOf(initStartZdt?.toLocalDate() ?: LocalDate.now()) }
  var startTime by remember(loaded?.id) { mutableStateOf(initStartZdt?.toLocalTime() ?: LocalTime.of(9, 0)) }
  var endTime by remember(loaded?.id) { mutableStateOf(initEndZdt?.toLocalTime() ?: LocalTime.of(10, 0)) }
  var allDay by remember(loaded?.id) { mutableStateOf(loaded?.allDay ?: false) }
  var remindMinutes by remember(loaded?.id) { mutableStateOf(loaded?.remindMinutes) }

  var showDatePicker by remember { mutableStateOf(false) }
  var showStartTimePicker by remember { mutableStateOf(false) }
  var showEndTimePicker by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(if (isEdit) "编辑日程" else "新建日程") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
          }
        },
        actions = {
          if (isEdit) {
            IconButton(onClick = { confirmDelete = true }) {
              Icon(Icons.Default.Delete, contentDescription = "删除")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("日程标题 *") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("全天日程", style = MaterialTheme.typography.bodyLarge)
        Switch(checked = allDay, onCheckedChange = { allDay = it })
      }

      OutlinedButton(
        onClick = { showDatePicker = true },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("日期：$date")
      }

      if (!allDay) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedButton(
            onClick = { showStartTimePicker = true },
            modifier = Modifier.weight(1f),
          ) {
            Text("开始：${startTime.format(TIME_FMT)}")
          }
          OutlinedButton(
            onClick = { showEndTimePicker = true },
            modifier = Modifier.weight(1f),
          ) {
            Text("结束：${endTime.format(TIME_FMT)}")
          }
        }
      }

      OutlinedTextField(
        value = location,
        onValueChange = { location = it },
        label = { Text("地点") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Text("提醒", style = MaterialTheme.typography.labelLarge)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        REMIND_OPTIONS.forEach { (mins, label) ->
          FilterChip(
            selected = remindMinutes == mins,
            onClick = { remindMinutes = mins },
            label = { Text(label) },
          )
        }
      }

      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("备注") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
      )

      Spacer(modifier = Modifier.height(8.dp))
      Button(
        onClick = {
          val effectiveStart = if (allDay) LocalTime.MIN else startTime
          val effectiveEnd = if (allDay) LocalTime.of(23, 59) else if (endTime.isBefore(startTime)) startTime else endTime
          val startMillis = date.atTime(effectiveStart).atZone(zone).toInstant().toEpochMilli()
          val endMillis = date.atTime(effectiveEnd).atZone(zone).toInstant().toEpochMilli()
          val event = ScheduleEvent(
            id = if (isEdit) eventId!! else 0L,
            title = title.trim(),
            location = location.trim(),
            note = note.trim(),
            startMillis = startMillis,
            endMillis = endMillis,
            allDay = allDay,
            remindMinutes = remindMinutes,
            done = loaded?.done ?: false,
            color = loaded?.color ?: COURSE_COLORS[1],
          )
          viewModel.saveEvent(event, onBack)
        },
        enabled = title.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("保存")
      }
    }
  }

  if (showDatePicker) {
    val pickerState = rememberDatePickerState(
      initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          pickerState.selectedDateMillis?.let { millis ->
            date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
          }
          showDatePicker = false
        }) { Text("确定") }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("取消") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }

  if (showStartTimePicker) {
    val tp = rememberTimePickerState(initialHour = startTime.hour, initialMinute = startTime.minute, is24Hour = true)
    TimePickerDialog(
      onDismiss = { showStartTimePicker = false },
      onConfirm = {
        startTime = LocalTime.of(tp.hour, tp.minute)
        if (endTime.isBefore(startTime)) {
          endTime = startTime.plusHours(1)
        }
        showStartTimePicker = false
      },
    ) { TimePicker(state = tp) }
  }

  if (showEndTimePicker) {
    val tp = rememberTimePickerState(initialHour = endTime.hour, initialMinute = endTime.minute, is24Hour = true)
    TimePickerDialog(
      onDismiss = { showEndTimePicker = false },
      onConfirm = {
        endTime = LocalTime.of(tp.hour, tp.minute)
        showEndTimePicker = false
      },
    ) { TimePicker(state = tp) }
  }

  if (confirmDelete && isEdit) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("删除日程") },
      text = { Text("确定要删除「$title」吗？") },
      confirmButton = {
        TextButton(onClick = {
          confirmDelete = false
          viewModel.deleteEvent(eventId!!, onBack)
        }) { Text("删除") }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) { Text("取消") }
      },
    )
  }
}

@Composable
private fun TimePickerDialog(
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  content: @Composable () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    confirmButton = { TextButton(onClick = onConfirm) { Text("确定") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    text = { content() },
  )
}
