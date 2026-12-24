package com.example.collegeschedule.ui.events

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.data.db.PendingSchedule
import com.example.collegeschedule.data.db.ScheduleEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_HEADER_FMT = DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINESE)
private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val FULL_TIME_FMT = DateTimeFormatter.ofPattern("M月d日 HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
  viewModel: EventsViewModel,
  onAddEvent: () -> Unit,
  onEditEvent: (Long) -> Unit,
  sharedText: String? = null,
  onConsumeSharedText: () -> Unit = {},
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extracting by viewModel.extracting.collectAsStateWithLifecycle()
  val extractedPreview by viewModel.extractedPreview.collectAsStateWithLifecycle()
  val extractFailed by viewModel.extractFailed.collectAsStateWithLifecycle()

  var pastExpanded by remember { mutableStateOf(false) }
  var showExtractDialog by remember { mutableStateOf(false) }
  var inputText by remember { mutableStateOf("") }

  LaunchedEffect(sharedText) {
    if (!sharedText.isNullOrBlank()) {
      inputText = sharedText
      showExtractDialog = true
      viewModel.extractFromText(context, sharedText)
      onConsumeSharedText()
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("日程与待办") },
        actions = {
          IconButton(
            onClick = {
              if (inputText.isBlank()) {
                val clip = clipboard.getText()?.text?.trim().orEmpty()
                if (clip.isNotEmpty()) inputText = clip
              }
              showExtractDialog = true
            },
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "智能识别消息")
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = onAddEvent) {
        Icon(Icons.Default.Add, contentDescription = "新建日程")
      }
    },
  ) { innerPadding ->
    if (state.upcomingGroups.isEmpty() && state.pastGroups.isEmpty() && state.pendingSchedules.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "暂无日程，点击右下角 + 添加",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "也可以点击右上角图标粘贴群通知一键识别",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (state.pendingSchedules.isNotEmpty()) {
          item(key = "pending_header") {
            Text(
              text = "待确认日程 (${state.pendingSchedules.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          items(state.pendingSchedules, key = { "pending_${it.id}" }) { pending ->
            PendingScheduleCard(
              item = pending,
              onApprove = { viewModel.approvePending(pending) },
              onDismiss = { viewModel.dismissPending(pending.id) },
            )
          }
          item(key = "pending_spacer") { Spacer(modifier = Modifier.height(4.dp)) }
        }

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

  if (showExtractDialog) {
    AlertDialog(
      onDismissRequest = {
        showExtractDialog = false
        viewModel.clearExtractFailed()
      },
      title = { Text("粘贴消息识别日程") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "将 QQ 或学习通的课程通知粘贴到下方，会自动识别时间、地点并生成日程（也可在 QQ/学习通里选中文字直接分享到本应用）。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("通知内容") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
          )
          if (extracting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
          if (extractFailed) {
            Text(
              "未识别到明确的时间或日程信息，请补充具体日期时间后重试。",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = { viewModel.extractFromText(context, inputText) },
          enabled = inputText.isNotBlank() && !extracting,
        ) {
          Text(if (extracting) "识别中..." else "开始识别")
        }
      },
      dismissButton = {
        TextButton(onClick = {
          showExtractDialog = false
          viewModel.clearExtractFailed()
        }) { Text("取消") }
      },
    )
  }

  extractedPreview?.let { schedule ->
    var editedTitle by remember(schedule) { mutableStateOf(schedule.title) }
    var editedLocation by remember(schedule) { mutableStateOf(schedule.location) }
    val zone = ZoneId.systemDefault()
    val startStr = Instant.ofEpochMilli(schedule.startMillis).atZone(zone).format(FULL_TIME_FMT)
    val endStr = Instant.ofEpochMilli(schedule.endMillis).atZone(zone).format(TIME_FMT)
    val timeText = if (schedule.allDay) {
      Instant.ofEpochMilli(schedule.startMillis).atZone(zone).toLocalDate().toString() + " 全天"
    } else {
      "$startStr - $endStr"
    }

    AlertDialog(
      onDismissRequest = { viewModel.clearExtractedPreview() },
      title = { Text("确认添加日程") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("识别时间：$timeText", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
          OutlinedTextField(
            value = editedTitle,
            onValueChange = { editedTitle = it },
            label = { Text("日程标题") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = editedLocation,
            onValueChange = { editedLocation = it },
            label = { Text("地点") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        TextButton(onClick = {
          viewModel.confirmExtracted(editedTitle, editedLocation, schedule)
          showExtractDialog = false
          inputText = ""
        }) { Text("加入日程") }
      },
      dismissButton = {
        TextButton(onClick = { viewModel.clearExtractedPreview() }) { Text("取消") }
      },
    )
  }
}

@Composable
private fun PendingScheduleCard(
  item: PendingSchedule,
  onApprove: () -> Unit,
  onDismiss: () -> Unit,
) {
  val zone = ZoneId.systemDefault()
  val startZdt = Instant.ofEpochMilli(item.startMillis).atZone(zone)
  val endZdt = Instant.ofEpochMilli(item.endMillis).atZone(zone)
  val timeText = if (item.allDay) {
    startZdt.format(DATE_HEADER_FMT) + " 全天"
  } else {
    "${startZdt.format(FULL_TIME_FMT)} - ${endZdt.format(TIME_FMT)}"
  }

  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      val sourceLabel = if (item.sender.isNotBlank()) "${item.sourceApp} · ${item.sender}" else item.sourceApp
      Text(
        text = sourceLabel,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
      val sub = buildString {
        append(timeText)
        if (item.location.isNotBlank()) append("  ·  ${item.location}")
      }
      Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(
        text = item.rawText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      ) {
        OutlinedButton(onClick = onDismiss) { Text("忽略") }
        Button(onClick = onApprove) { Text("加入日程") }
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
